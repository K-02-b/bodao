package app.bodao.mobile;

import android.app.AlertDialog;
import android.database.Cursor;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONArray;
import org.json.JSONObject;

final class Catalog extends Kit {
  Catalog(MainActivity main) {
    super(main);
  }

  void boards() {
    LinearLayout box = col();
    AlertDialog dialog = sheet("选择版块", box);
    cell(box, R.drawable.ic_archive, "离线阅读", "暂停联网，只看本机已存内容", () -> {
      dialog.dismiss();
      a.offline(true);
    });
    for (boolean real : new boolean[]{true, false}) {
      heading(box, real ? "X 岛在线 · 手机直连" : "体验区 · 虚构示例，仅本机试发");
      String[] names = real ? IslandData.BOARDS : lib.demoBoards;
      for (int start = 0; start < names.length; start += 3) {
        LinearLayout line = add(box, row());
        pad(line, 9, 0);
        for (int j = start; j < start + 3; j++) {
          if (j >= names.length) { spacer(line); continue; }
          String name = names[j];
          boolean active = a.online() && a.isLive() == real && a.board.equals(name);
          TextView item = grow(line, button(name, () -> {
            if (!a.connected) { a.message("当前无网络，可先看本机归档"); return; }
            dialog.dismiss();
            if (active) a.scroll.smoothScrollTo(0, 0);
            else if (a.manualOffline) {
              confirm("恢复联网？", "退出离线阅读后，已开启的查新也会恢复。", "恢复并进入", () -> {
                a.manualOffline = false;
                a.switchBoard(real, name);
              });
            } else a.switchBoard(real, name);
          }));
          item.setTextColor(active ? blue : ink);
          item.setTextSize(13);
          pad(item, 2, 4);
          surface(item, active ? soft : panel, 10);
          margin(item, 4, 4);
        }
      }
    }
    dialog.show();
  }

  void sources() {
    choose(
        "浏览来源",
        new String[] {"体验区 · 虚构示例", "X 岛在线 · 手机直连", "离线阅读 · 只看本机"},
        i -> {
          if (i == 2) {
            a.offline(true);
            return;
          }
          if (!a.connected && i == 1) {
            a.message("当前没有网络，可先看本机副本");
            return;
          }
          if (a.manualOffline && i == 0) {
            confirm("恢复联网？", "退出离线阅读后，已开启的查新也会恢复。", "恢复并进入", () -> {
              a.manualOffline = false;
              a.switchBoard(false, "时间线");
            });
          } else a.switchBoard(i == 1, i == 1 ? "综合版1" : "时间线");
        });
  }

  void menu(Library.Topic t) {
    ArrayList<String> names = new ArrayList<>();
    ArrayList<Runnable> actions = new ArrayList<>();
    if (t.imported()) {
      names.add("接回 X 岛原串");
      actions.add(() -> link(t.k));
    }
    if (!t.imported()) {
      names.add(t.follow ? "取消订阅" : "订阅追更");
      actions.add(() -> a.options.toggleKey(t, "follow"));
      names.add(t.watch ? "移出单独提醒名单" : "加入单独提醒名单");
      actions.add(() -> a.options.toggleKey(t, "watch"));
    }
    names.add(t.archived ? "管理本机归档" : "保存到本机");
    actions.add(() -> archive(t));
    names.add("消息提醒设置");
    actions.add(() -> a.openPage(a.options::reminders));
    names.add("编辑标签");
    actions.add(
        () ->
            ask(
                "编辑标签",
                t.tags,
                "多个标签用空格分开",
                false,
                x -> {
                  lib.tags(t.k, x);
                  a.redraw();
                }));
    names.add("导出文字");
    actions.add(() -> export(t, false));
    names.add("复制串号");
    actions.add(() -> a.copy("No." + t.id));
    if (t.live()) {
      names.add("在原站打开");
      actions.add(() -> a.external("/t/" + t.id));
    }
    names.add("屏蔽这条串");
    actions.add(
        () -> {
          lib.flag(t.k, "hidden", true);
          a.root(0);
          a.message("已屏蔽，可在阅读设置解除");
        });
    choose(t.title, names.toArray(new String[0]), i -> actions.get(i).run());
  }

  static final class Board extends Kit implements Runnable {
    final ArrayList<String> fetched = new ArrayList<>();
    int page = 1, visible = 12;
    boolean pending;
    String error = "";

