package app.bodao.mobile;

import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/** All floor IDs are stored as 64-bit integers. Only one page is read into the UI at once. */
final class Library extends SQLiteOpenHelper {
  final Context context;
  SQLiteDatabase db;
  String[] demoBoards;
  private static final Pattern REF =
      Pattern.compile(">>\\s*(?:No\\.)?(\\d{4,15})", Pattern.CASE_INSENSITIVE);

  static JSONObject obj(Object... pairs) {
    JSONObject o = new JSONObject();
    try {
      for (int i = 0; i < pairs.length; i += 2) o.put((String) pairs[i], pairs[i + 1]);
    } catch (Exception e) {
      throw new IllegalArgumentException(e);
    }
    return o;
  }

  static String day(long ms) {
    return new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(ms));
  }

  Library(Context ctx) {
    super(ctx.getApplicationContext(), "island-library.db", null, 1);
    context = ctx.getApplicationContext();
    setWriteAheadLoggingEnabled(true);
  }

  @Override
  public void onCreate(SQLiteDatabase d) {
    d.execSQL(
        "CREATE TABLE topics(k TEXT PRIMARY KEY,id INTEGER,board TEXT,title TEXT,author TEXT,stamp"
            + " TEXT,photo TEXT,intro TEXT,total INTEGER,pages INTEGER,archived INTEGER DEFAULT"
            + " 0,follow INTEGER DEFAULT 0,watch INTEGER DEFAULT 0,hidden INTEGER DEFAULT 0,tags"
            + " TEXT DEFAULT '',lastNo INTEGER DEFAULT 0,lastN INTEGER DEFAULT 1,offsetY INTEGER"
            + " DEFAULT 0,viewed INTEGER DEFAULT 0,known INTEGER DEFAULT 0)");
    d.execSQL(
        "CREATE TABLE posts(k TEXT,no INTEGER,n INTEGER,page INTEGER,author TEXT,stamp TEXT,body"
            + " TEXT,po INTEGER,ref INTEGER,photo TEXT,saved INTEGER DEFAULT 0,PRIMARY KEY(k,no))");
    d.execSQL("CREATE INDEX byPage ON posts(k,page,n)");
    d.execSQL("CREATE INDEX localCopy ON posts(k,saved,n)");
    d.execSQL(
        "CREATE TABLE cached(k TEXT,page INTEGER,saved INTEGER DEFAULT 0,PRIMARY KEY(k,page))");
    d.execSQL(
        "CREATE TABLE marks(k TEXT,no INTEGER,n INTEGER,note TEXT,created INTEGER,PRIMARY"
            + " KEY(k,no))");
    d.execSQL(
        "CREATE TABLE drafts(k TEXT PRIMARY KEY,target TEXT,quote INTEGER,board TEXT,title"
            + " TEXT,body TEXT,changed INTEGER)");
    d.execSQL(
        "CREATE TABLE inbox(k TEXT PRIMARY KEY,atMs INTEGER,amount INTEGER,po INTEGER,words"
            + " INTEGER,read INTEGER)");
    d.execSQL("CREATE TABLE muted(author TEXT PRIMARY KEY)");
    d.execSQL("CREATE TABLE setup(k TEXT PRIMARY KEY,value TEXT)");
  }

  @Override
  public void onUpgrade(SQLiteDatabase d, int before, int after) {
    throw new IllegalStateException("Migration required");
  }

  static String str(Cursor c, String k) {
    String x = c.getString(c.getColumnIndexOrThrow(k));
    return x == null ? "" : x;
  }

  static int num(Cursor c, String k) {
    return c.getInt(c.getColumnIndexOrThrow(k));
  }

  static long lng(Cursor c, String k) {
    return c.getLong(c.getColumnIndexOrThrow(k));
  }

  static class Topic {
    String k, board, title, author, stamp, photo, intro, tags;
    long id, lastNo, viewed;
    int total, pages, lastN, offset, known;
    boolean archived, follow, watch, hidden;

    Topic(Cursor c) {
      k = str(c, "k");
      id = lng(c, "id");
      board = str(c, "board");
      title = str(c, "title");
      author = str(c, "author");
      stamp = str(c, "stamp");
      photo = str(c, "photo");
      intro = str(c, "intro");
      tags = str(c, "tags");
      lastNo = lng(c, "lastNo");
      lastN = num(c, "lastN");
      offset = num(c, "offsetY");
      viewed = lng(c, "viewed");
      known = num(c, "known");
      total = num(c, "total");
      pages = num(c, "pages");
      archived = lng(c, "archived") != 0;
      follow = num(c, "follow") != 0;
      watch = num(c, "watch") != 0;
      hidden = num(c, "hidden") != 0;
    }

    boolean live() {
      return k.startsWith("x");
    }

    boolean imported() {
      return k.startsWith("i");
    }

    int page(int n) {
      return live() ? Math.max(1, (n - 1 + 18) / 19) : Math.max(1, (n + 14) / 15);
    }

    int first(int page) {
      return page <= 1 ? 1 : (live() ? 2 + (page - 1) * 19 : 1 + (page - 1) * 15);
    }
  }

  static class Floor {
    String k, author, stamp, body, photo;
    long no, ref;
    int n, page;
    boolean po, saved;

    Floor(Cursor c) {
      k = str(c, "k");
      no = lng(c, "no");
      n = num(c, "n");
      page = num(c, "page");
      author = str(c, "author");
      stamp = str(c, "stamp");
      body = str(c, "body");
      photo = str(c, "photo");
      ref = lng(c, "ref");
      po = num(c, "po") != 0;
      saved = num(c, "saved") != 0;
    }

    JSONObject data() {
      return obj(
          "no", no, "n", n, "author", author, "time", stamp, "body", body, "photo", photo, "ref",
          ref, "po", po);
    }
  }

  void open() throws Exception {
    db = getWritableDatabase();
    String value = single("SELECT value FROM setup WHERE k='boards'");
    JSONArray groups;
    if (value.isEmpty()) {
      if (count("SELECT COUNT(*) FROM topics") != 0) throw new IllegalStateException();
      JSONObject seed;
      try (InputStream in = context.getAssets().open("demo.json")) {
        seed = new JSONObject(new String(Island.read(in, 2000000), StandardCharsets.UTF_8));
      }
      groups = seed.getJSONArray("demoBoards");
      db.beginTransaction();
      try {
        long now = System.currentTimeMillis();
        JSONArray demos = seed.getJSONArray("demos");
        for (int i = 0; i < demos.length(); i++) {
          JSONObject raw = demos.getJSONObject(i);
          String k = raw.getString("key");
          int stored = seed.getJSONObject("local").optInt(k);
          JSONArray posts = raw.getJSONArray("posts");
          putTopic(k, raw, raw.getString("board"), raw.getInt("total"), (posts.length() + 14) / 15);
          for (int j = 0; j < posts.length(); j++)
            putPost(k, posts.getJSONObject(j), j + 1, j / 15 + 1, j < stored);
          if (stored > 0)
            db.execSQL(
                "UPDATE topics SET archived=? WHERE k=?", new Object[] {now - i * 42000000L, k});
          JSONObject pos = seed.getJSONObject("position").optJSONObject(k);
          if (pos != null)
            db.execSQL(
                "UPDATE topics SET lastNo=?,lastN=?,viewed=? WHERE k=?",
                new Object[] {pos.getLong("no"), pos.getInt("n"), now + pos.getLong("t"), k});
        }
        for (String field : new String[] {"follow", "list"}) {
          JSONArray a = seed.getJSONArray(field);
          for (int j = 0; j < a.length(); j++)
            flag(a.getString(j), field.equals("list") ? "watch" : "follow", true);
        }
        JSONArray msgs = seed.getJSONArray("messages");
        for (int i = 0; i < msgs.length(); i++) {
          JSONObject m = msgs.getJSONObject(i);
          db.execSQL(
              "INSERT INTO inbox VALUES(?,?,?,?,?,0)",
              new Object[] {
                m.getString("key"),
                now + m.getLong("at"),
                m.getInt("add"),
                m.getInt("po"),
                m.getInt("words")
              });
        }
        JSONArray bookmarks = seed.getJSONArray("marks");
        for (int i = bookmarks.length() - 1; i >= 0; i--) {
          JSONObject m = bookmarks.getJSONObject(i);
          Floor p = floor(m.getString("key"), m.getLong("no"));
          if (p != null) mark(p, m.getString("note"));
        }
        db.execSQL("INSERT INTO setup VALUES('boards',?)", new Object[] {groups.toString()});
        db.setTransactionSuccessful();
      } finally {
        db.endTransaction();
      }
    } else groups = new JSONArray(value);
    demoBoards = new String[groups.length()];
    for (int i = 0; i < groups.length(); i++) demoBoards[i] = groups.getString(i);
  }

  long count(String sql, String... args) {
    return DatabaseUtils.longForQuery(db, sql, args);
  }

  String single(String sql, String... args) {
    try (Cursor c = db.rawQuery(sql, args)) {
      return c.moveToFirst() && !c.isNull(0) ? c.getString(0) : "";
    }
  }

  ArrayList<Topic> topics(String where, String... args) {
    ArrayList<Topic> list = new ArrayList<>();
    try (Cursor c = db.rawQuery("SELECT * FROM topics WHERE " + where, args)) {
      while (c.moveToNext()) list.add(new Topic(c));
    }
    return list;
  }

  Topic topic(String k) {
    if (k == null) return null;
    ArrayList<Topic> list = topics("k=?", k);
    return list.isEmpty() ? null : list.get(0);
  }

  ArrayList<Floor> posts(String where, String... args) {
    ArrayList<Floor> list = new ArrayList<>();
    try (Cursor c = db.rawQuery("SELECT * FROM posts WHERE " + where, args)) {
      while (c.moveToNext()) list.add(new Floor(c));
    }
    return list;
  }

  Floor floor(String k, long no) {
    ArrayList<Floor> a = posts("k=? AND no=?", k, String.valueOf(no));
    return a.isEmpty() ? null : a.get(0);
  }

  int saved(String k) {
    return (int) count("SELECT COUNT(*) FROM posts WHERE k=? AND saved=1", k);
  }

  boolean cached(String k, int page, boolean local) {
    return count(
            "SELECT COUNT(*) FROM cached WHERE k=? AND page=?" + (local ? " AND saved=1" : ""),
            k,
            String.valueOf(page))
        > 0;
  }

  void putTopic(String k, JSONObject x, String board, int total, int pages) {
    long id = x.optLong("no", x.optLong("id"));
    String intro = x.optString("body", x.optString("intro"));
    String title = x.optString("title");
    if (title.isEmpty() || "无标题".equals(title)) title = intro.replaceAll("\\s+", " ").trim();
    if (title.length() > 62) title = title.substring(0, 62) + "…";
    if (title.isEmpty()) title = "No." + id;
    db.execSQL("INSERT OR IGNORE INTO topics(k,id) VALUES(?,?)", new Object[] {k, id});
    db.execSQL(
        "UPDATE topics SET board=?,title=?,author=?,stamp=?,photo=?,intro=?,total=?,pages=? WHERE"
            + " k=?",
        new Object[] {
          board,
          title,
          x.optString("author", "匿名"),
          x.optString("time"),
          x.optString("photo"),
          intro,
          total,
          pages,
          k
        });
    if (x.optJSONArray("tags") != null) {
      ArrayList<String> tags = new ArrayList<>();
      JSONArray a = x.optJSONArray("tags");
      for (int i = 0; i < a.length(); i++) tags.add(a.optString(i));
      tags(k, android.text.TextUtils.join(" ", tags));
    }
  }

  void putPost(String k, JSONObject p, int n, int page, boolean saved) {
    String body = p.optString("body");
    long ref = p.optLong("ref");
    if (ref == 0) {
      Matcher m = REF.matcher(body);
      if (m.find()) ref = Long.parseLong(m.group(1));
    }
    long no = p.optLong("no");
    db.execSQL(
        "INSERT OR REPLACE INTO posts(k,no,n,page,author,stamp,body,po,ref,photo,saved)"
            + " VALUES(?,?,?,?,?,?,?,?,?,?,MAX(?,COALESCE((SELECT saved FROM posts WHERE k=? AND"
            + " no=?),0)))",
        new Object[] {
          k,
          no,
          n,
          page,
          p.optString("author", "匿名"),
          p.optString("time"),
          body,
          p.optBoolean("po") ? 1 : 0,
          ref,
          p.optString("photo"),
          saved ? 1 : 0,
          k,
          no
        });
  }

  void position(String k, long no, int n, int y) {
    db.execSQL(
        "UPDATE topics SET lastNo=?,lastN=?,offsetY=?,viewed=? WHERE k=?",
        new Object[] {no, n, Math.max(0, y), System.currentTimeMillis(), k});
  }

  void flag(String k, String kind, boolean on) {
    if (!"watch".equals(kind) && !"hidden".equals(kind) && !"follow".equals(kind))
      throw new IllegalArgumentException();
    db.execSQL(
        "UPDATE topics SET "
            + kind
            + "=?,known=CASE WHEN known=0 THEN total ELSE known END WHERE k=?",
        new Object[] {on ? 1 : 0, k});
  }

  void tags(String k, String words) {
    db.execSQL("UPDATE topics SET tags=? WHERE k=?", new Object[] {words, k});
  }

  void mark(Floor p, String label) {
    if (label.isEmpty())
      db.delete("marks", "k=? AND no=?", new String[] {p.k, String.valueOf(p.no)});
    else
      db.execSQL(
          "INSERT OR REPLACE INTO marks VALUES(?,?,?,?,?)",
          new Object[] {p.k, p.no, p.n, label, System.currentTimeMillis()});
  }

  void save(String k, boolean on) {
    db.beginTransaction();
    try {
      db.execSQL("UPDATE posts SET saved=? WHERE k=?", new Object[] {on ? 1 : 0, k});
      db.execSQL("UPDATE cached SET saved=? WHERE k=?", new Object[] {on ? 1 : 0, k});
      db.execSQL(
          "UPDATE topics SET archived=? WHERE k=?",
          new Object[] {on ? System.currentTimeMillis() : 0, k});
      if (!on && k.startsWith("x")) {
        db.delete("cached", "k=?", new String[] {k});
        db.delete("posts", "k=?", new String[] {k});
      }
      if (!on && k.startsWith("i")) {
        for (String table : new String[] {"topics", "posts", "marks"})
          db.delete(table, "k=?", new String[] {k});
      }
      db.setTransactionSuccessful();
    } finally {
      db.endTransaction();
    }
  }

  void listing(JSONObject op, String board) {
    String k = "x" + op.optInt("no");
    int size = op.optInt("replies") + 1;
    putTopic(k, op, board, size, Math.max(1, (size + 17) / 19));
  }

  Topic merge(JSONObject payload, String board, boolean forceSave) throws Exception {
    JSONObject op = payload.getJSONObject("op");
    String k = "x" + op.getInt("no");
    JSONArray replies = payload.getJSONArray("replies");
    int page = payload.getInt("page"), pages = payload.getInt("pages");
    db.beginTransaction();
    try {
      Topic old = topic(k);
      boolean saved = forceSave || (old != null && old.archived);
      if (old != null && !old.board.equals("X 岛")) board = old.board;
      if (page > 1 && replies.length() > 0 && !cached(k, page, false)) {
        boolean allOld = true;
        for (int i = 0; i < replies.length(); i++) {
          if (floor(k, replies.getJSONObject(i).getLong("no")) == null) {
            allOld = false;
            break;
          }
        }
        if (allOld) throw new IllegalStateException("重复页");
      }
      putTopic(k, op, board, payload.getInt("total"), pages);
      putPost(k, op, 1, 1, saved);
      for (int i = 0; i < replies.length(); i++)
        putPost(k, replies.getJSONObject(i), 2 + (page - 1) * 19 + i, page, saved);
      db.execSQL(
          "INSERT OR REPLACE INTO cached VALUES(?,?,?)", new Object[] {k, page, saved ? 1 : 0});
      if (saved)
        db.execSQL(
            "UPDATE topics SET archived=? WHERE k=?", new Object[] {System.currentTimeMillis(), k});
      db.setTransactionSuccessful();
    } finally {
      db.endTransaction();
    }
    return topic(k);
  }

  void clearTemp() {
    db.execSQL("DELETE FROM posts WHERE k LIKE 'x%' AND saved=0");
    db.execSQL("DELETE FROM cached WHERE saved=0");
    db.execSQL(
        "DELETE FROM topics WHERE k LIKE 'x%' AND archived=0 AND follow=0 AND watch=0 AND viewed=0"
            + " AND hidden=0 AND tags='' AND k NOT IN (SELECT target FROM drafts)");
  }

  JSONObject rules(JSONObject options) throws Exception {
    JSONObject rules = new JSONObject(options.toString());
    JSONArray follow = new JSONArray(), list = new JSONArray(), refs = new JSONArray();
    try (Cursor c =
        db.rawQuery(
            "SELECT t.k,t.id,t.total,t.follow,t.watch,CASE WHEN c.page IS NULL THEN 0 ELSE "
                + "(SELECT COALESCE(MAX(p.no),0) FROM posts p WHERE p.k=t.k) END "
                + "FROM topics t LEFT JOIN cached c ON c.k=t.k AND c.page=t.pages "
                + "WHERE t.k LIKE 'x%' AND (t.follow=1 OR t.watch=1) ORDER BY t.id DESC",
            null)) {
      while (c.moveToNext()) {
        int id = c.getInt(1);
        if (c.getInt(3) == 1) follow.put(id);
        if (c.getInt(4) == 1) list.put(id);
        long latest = c.getLong(5);
        refs.put(obj("id", id, "total", c.getInt(2), "latest", latest));
      }
    }
    return rules.put("list", list).put("follow", follow).put("refs", refs);
  }

  String draftKey(String k, long quote) {
    return k + ":" + quote;
  }

  void draft(String target, long quote, String board, String title, String body) {
    String key = draftKey(target, quote);
    if (title.trim().isEmpty() && body.trim().isEmpty())
      db.delete("drafts", "k=?", new String[] {key});
    else
      db.execSQL(
          "INSERT OR REPLACE INTO drafts VALUES(?,?,?,?,?,?,?)",
          new Object[] {key, target, quote, board, title, body, System.currentTimeMillis()});
  }

  String testPost(Topic t, String board, String heading, String text, long quote) {
    long id = System.currentTimeMillis();
    String k = t == null ? "s" + id : t.k;
    int n = t == null ? 1 : t.total + 1;
    JSONObject p =
        obj(
            "no",
            id,
            "author",
            "IslandR",
            "body",
            text,
            "time",
            "刚刚",
            "ref",
            quote,
            "po",
            t == null || k.startsWith("s"),
            "title",
            heading);
    db.beginTransaction();
    try {
      if (t == null) putTopic(k, p, board, 1, 1);
      else
        db.execSQL(
            "UPDATE topics SET total=?,pages=? WHERE k=?", new Object[] {n, (n + 14) / 15, k});
      putPost(k, p, n, (n + 14) / 15, true);
      if (t == null) save(k, true);
      position(k, id, n, 0);
      db.setTransactionSuccessful();
    } finally {
      db.endTransaction();
    }
    return k;
  }
}
