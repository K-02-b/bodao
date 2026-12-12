package app.bodao.mobile;

import android.database.Cursor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

final class ArticleFile {
  final String key;
  final long id;
  final JSONObject meta;
  final JSONArray posts;

  ArticleFile(String text) throws Exception {
    Object all = new JSONTokener(text).nextValue();
    JSONObject data = all instanceof JSONObject ? (JSONObject) all : new JSONObject();
    meta = data.optJSONObject("thread") != null ? data.getJSONObject("thread") : new JSONObject();
    if (data.has("posts")) all = data.get("posts");
    else if (data.has("data")) all = data.get("data");
    if (all instanceof JSONArray) posts = (JSONArray) all;
    else if (all instanceof JSONObject) {
      JSONObject paged = (JSONObject) all;
      ArrayList<Integer> keys = new ArrayList<>();
      Iterator<String> it = paged.keys();
      while (it.hasNext()) {
        String k = it.next();
        if (k.matches("[0-9]{1,6}") && paged.optJSONArray(k) != null) keys.add(Integer.parseInt(k));
      }
      Collections.sort(keys);
      posts = new JSONArray();
      for (int page : keys) {
        JSONArray group = paged.getJSONArray(String.valueOf(page));
        for (int i = 0; i < group.length(); i++) posts.put(group.getJSONObject(i));
      }
    } else throw new IllegalArgumentException();
    JSONObject head = posts.getJSONObject(0);
    id =
        meta.optLong(
            "threadId", meta.optLong("thread_id", head.optLong("threadId", head.optLong("id"))));
    if (id <= 0) throw new IllegalArgumentException();
    key = "i" + id;
  }

  private boolean truth(JSONObject p, String key) {
    return p.optBoolean(key) || "1".equals(p.optString(key));
  }

  private String clean(String s, int limit) {
    if (s == null || s.equals("null")) return "";
    return s.contains("<") || s.contains("&")
        ? IslandData.plain(s, limit)
        : s.substring(0, Math.min(s.length(), limit)).trim();
  }

  void save(Library lib) throws Exception {
    lib.db.beginTransaction();
    try {
      lib.db.delete("posts", "k=?", new String[] {key});
      HashSet<Long> seen = new HashSet<>();
      int n = 0;
      JSONObject head = null;
      for (int i = 0; i < posts.length(); i++) {
        JSONObject raw = posts.getJSONObject(i);
        long no = raw.optLong("id", raw.optLong("no"));
        if (raw.optLong("threadId", raw.optLong("thread_id", id)) != id)
          throw new IllegalArgumentException();
        if (no <= 0 || no == 9999999 || !seen.add(no)) continue;
        String publicId =
            raw.optString("user_hash", raw.optString("author", raw.optString("cookie")));
        if (publicId.isEmpty()
            || publicId.length() > 24
            || publicId.contains("=")
            || publicId.contains(";")) publicId = "匿名";
        String body =
            raw.has("bodaoText")
                ? raw.optString("bodaoText")
                : clean(
                    raw.optString("content", raw.optString("body", raw.optString("text"))), 32000);
        String stamp =
            raw.optString(
                "time",
                raw.optString(
                    "now", raw.optString("timestamp", raw.optString("createdAt", "已导入"))));
        if (stamp.matches("[0-9]{10}([0-9]{3})?"))
          stamp = Library.day(Long.parseLong(stamp) * (stamp.length() == 10 ? 1000 : 1));
        if (body.isEmpty()) body = raw.optString("img").isEmpty() ? "[无正文]" : "[原归档含图片]";
        JSONObject p =
            Library.obj(
                "no",
                no,
                "body",
                body,
                "author",
                publicId,
                "time",
                stamp,
                "ref",
                raw.optLong("ref"),
                "po",
                no == id || truth(raw, "isPo") || truth(raw, "is_po") || truth(raw, "po"));
        n++;
        if (head == null)
          head =
              new JSONObject(p.toString())
                  .put("title", clean(meta.optString("title", raw.optString("title")), 70))
                  .put("no", id);
        lib.putPost(key, p, n, (n + 14) / 15, true);
      }
      if (n == 0 || head == null) throw new IllegalArgumentException();
      lib.putTopic(key, head, meta.optString("board", "本地导入"), n, (n + 14) / 15);
      StringBuilder tags = new StringBuilder("导入");
      JSONArray items = meta.optJSONArray("tags");
      if (items != null)
        for (int i = 0; i < items.length() && i < 24; i++) {
          JSONObject tag = items.optJSONObject(i);
          String name =
              tag == null
                  ? items.optString(i)
                  : tag.optString("tagName", tag.optString("tag_name"));
          if (!name.isEmpty()) tags.append(" ").append(clean(name, 30));
        }
      lib.tags(key, tags.toString());
      lib.db.execSQL(
          "UPDATE topics SET archived=? WHERE k=?", new Object[] {System.currentTimeMillis(), key});
      lib.db.setTransactionSuccessful();
    } finally {
      lib.db.endTransaction();
    }
  }

  static String export(Library lib, Library.Topic t, boolean local, boolean po, String ext)
      throws Exception {
    StringBuilder out = new StringBuilder();
    boolean md = ext.equals("md"), json = ext.equals("json");
    JSONObject header =
        Library.obj(
            "title",
            t.title,
            "threadId",
            t.id,
            "board",
            t.board,
            "cookie",
            t.author,
            "tags",
            new JSONArray(java.util.Arrays.asList(t.tags.split("\\s+"))));
    if (json) out.append("{\"thread\":").append(header).append(",\"posts\":[");
    else out.append(md ? "# " : "").append(t.title).append(" · No.").append(t.id).append("\n\n");
    int count = 0;
    try (Cursor rows =
        lib.db.rawQuery(
            "SELECT * FROM posts WHERE k=?"
                + (local ? " AND saved=1" : "")
                + (po ? " AND po=1" : "")
                + " ORDER BY n,no",
            new String[] {t.k})) {
      while (rows.moveToNext()) {
        Library.Floor p = new Library.Floor(rows);
        String content =
            (p.ref > 0 && !p.body.contains(">>No." + p.ref) ? ">>No." + p.ref + "\n" : "") + p.body;
        if (json) {
          if (count > 0) out.append(',');
          out.append(
              Library.obj(
                  "id",
                  p.no,
                  "threadId",
                  t.id,
                  "content",
                  content,
                  "bodaoText",
                  p.body,
                  "isPo",
                  p.po,
                  "time",
                  p.stamp,
                  "pageNum",
                  p.n == 1 ? 0 : p.page,
                  "ref",
                  p.ref,
                  "cookie",
                  p.author));
        } else {
          out.append(md ? "## " : "")
              .append(p.n)
              .append(" 楼 · ")
              .append(p.author)
              .append(p.po ? " (PO)" : "")
              .append(" · No.")
              .append(p.no)
              .append(" · ")
              .append(p.stamp)
              .append("\n\n")
              .append(content)
              .append("\n\n");
        }
        count++;
      }
    }
    if (count == 0) throw new IllegalArgumentException();
    if (json) out.append("]}");
    return out.toString();
  }
}