    Board(MainActivity a) {
      super(a);
    }

    void fetch() {
      if (pending) return;
      pending = true;
      error = "";
      final String board = a.board;
      final int index = page;
      a.background(
          () -> {
            try {
              JSONArray data = a.api.board(board, index).getJSONArray("items");
              ArrayList<String> next = new ArrayList<>();
              for (int i = 0; i < data.length(); i++) {
                JSONObject op = data.getJSONObject(i);
                lib.listing(op, board);
                next.add("x" + op.getInt("no"));
              }
              a.ui(
                  () -> {
                    fetched.clear();
                    fetched.addAll(next);
                    pending = false;
                    if (a.current() == this) a.redraw();
                  });
            } catch (Exception e) {
              a.ui(
                  () -> {
                    pending = false;
                    error = "本页未能读取，请检查网络或原站访问权限。";
                    if (a.current() == this) a.redraw();
                  });
            }
          });
    }

    void refresh(int p) {
      if (pending) return;
      page = p;
      fetched.clear();
      error = "";
      visible = 12;
      a.stack.peek().y = 0;
      a.draw();
    }

    @Override
    public void run() {
      theme();
      LinearLayout bar = row();
      pad(bar, 11, 4);
      add(a.head, bar, FULL, 57);
      ImageView logo = new ImageView(a);
      logo.setImageResource(R.drawable.launcher);
      add(bar, logo, 30, 30);
      gap(bar, 6);
      TextView brand = text("泊岛", 21, ink, true);
      add(bar, brand);
      action(brand, a.catalog::sources);
      gap(bar, 8);
      TextView mode =
          button(!a.online() ? "本机 ▾" : a.isLive() ? "X 岛在线 ▾" : "体验区 ▾", a.catalog::sources);
      surface(mode, soft, 16);
      mode.setTextSize(12);
      mode.setMinHeight(0);
      pad(mode, 9, 2);
      add(bar, mode, WRAP, 30);
      spacer(bar);
      tool(bar, R.drawable.ic_search, "搜索", () -> a.openPage(() -> a.catalog.search(null, false)));
      tool(
          bar, R.drawable.ic_squarestack, "最近阅读", () -> a.openPage(() -> a.catalog.history(false)));
      tool(
          bar,
          R.drawable.ic_bell,
          "消息中心",
          a.options.unread() > 0 ? blue : ink,
          () -> a.openPage(a.options::inbox));
      if (a.online()) {
        String[] names = a.isLive() ? IslandData.BOARDS : lib.demoBoards;
        LinearLayout switcher = add(a.head, row());
        tabs(
            grow(switcher, col()),
            names,
            a.board,
            name -> {
              if (name.equals(a.board)) {
                if (a.scroll.getScrollY() > 0) a.scroll.smoothScrollTo(0, 0);
                else refresh(page);
              }
              else a.switchBoard(a.isLive(), name);
            });
        tool(switcher, R.drawable.ic_layoutgrid, "全部版块", a.catalog::boards);
      }
      if (!a.online() || "时间线".equals(a.board) || a.isLive() && page == 1 && "综合版1".equals(a.board))
        a.catalog.banner();
      ArrayList<Library.Topic> list;
      if (!a.online())
        list =
            lib.topics("archived>0 AND hidden=0" + scope() + " ORDER BY archived DESC LIMIT 100");
      else if (a.isLive()) {
        LinearLayout note = row();
        pad(note, 16, 1);
        grow(note, text("X 岛 · 原站直连 · 第 " + page + " 页", 12, muted, false));
        add(note, button("刷新", () -> refresh(page)));
        add(a.body, note);
        if (fetched.isEmpty()) {
          if (error.isEmpty() && !pending) fetch();
          note(a.body, error.isEmpty() ? "正在读取版块…" : error);
          if (!error.isEmpty()) primary(a.body, "重试", () -> refresh(page));
          return;
        }
        list = new ArrayList<>();
        for (String k : fetched) {
          Library.Topic t = lib.topic(k);
          if (t != null && !t.hidden) list.add(t);
        }
      } else {
        boolean hot = "热榜".equals(a.board);
        String order =
            hot
                ? "total DESC"
                : "CASE WHEN k LIKE 's%' THEN 0 WHEN k='d0' THEN 2 ELSE 1 END,id DESC";
        String where = "(k LIKE 'd%' OR k LIKE 's%') AND hidden=0";
        if (hot || "时间线".equals(a.board))
          list =
              lib.topics(
                  where
                      + " ORDER BY "
                      + (hot
                          ? order
                          : "CASE WHEN k LIKE 's%' THEN 0 WHEN k='d0' THEN 2 ELSE 1 END, CASE WHEN"
                              + " k LIKE 's%' THEN -id ELSE id END")
                      + " LIMIT 120");
        else list = lib.topics(where + " AND board=? ORDER BY " + order + " LIMIT 120", a.board);
      }
      int emitted = 0;
      for (Library.Topic t : list) {
        if (lib.count("SELECT COUNT(*) FROM muted WHERE author=?", t.author) > 0) continue;
        if (emitted++ >= visible) break;
        a.catalog.card(t);
      }
      if (emitted == 0) note(a.body, "这里暂时没有内容，可以切换其他版块。");
      if (emitted > visible)
        add(
            a.body,
            button(
                "加载更多",
                () -> {
                  visible += 12;
                  a.redraw();
                }));
      else if (a.isLive() && a.online()) {
        LinearLayout pages = row();
        if (page > 1) grow(pages, button("上一页", () -> refresh(page - 1)));
        grow(pages, text("第 " + page + " 页", 14, muted, false)).setGravity(Gravity.CENTER);
        if (page < 100) grow(pages, button("下一页", () -> refresh(page + 1)));
        add(a.body, pages);
      }
    }
  }

  void banner() {
    ArrayList<Library.Topic> list =
        lib.topics(
            "viewed>0 AND hidden=0"
                + scope()
                + (a.online() ? "" : " AND archived>0")
                + " ORDER BY viewed DESC LIMIT 1");
    if (list.isEmpty()) return;
    Library.Topic t = list.get(0);
    FrameLayout box = new FrameLayout(a);
    surface(box, 0xffe1f0ff, 18);
    box.setClipToOutline(true);
    ImageView sea = new ImageView(a);
    sea.setImageResource(R.drawable.cape);
    sea.setScaleType(ImageView.ScaleType.FIT_XY);
    box.addView(sea, FULL, FULL);
    LinearLayout layer = col();
    layer.setGravity(Gravity.CENTER_VERTICAL);
    pad(layer, 15, 7);
    add(layer, text("继续阅读", 12, 0xff2659c5, true));
    gap(layer, 6);
    TextView title = limit(text(t.title, 17, 0xff172c50, true), 1);
    title.setMaxWidth(dp(190));
    add(layer, title, WRAP, WRAP);
    gap(layer, 5);
    JSONObject msg = a.options.notice(t.k);
    add(
        layer,
        text(
            "读到 "
                + t.lastN
                + " 楼"
                + (a.online() && msg != null
                    ? "   +" + msg.optInt("add") + " 新回复"
                    : t.archived ? "   已归档" : ""),
            12,
            0xff365d8a,
            false));
    gap(layer, 9);
    LinearLayout meter = row();
    surface(meter, 0xffc9def8, 4);
    View fill = new View(a);
    surface(fill, BLUE, 4);
    add(meter, fill, Math.min(136, Math.max(2, t.lastN * 136 / Math.max(1, t.total))), 3);
    add(layer, meter, 136, 3);
    box.addView(layer, FULL, FULL);
    add(a.body, box, FULL, 118);
    margin(box, 14, 12);
    box.setContentDescription("继续阅读 " + t.title);
    action(box, () -> a.read(t.k, 0, 0));
  }

  void card(Library.Topic t) {
    LinearLayout card = col();
    pad(card, 16, 4);
    LinearLayout meta = row();
    TextView board = text(t.board, 12, blue, true);
    surface(board, soft, 6);
    pad(board, 6, 3);
    add(meta, board);
    gap(meta, 7);
    grow(meta, limit(text(t.author + " · " + t.stamp, 12, muted, false), 1));
    tool(meta, R.drawable.ic_ellipsis, "更多操作", muted, () -> menu(t));
    add(card, meta, FULL, 36);
    LinearLayout hit = row();
    LinearLayout copy = grow(hit, col());
    if (!t.live() || !t.intro.replaceAll("\\s+", " ").startsWith(t.title)) {
      add(copy, limit(text(t.title, 16, ink, true), 2));
      gap(copy, 5);
    }
    TextView intro = limit(text(t.intro, 15, sub, false), t.live() ? 5 : 3);
    intro.setLineSpacing(0, 1.36f);
    add(copy, intro);
    if (!a.pref.getBoolean("noPics", false) && !t.photo.isEmpty()) {
      gap(hit, 12);
      add(hit, image(t.photo), 87, 82);
    }
    action(card, () -> a.read(t.k, 0, 0));
    card.setOnLongClickListener(
        v -> {
          menu(t);
          return true;
        });
    add(card, hit);
    gap(card, 5);
    LinearLayout controls = row();
    TextView no = grow(controls, text("No." + t.id, 12, muted, false));
    action(no, () -> a.copy("No." + t.id));
    TextView replies = button(Math.max(0, t.total - 1) + " 回复", () -> a.compose(t.k, 0, null));
    replies.setTextSize(13);
    replies.setContentDescription(t.imported() ? "接回原串" : "回复 " + t.title);
    pad(replies, 5, 4);
    add(controls, replies);
    tool(
        controls,
        R.drawable.ic_star,
        t.follow ? "取消订阅" : "订阅",
        t.follow ? blue : muted,
        () -> a.options.toggleKey(t, "follow"));
    tool(
        controls,
        t.archived ? R.drawable.ic_circlecheck : R.drawable.ic_archive,
        t.archived ? "管理归档" : "保存归档",
        t.archived ? blue : muted,
        () -> archive(t));
    TextView arch = text(t.archived ? "已归档" : "归档", 12, t.archived ? blue : muted, false);
    add(controls, arch);
    action(arch, () -> archive(t));
    add(card, controls);
    add(a.body, card);
    divider(a.body);
  }

  void entry(LinearLayout body, Library.Topic t, JSONObject msg) {
    LinearLayout row = row();
    pad(row, 15, 12);
    if (!t.photo.isEmpty() && !a.pref.getBoolean("noPics", false)) add(row, image(t.photo), 66, 78);
    else {
      TextView cover =
          limit(text(t.title.substring(0, Math.min(5, t.title.length())), 14, WHITE, true), 3);
      cover.setGravity(Gravity.CENTER);
      surface(cover, t.id % 2 == 1 ? 0xff24344e : 0xff4975b9, 10);
      pad(cover, 10, 6);
      add(row, cover, 62, 78);
    }
    gap(row, 12);
    LinearLayout copy = grow(row, col());
    add(copy, limit(text(t.title, 16, ink, true), 2));
    gap(copy, 6);
    int stored = t.archived ? lib.saved(t.k) : 0;
    add(
        copy,
        limit(
            text(
                t.board + " · " + (t.archived ? "已存 " + stored + " 楼" : t.total + " 楼"),
                12,
                muted,
                false),
            1));
    gap(copy, 5);
    add(copy, text(t.viewed > 0 ? "读到 " + t.lastN + " 楼" : "未读", 12, muted, false));
    action(copy, () -> a.read(t.k, 0, 0));
    action(row, () -> a.read(t.k, 0, 0));
    LinearLayout side = col();
    side.setGravity(Gravity.CENTER_HORIZONTAL);
    tool(side, R.drawable.ic_ellipsis, "串操作", muted, () -> menu(t));
    if (msg != null) add(side, button("+" + msg.optInt("add"), () -> a.options.openNotice(t.k)));
    else if (t.k.equals(a.downloading)) add(side, button("暂停", () -> a.pause.set(true)));
    else if (!t.archived) add(side, button("归档", () -> archive(t)));
    else if (a.online() && (t.total > stored || t.live()))
      add(side, button(t.live() ? "更新" : "补 " + (t.total - stored) + " 楼", () -> save(t, true)));
    else {
      TextView tag = text("已存", 12, mint, false);
      tag.setGravity(Gravity.CENTER);
      add(side, tag, FULL, 32);
    }
    // Reserve space for the whole action, including extra digits after a long absence.
    View last = side.getChildAt(side.getChildCount() - 1);
    if (last instanceof TextView) {
      TextView cta = (TextView) last;
      pad(cta, 2, 4);
      cta.setSingleLine(true);
      cta.setEllipsize(android.text.TextUtils.TruncateAt.END);
      cta.setAutoSizeTextTypeUniformWithConfiguration(
          10, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
      cta.getLayoutParams().height = dp(42);
    }
    add(row, side, 76, WRAP);
    add(body, row);
    divider(body);
  }

  static final class Archive extends Kit implements Runnable {
    int limit = 35;
    String tag = "";
    boolean byReading;

    Archive(MainActivity a) {
      super(a);
    }

    public void run() {
      theme();
      LinearLayout top = title("本机归档", false);
      tool(top, R.drawable.ic_search, "搜索本机", () -> a.openPage(() -> a.catalog.search(null, true)));
      tool(top, R.drawable.ic_folderinput, "导入归档", a.catalog::importMenu);
      String criteria = "archived>0 AND hidden=0" + scope();
      long total = lib.count("SELECT COUNT(*) FROM topics WHERE " + criteria);
      long posts =
          lib.count(
              "SELECT COUNT(*) FROM posts WHERE saved=1 AND k IN (SELECT k FROM topics WHERE "
                  + criteria
                  + ")");
      LinearLayout stats = col();
      surface(stats, soft, 18);
      pad(stats, 18, 16);
      add(stats, text(a.online() ? "●  已保存在本机" : "●  离线可读", 13, mint, true));
      gap(stats, 6);
      add(stats, text(total + " 串　 " + posts + " 楼", 23, ink, true));
      gap(stats, 5);
      add(stats, text("点「更新」核对末页，继续补齐缺页", 12, blue, false));
      add(a.body, stats);
      margin(stats, 14, 14);
      if (a.downloading != null) add(a.body, button("正在归档 · 点此暂停", () -> a.pause.set(true)));
      LinearLayout line = row();
      pad(line, 10, 0);
      grow(
          line,
          button(
              "全部",
              () -> {
                tag = "";
                a.redraw();
              }));
      grow(
          line,
          button(
              "标签",
              () ->
                  ask(
                      "标签筛选",
                      tag,
                      "输入标签，留空显示全部",
                      false,
                      x -> {
                        tag = x;
                        a.redraw();
                      })));
      grow(line, button("书签", () -> a.openPage(() -> a.catalog.history(true))));
      grow(line, button("历史", () -> a.openPage(() -> a.catalog.history(false))));
      add(a.body, line);
      divider(a.body);
      LinearLayout sort = row();
      pad(sort, 17, 0);
      grow(sort, text(tag.isEmpty() ? "已归档 · " + total + " 串" : "# " + tag, 13, muted, false));
      add(
          sort,
          button(
              byReading ? "最近阅读 ↓" : "最近归档 ↓",
              () -> {
                byReading = !byReading;
                a.redraw();
              }));
      add(a.body, sort);
      List<Library.Topic> hits =
          lib.topics(
              criteria
                  + " AND instr(tags,?)>0 ORDER BY "
                  + (byReading ? "viewed" : "archived")
                  + " DESC LIMIT "
                  + limit,
              tag);
      for (Library.Topic t : hits) a.catalog.entry(a.body, t, null);
      if (hits.isEmpty()) note(a.body, "暂无匹配的归档。右上角可导入 JSON 或原串。");
      if (hits.size() == limit)
        add(
            a.body,
            button(
                "加载更多",
                () -> {
                  limit += 35;
                  a.redraw();
                }));
    }
  }

  void history(boolean marks) {
    title(marks ? "楼层书签" : "最近阅读", true);
    if (marks) {
      try (Cursor c =
          lib.db.rawQuery(
              "SELECT * FROM marks WHERE 1=1" + scope() + " ORDER BY created DESC LIMIT 500",
              null)) {
        if (c.getCount() == 0) note(a.body, "点楼层右侧的书签，可以给它起一个名字。");
        while (c.moveToNext()) {
          String k = Library.str(c, "k");
          long no = Library.lng(c, "no");
          int n = Library.num(c, "n");
          Library.Topic t = lib.topic(k);
          if (t == null) continue;
          LinearLayout r =
              cell(
                  a.body,
                  R.drawable.ic_bookmark,
                  Library.str(c, "note"),
                  t.title + " · 第 " + n + " 楼",
                  null);
          action(r, () -> a.read(k, n, no));
          tool(
              r,
              R.drawable.ic_x,
              "删除书签",
              () -> {
                lib.db.delete("marks", "k=? AND no=?", new String[] {k, String.valueOf(no)});
                a.redraw();
              });
        }
      }
    } else {
      List<Library.Topic> list =
          lib.topics("viewed>0 AND hidden=0" + scope() + " ORDER BY viewed DESC LIMIT 120");
      for (Library.Topic t : list)
        cell(
            a.body,
            R.drawable.ic_history,
            t.title,
            t.board + " · 读到 " + t.lastN + " 楼",
            () -> a.read(t.k, 0, 0));
      if (list.isEmpty()) note(a.body, "暂无阅读记录");
    }
  }

  void search(String only, boolean local) {
    title(only != null ? "串内搜索" : local ? "搜索本机" : "全文搜索", true);
    EditText field = field(a.head, "关键词、串号或楼号", "", 100, false);
    android.widget.CheckBox po = new android.widget.CheckBox(a);
    po.setText("只看 PO");
    po.setTextColor(sub);
    LinearLayout line = row();
    pad(line, 12, 0);
    add(line, po);
    spacer(line);
    add(a.head, line);
    ScrollView current = a.scroll;
    final int[] version = {0};
    Runnable refresh =
        () -> {
          if (current != a.scroll) return;
          int seq = ++version[0];
          String value = field.getText().toString().trim();
          a.body.removeAllViews();
          if (value.isEmpty()) {
            note(a.body, "搜索已归档和当前已加载的文字。多个关键词用空格分开。");
            return;
          }
          int number = number(value.replaceFirst("(?i)^(?:No\\.|>>|.*/t/)", "").split("\\?")[0]);
          if (number > 0 && number != 9999999 && only == null && a.online() && !local)
            cell(
                a.body,
                R.drawable.ic_globe,
                "打开 X 岛 No." + number,
                "",
                () -> a.read("x" + number, 1, 0));
          String query =
              "SELECT p.k,p.no,p.n,p.body,p.author,p.po,t.title FROM posts p JOIN topics t ON"
                  + " t.k=p.k WHERE t.hidden=0 AND p.author NOT IN (SELECT author FROM muted)";
          ArrayList<String> params = new ArrayList<>();
          if (only != null) {
            query += " AND p.k=?";
            params.add(only);
          }
          if (local || !a.online()) query += " AND p.saved=1";
          if (a.isLive() && only == null) query += " AND (p.k LIKE 'x%' OR p.k LIKE 'i%')";
          if (po.isChecked()) query += " AND p.po=1";
          for (String word : value.split("\\s+", 8)) {
            query +=
                " AND instr(lower(p.body||' '||p.author||' No.'||p.no||CASE WHEN p.n=1 THEN '"
                    + " '||t.title||' '||t.tags ELSE '' END),lower(?))>0";
            params.add(word);
          }
          final String sql = query + " ORDER BY t.archived DESC,p.n LIMIT 150";
          a.background(
              () -> {
                ArrayList<JSONObject> found = new ArrayList<>();
                try (Cursor c = lib.db.rawQuery(sql, params.toArray(new String[0]))) {
                  while (c.moveToNext())
                    found.add(
                        Library.obj(
                            "k",
                            c.getString(0),
                            "no",
                            c.getLong(1),
                            "n",
                            c.getInt(2),
                            "body",
                            c.getString(3),
                            "author",
                            c.getString(4),
                            "po",
                            c.getInt(5) == 1,
                            "title",
                            c.getString(6)));
                }
                a.ui(
                    () -> {
                      if (seq != version[0]
                          || current != a.scroll
                          || !field.getText().toString().trim().equals(value)) return;
                      current.scrollTo(0, 0);
                      note(
                          a.body, "找到 " + found.size() + (found.size() == 150 ? "+" : "") + " 个楼层");
                      for (JSONObject item : found) {
                        String text = item.optString("body");
                        int start = Math.max(0, text.indexOf(value.split("\\s+")[0]) - 18);
                        String excerpt = text.substring(start, Math.min(start + 90, text.length()));
                        cell(
                            a.body,
                            0,
                            item.optString("title") + " · " + item.optInt("n") + " 楼",
                            (item.optBoolean("po") ? "PO · " : "")
                                + item.optString("author")
                                + " · "
                                + excerpt,
                            () ->
                                a.read(item.optString("k"), item.optInt("n"), item.optLong("no")));
                      }
                    });
              });
        };
    add(line, button("搜索", refresh));
    field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
    field.setOnEditorActionListener(
        (v, x, e) -> {
          refresh.run();
          return true;
        });
    po.setOnCheckedChangeListener((v, b) -> refresh.run());
    changed(
        field,
        () -> {
          a.handler.removeCallbacks(refresh);
          a.handler.postDelayed(refresh, 260);
        });
    refresh.run();
    field.requestFocus();
  }

  void archive(Library.Topic t) {
    ArrayList<String> labels = new ArrayList<>();
    ArrayList<Runnable> tasks = new ArrayList<>();
    if (t.k.equals(a.downloading)) {
      labels.add("暂停归档");
      tasks.add(() -> a.pause.set(true));
    } else if (!t.imported() && a.online()) {
      if (t.live()) {
        labels.add("仅保存已加载页面");
        tasks.add(() -> save(t, false));
        labels.add(t.archived ? "增量更新与补齐缺页" : "整串归档");
        tasks.add(() -> save(t, true));
      } else {
        labels.add(t.archived ? "补齐最新楼层" : "整串归档");
        tasks.add(() -> save(t, true));
      }
    }
    if (t.imported()) {
      labels.add("接回 X 岛原串");
      tasks.add(() -> link(t.k));
    }
    if (t.archived) {
      labels.add("导出本机副本");
      tasks.add(() -> export(t, true));
      labels.add("移除本机副本");
      tasks.add(
          () ->
              confirm(
                  "从本机移除？",
                  "已导入的正文移除后无法恢复。在线串的订阅和阅读进度会保留。",
                  "移除",
                  () -> {
                    if (t.k.equals(a.downloading)) {
                      a.message("请先暂停归档");
                      return;
                    }
                    lib.save(t.k, false);
                    a.root(3);
                  }));
    }
    if (labels.isEmpty()) {
      a.message("联网后可保存归档");
      return;
    }
    if (labels.size() == 1 && !t.archived) {
      tasks.get(0).run();
      return;
    }
    choose(
        "本机归档 · 已存 " + lib.saved(t.k) + " 楼",
        labels.toArray(new String[0]),
        i -> tasks.get(i).run());
  }

  void save(Library.Topic t, boolean full) {
    if (!a.online()) {
      a.message("请先恢复联网");
      return;
    }
    if (!t.live()) {
      lib.save(t.k, true);
      a.changed("已在本机保存 " + lib.saved(t.k) + " 楼");
      return;
    }
    if (a.downloading != null) {
      a.message("已有归档任务，请先等待或暂停");
      return;
    }
    a.downloading = t.k;
    a.pause = new AtomicBoolean();
    AtomicBoolean stop = a.pause;
    a.message(full ? "正在按页归档，可在归档页暂停" : "正在保存已读页");
    a.redraw();
    a.background(
        () -> {
          String message;
          try {
            int last =
                (int)
                    lib.count(
                        "SELECT COALESCE(MAX(page),0) FROM cached WHERE k=? AND saved=1", t.k);
            int pages = t.pages;
            if (!lib.cached(t.k, 1, false) || full && last > 0) {
              int start = last > 0 && full ? last : 1;
              JSONObject data = a.api.thread((int) t.id, start);
              if (stop.get()) throw new InterruptedException();
              pages = lib.merge(data, t.board, true).pages;
            }
            lib.save(t.k, true);
            if (full)
              for (int i = 1; i <= pages; i++) {
                if (stop.get() || !a.online()) break;
                if (lib.cached(t.k, i, true)) continue;
                JSONObject part = a.api.thread((int) t.id, i);
                if (stop.get() || !a.online()) break;
                pages = lib.merge(part, t.board, true).pages;
              }
            message = (stop.get() || !a.online() ? "已暂停 · " : "") + "本机已存 " + lib.saved(t.k) + " 楼";
          } catch (Exception e) {
            message = "已暂停归档，完成的页面仍可阅读。";
          }
          String result = message;
          a.ui(
              () -> {
                a.downloading = null;
                a.changed(result);
              });
        });
  }

  void getById(int id, boolean watch) {
    if (id <= 0 || id == 9999999 || !a.online()) {
      a.message("需要联网和有效串号");
      return;
    }
    a.message("正在读取串首…");
    a.background(
        () -> {
          try {
            Library.Topic t = lib.merge(a.api.thread(id, 1), "X 岛", !watch);
            if (watch) lib.flag(t.k, "watch", true);
            a.ui(
                () -> {
                  a.configure();
                  a.redraw();
                  if (watch) a.message("已加入单独提醒名单");
                  else archive(t);
                });
          } catch (Exception e) {
            a.message("未能读取这一串，请检查串号和访问权限");
          }
        });
  }

  void importMenu() {
    choose(
        "添加归档",
        new String[] {"选择 JSON 归档", "从 X 岛串号或链接保存"},
        i -> {
          if (i == 0) a.pick(MainActivity.IMPORT);
          else
            ask(
                "输入 X 岛串号",
                "",
                "No. 串号或链接",
                false,
                s ->
                    getById(
                        number(s.replaceFirst("(?i)^(?:No\\.|.*/t/)", "").split("\\?")[0]), false));
        });
  }

  void importJson(Uri uri) {
    a.message("正在检查归档文件…");
    a.background(
        () -> {
          try (InputStream in = a.getContentResolver().openInputStream(uri)) {
            String raw =
                new String(
                    Island.read(in, 32 * 1024 * 1024), java.nio.charset.StandardCharsets.UTF_8);
            ArticleFile f = new ArticleFile(raw);
            Runnable commit =
                () ->
                    a.background(
                        () -> {
                          try {
                            f.save(lib);
                            a.ui(
                                () -> {
                                  a.root(3);
                                  a.message("已导入 " + lib.saved(f.key) + " 楼");
                                });
                          } catch (Exception e) {
                            a.message("导入未完成，原文件未改动");
                          }
                        });
            if (lib.topic(f.key) != null)
              a.ui(() -> confirm("更新已导入的串？", "同一串号已有本机导入副本。确认后用该文件替换正文。", "更新", commit));
            else commit.run();
          } catch (Exception e) {
            a.message("无法导入，请选择 32 MiB 以内的单串 JSON");
          }
        });
  }

  void export(Library.Topic t, boolean local) {
    choose(
        "导出文字",
        new String[] {"全部" + (local ? "已归档" : "已加载") + "楼层", "仅导出 PO"},
        filter ->
            choose(
                "文件格式",
                new String[] {"JSON · 可重新导入", "Markdown", "TXT 纯文本"},
                i -> {
                  String ext = new String[] {"json", "md", "txt"}[i];
                  a.background(
                      () -> {
                        try {
                          String text =
                              ArticleFile.export(lib, t, local || !a.online(), filter == 1, ext);
                          a.ui(() -> a.export("Bodao-" + t.id + "." + ext, text));
                        } catch (Exception e) {
                          a.message("尚无可导出的正文，请先加载或归档");
                        }
                      });
                }));
  }

  void link(String key) {
    Library.Topic original = lib.topic(key);
    if (original == null || original.id > Integer.MAX_VALUE || !a.online()) {
      a.message("请确认串号并恢复联网");
      return;
    }
    confirm(
        "接回 X 岛原串？",
        "将核对 No." + original.id + " 的串首并按原始楼号定位。保留导入副本，不上传本机文件。",
        "核对并续读",
        () -> {
          a.background(
              () -> {
                try {
                  Library.Floor head = lib.floor(key, original.id);
                  if (head == null) throw new IllegalArgumentException();
                  JSONObject remote = a.api.thread((int) original.id, 1);
                  JSONObject op = remote.getJSONObject("op");
                  if (!head.author.equals(op.optString("author"))
                      && !head.body
                          .replaceAll("\\s+", "")
                          .equals(op.optString("body").replaceAll("\\s+", "")))
                    throw new IllegalArgumentException();
                  Library.Topic next = lib.merge(remote, original.board, true);
                  int page = next.page(original.lastN);
                  if (page > 1 && page <= next.pages)
                    try {
                      lib.merge(a.api.thread((int) next.id, page), next.board, true);
                    } catch (Exception ignored) {
                    }
                  Library.Floor dest = lib.floor(next.k, original.lastNo);
                  lib.db.execSQL(
                      "INSERT OR IGNORE INTO marks SELECT ?,m.no,p.n,m.note,m.created FROM marks m"
                          + " JOIN posts p ON p.no=m.no AND p.k=? WHERE m.k=?",
                      new Object[] {next.k, next.k, key});
                  if (next.tags.isEmpty()) lib.tags(next.k, original.tags);
                  a.ui(
                      () -> {
                        a.read(next.k, dest == null ? 1 : dest.n, dest == null ? 0 : dest.no);
                        a.message(
                            dest == null && original.viewed > 0 ? "已打开原串，原楼层暂未匹配" : "已接回原串，原归档已保留");
                      });
                } catch (Exception e) {
                  a.message("未能核对串首，已保留本机副本");
                }
              });
        });
  }
}
