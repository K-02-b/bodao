package app.bodao.mobile;

import android.app.AlertDialog;
import android.database.Cursor;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

final class Options extends Kit {
  boolean needsRefresh;

  Options(MainActivity a) {
    super(a);
  }

  JSONObject status() {
    try {
      return a.alerts.status();
    } catch (Exception e) {
      a.message("无法读取密钥库，请检查系统锁屏或存储设置");
      return Library.obj("names", new JSONArray(), "selected", -1);
    }
  }

  String alias() {
    JSONObject d = status();
    int i = d.optInt("selected", -1);
    return i < 0 ? "匿名岛民" : d.optJSONArray("names").optString(i, "匿名岛民");
  }

  void profile() {
    LinearLayout top = title("我的", false);
    tool(
        top,
        a.pref.getBoolean("dark", false) ? R.drawable.ic_sun : R.drawable.ic_moon,
        "切换主题",
        () -> change("dark", !a.pref.getBoolean("dark", false)));
    a.body.setBackgroundColor(panel);
    LinearLayout person = row();
    person.setBackgroundColor(bg);
    pad(person, 16, 18);
    ImageBadge badge = new ImageBadge(a);
    add(person, badge, 50, 50);
    gap(person, 14);
    LinearLayout names = grow(person, col());
    add(names, text(alias(), 21, ink, true));
    gap(names, 4);
    add(names, text(status().optJSONArray("names").length() + " 枚本机饼干 · 可匿名浏览", 12, muted, false));
    add(person, icon(R.drawable.ic_chevronright, null, 18, muted, null), 38, 40);
    action(person, () -> a.openPage(this::cookies));
    add(a.body, person);
    LinearLayout counts = row();
    counts.setBackgroundColor(bg);
    pad(counts, 9, 8);
    String[] cond = {"follow=1", "archived>0", "k IN (SELECT k FROM marks)", "viewed>0"};
    String[] names2 = {"订阅", "归档", "书签", "历史"};
    for (int i = 0; i < 4; i++) {
      int j = i;
      LinearLayout c = col();
      c.setGravity(Gravity.CENTER);
      long n = lib.count("SELECT COUNT(*) FROM topics WHERE " + cond[i] + scope());
      if (i == 2) n = lib.count("SELECT COUNT(*) FROM marks WHERE 1=1" + scope());
      add(c, text(String.valueOf(n), 20, ink, true), WRAP, WRAP);
      add(c, text(names2[i], 12, muted, false), WRAP, 28);
      grow(counts, c);
      action(
          c,
          () -> {
            if (j < 2) a.root(j == 0 ? 1 : 3);
            else a.openPage(() -> a.catalog.history(j == 2));
          });
    }
    add(a.body, counts);
    gap(a.body, 14);
    cell(a.body, R.drawable.ic_cookie, "饼干管理", "手动导入、二维码、登录获取", () -> a.openPage(this::cookies));
    cell(
        a.body,
        R.drawable.ic_bellring,
        "消息提醒",
        a.pref.getBoolean("notify", false)
            ? (all() ? "全部订阅" : "单独名单") + " · " + minutes() + " 分钟"
            : "检查间隔、范围和系统通知",
        () -> a.openPage(this::reminders));
    cell(a.body, R.drawable.ic_mail, "消息中心", unread() + " 串未读", () -> a.openPage(this::inbox));
    cell(
        a.body,
        R.drawable.ic_pencil,
        "草稿箱",
        lib.count("SELECT COUNT(*) FROM drafts") + " 条",
        () -> a.openPage(this::drafts));
    gap(a.body, 14);
    cell(a.body, R.drawable.ic_globe, "浏览来源", a.isLive() ? "X 岛" : "体验区", a.catalog::sources);
    toggle(a.body, "离线阅读", "只使用已保存的内容，暂停自动检查", a.manualOffline, a::offline);
    cell(a.body, R.drawable.ic_folderinput, "导入归档", "单串 JSON 或 X 岛串号", a.catalog::importMenu);
    cell(
        a.body,
        R.drawable.ic_settings,
        "阅读与屏蔽设置",
        "字号、行距、深色模式和屏蔽",
        () -> a.openPage(this::preferences));
    note(a.body, "泊岛 0.1.0 · K-02-b\n本机记录独立保存，卸载前请先导出归档。");
  }

  static final class ImageBadge extends android.widget.ImageView {
    ImageBadge(MainActivity a) {
      super(a);
      setImageResource(R.drawable.launcher);
      setScaleType(ScaleType.FIT_CENTER);
    }
  }

  void cookies() {
    title("饼干管理", true);
    a.body.setBackgroundColor(panel);
    note(a.body, "仅在本机处理。饼干由 Android 密钥库加密保护，密码只用于本次登录。一次启用一枚。");
    JSONObject d = status();
    int selected = d.optInt("selected", -1);
    JSONArray names = d.optJSONArray("names");
    heading(a.body, "我的饼干 · " + names.length());
    cell(a.body, R.drawable.ic_globe, "匿名浏览", selected < 0 ? "当前使用" : "不附加发言饼干", () -> select(-1));
    for (int i = 0; i < names.length(); i++) {
      final int n = i;
      LinearLayout line =
          cell(
              a.body,
              R.drawable.ic_cookie,
              names.optString(i),
              selected == i ? "正在使用" : "点按启用",
              null);
      action(line, () -> select(n));
      tool(
          line,
          R.drawable.ic_trash2,
          "移除饼干",
          RED,
          () -> {
            try {
              a.accounts.remove(n);
            } catch (Exception error) {
              a.message("未能读取该饼干");
            }
          });
    }
    heading(a.body, "添加饼干");
    cell(
        a.body,
        R.drawable.ic_keyround,
        "登录获取饼干",
        "登录 X 岛账号，从已有饼干中选择",
        () -> {
          if (a.online()) a.accounts.login();
          else a.message("请先恢复联网");
        });
    cell(
        a.body,
        R.drawable.ic_clipboard,
        "手动导入",
        "粘贴 Cookie、userhash 或 JSON",
        () -> a.accounts.manual(null, ""));
    cell(a.body, R.drawable.ic_qrcode, "从二维码图片导入", "从相册选择图片，本机识别", () -> a.pick(MainActivity.QR));
    note(a.body, "请只导入自己的饼干。公开发言 ID 和登录所用的 userhash 不是同一项。");
  }

  void select(int n) {
    a.background(
        () -> {
          try {
            Vault.get(a).select(n);
            a.boards.evictAll();
            a.changed(n < 0 ? "已切回匿名" : "已切换饼干");
          } catch (Exception e) {
            a.message("未能切换饼干");
          }
        });
  }

  void change(String key, boolean enabled) {
    a.pref.edit().putBoolean(key, enabled).apply();
    a.redraw();
  }

  void preferences() {
    title("阅读与屏蔽设置", true);
    toggle(a.body, "深色模式", "", a.pref.getBoolean("dark", false), b -> change("dark", b));
    toggle(a.body, "降低画面亮度", "", a.pref.getBoolean("dim", false), b -> change("dim", b));
    toggle(a.body, "隐藏配图", "", a.pref.getBoolean("noPics", false), b -> change("noPics", b));
    int size = a.pref.getInt("size", 16), spacing = a.pref.getInt("spacing", 16);
    cell(
        a.body,
        R.drawable.ic_bookopen,
        "正文字号",
        size + " sp",
        () ->
            ask(
                "正文字号",
                String.valueOf(size),
                "14 到 26",
                true,
                s -> {
                  int v = number(s);
                  if (v < 14 || v > 26) {
                    a.message("请输入 14 到 26");
                    return;
                  }
                  a.pref.edit().putInt("size", v).apply();
                  a.redraw();
                }));
    cell(
        a.body,
        R.drawable.ic_slidershorizontal,
        "正文行距",
        spacing / 10f + " 倍",
        () ->
            choose(
                "选择行距",
                new String[] {"1.4 倍", "1.6 倍", "1.8 倍", "2.0 倍"},
                i -> {
                  a.pref.edit().putInt("spacing", 14 + 2 * i).apply();
                  a.redraw();
                }));
    TextView sample = text("风把书页吹得哗啦响，抬头的时候，海面已经变成了金色。", size, ink, false);
    sample.setLineSpacing(0, spacing / 10f);
    pad(sample, 18, 15);
    add(a.body, sample);
    heading(a.body, "点按解除屏蔽");
    for (Library.Topic t : lib.topics("hidden=1"))
      cell(
          a.body,
          R.drawable.ic_x,
          t.title,
          "已屏蔽这条串",
          () -> {
            lib.flag(t.k, "hidden", false);
            a.redraw();
          });
    try (Cursor c = lib.db.rawQuery("SELECT author FROM muted", null)) {
      while (c.moveToNext()) {
        String who = c.getString(0);
        cell(
            a.body,
            R.drawable.ic_userround,
            who,
            "已屏蔽发言 ID",
            () -> {
              lib.db.delete("muted", "author=?", new String[] {who});
              a.redraw();
            });
      }
    }
    if (lib.count("SELECT COUNT(*) FROM muted")
            + lib.count("SELECT COUNT(*) FROM topics WHERE hidden=1")
        == 0) note(a.body, "暂无屏蔽记录");
  }

  void drafts() {
    title("草稿箱", true);
    try (Cursor c = lib.db.rawQuery("SELECT * FROM drafts ORDER BY changed DESC", null)) {
      if (c.getCount() == 0) note(a.body, "暂无草稿。发串或回复时，正文会自动保存在本机。");
      while (c.moveToNext()) {
        String target = Library.str(c, "target"), id = Library.str(c, "k");
        long ref = Library.lng(c, "quote");
        boolean newPost = target.startsWith("new-");
        Library.Topic t = newPost ? null : lib.topic(target);
        String label =
            newPost
                ? (target.endsWith("live") ? "X 岛" : "体验区") + " · " + Library.str(c, "board")
                : t != null ? t.title : "本机草稿";
        LinearLayout item = cell(a.body, R.drawable.ic_pencil, label, Library.str(c, "body"), null);
        action(item, () -> a.compose(newPost ? null : target, ref, target));
        tool(
            item,
            R.drawable.ic_trash2,
            "删除草稿",
            RED,
            () ->
                confirm(
                    "删除这份草稿？",
                    "删除后无法找回。",
                    "删除",
                    () -> {
                      lib.db.delete("drafts", "k=?", new String[] {id});
                      a.redraw();
                    }));
      }
    }
  }

  boolean all() {
    return a.pref.getBoolean("all", true);
  }

  int minutes() {
    return a.pref.getInt("minutes", 30);
  }

  int countIds(String name) {
    return (int)
        lib.count(
            "SELECT COUNT(*) FROM topics WHERE "
                + ("follow".equals(name) ? "follow" : "watch")
                + "=1 AND k LIKE 'x%'");
  }

  void toggleKey(Library.Topic t, String key) {
    boolean on = "follow".equals(key) ? !t.follow : !t.watch;
    lib.flag(t.k, key, on);
    a.configure();
    a.redraw();
    a.message(("follow".equals(key) ? on ? "已订阅" : "已取消订阅" : on ? "已加入提醒名单" : "已移出提醒名单"));
  }

  private int followLimit = 35;

  void follow() {
    LinearLayout top = title("追更", false);
    tool(
        top,
        R.drawable.ic_folderinput,
        "导入 X 岛订阅",
        () -> {
          if (a.online()) a.accounts.importFeed(MainActivity.FEED);
          else a.message("请先连接网络");
        });
    tool(top, R.drawable.ic_refreshcw, "立即检查", () -> a.check(true));
    tool(top, R.drawable.ic_slidershorizontal, "提醒设置", () -> a.openPage(this::reminders));
    tool(top, R.drawable.ic_bell, "消息中心", () -> a.openPage(this::inbox));
    cell(a.body, R.drawable.ic_bellring, "消息中心", unread() + " 串未读", () -> a.openPage(this::inbox));
    cell(
        a.body,
        R.drawable.ic_settings,
        "提醒范围",
        (all() ? "全部订阅" : "单独名单")
            + " · "
            + (a.pref.getBoolean("notify", false) ? minutes() + " 分钟" : "自动检查已关"),
        () -> a.openPage(this::reminders));
    String tab = a.pref.getString("followTab", "全部");
    tabs(
        a.head,
        new String[] {"全部", "未读", "已归档"},
        tab,
        v -> {
          followLimit = 35;
          a.pref.edit().putString("followTab", v).apply();
          a.stack.peek().y = 0;
          a.draw();
        });
    // Paging affects rendering only. The scheduler always receives every subscribed thread.
    java.util.Map<String, JSONObject> pending = new java.util.HashMap<>();
    JSONArray inbox = messages();
    for (int i = 0; i < inbox.length(); i++) {
      JSONObject m = inbox.optJSONObject(i);
      if (m != null && !m.optBoolean("read")) pending.put(m.optString("key"), m);
    }
    String where = "follow=1 AND hidden=0" + scope();
    String[] args = new String[0];
    if ("已归档".equals(tab)) where += " AND archived>0";
    if ("未读".equals(tab)) {
      args = pending.keySet().toArray(new String[0]);
      where +=
          args.length == 0
              ? " AND 0"
              : " AND k IN ("
                  + android.text.TextUtils.join(
                      ",", java.util.Collections.nCopies(args.length, "?"))
                  + ")";
    }
    int rows = 0;
    for (Library.Topic t :
        lib.topics(where + " ORDER BY viewed DESC,id DESC LIMIT " + (followLimit + 1), args)) {
      if (rows == followLimit) {
        add(
            a.body,
            button(
                "加载更多",
                () -> {
                  followLimit += 35;
                  a.redraw();
                }));
        break;
      }
      a.catalog.entry(a.body, t, pending.get(t.k));
      rows++;
    }
    if (rows == 0) note(a.body, "没有符合条件的串。在逛岛时点星标订阅，或从右上角导入已有订阅。");
    note(a.body, "订阅保存在本机。右上角可合并自己的 X 岛订阅。");
  }

  void applyFeed(JSONArray rows) {
    if (rows.length() == 0) {
      a.message("没有读到订阅");
      return;
    }
    a.background(
        () -> {
          int fresh = 0;
          lib.db.beginTransaction();
          try {
            for (int i = 0; i < rows.length(); i++) {
              JSONObject item = rows.getJSONObject(i);
              String k = "x" + item.getInt("no");
              Library.Topic old = lib.topic(k);
              if (old == null || !old.follow) fresh++;
              lib.listing(item, item.optString("board", "X 岛"));
              lib.flag(k, "follow", true);
            }
            lib.db.setTransactionSuccessful();
          } catch (Exception e) {
            a.message("合并未完成，原列表已保留");
            return;
          } finally {
            lib.db.endTransaction();
          }
          int delta = fresh;
          a.ui(
              () -> {
                a.configure();
                a.changed("读到 " + rows.length() + " 串，新增 " + delta + " 串");
              });
        });
  }

  JSONArray messages() {
    JSONArray result = new JSONArray();
    try {
      JSONArray updates = a.alerts.notices();
      ArrayList<JSONObject> sorted = new ArrayList<>();
      for (int i = 0; i < updates.length(); i++) sorted.add(updates.getJSONObject(i));
      if (!a.isLive())
        try (Cursor c = lib.db.rawQuery("SELECT * FROM inbox", null)) {
          while (c.moveToNext())
            sorted.add(
                Library.obj(
                    "key",
                    Library.str(c, "k"),
                    "at",
                    Library.lng(c, "atMs"),
                    "po",
                    Library.num(c, "po"),
                    "add",
                    Library.num(c, "amount"),
                    "words",
                    Library.num(c, "words"),
                    "read",
                    Library.num(c, "read") != 0));
        }
      sorted.sort((x, y) -> Long.compare(y.optLong("at"), x.optLong("at")));
      for (JSONObject m : sorted) result.put(m);
    } catch (Exception ignored) {
    }
    return result;
  }

  int unread() {
    JSONArray list = messages();
    int pending = 0;
    for (int i = 0; i < list.length(); i++)
      if (!list.optJSONObject(i).optBoolean("read")) pending++;
    return pending;
  }

  JSONObject notice(String k) {
    JSONArray list = messages();
    for (int i = 0; i < list.length(); i++) {
      JSONObject m = list.optJSONObject(i);
      if (k.equals(m.optString("key")) && !m.optBoolean("read")) return m;
    }
    return null;
  }

  void markRead(String k) {
    try {
      if (k.isEmpty() || k.startsWith("x")) a.alerts.mark(k);
      if (!a.isLive() || k.startsWith("d")) {
        if (k.isEmpty()) lib.db.execSQL("UPDATE inbox SET read=1");
        else lib.db.execSQL("UPDATE inbox SET read=1 WHERE k=?", new Object[] {k});
      }
    } catch (Exception e) {
      a.message("已读状态暂未保存");
    }
  }

  void openNotice(String k) {
    JSONObject m = notice(k);
    Library.Topic t = lib.topic(k);
    if (m == null) {
      a.read(k, 0, 0);
      return;
    }
    int target = m.optInt("firstAt");
    if (target <= 0)
      target = Math.max(1, m.optInt("total", t == null ? 1 : t.total) - m.optInt("add") + 1);
    long no = m.optLong("first");
    if (!a.online() && k.startsWith("x")) {
      boolean available =
          t != null
              && lib.count(
                      "SELECT COUNT(*) FROM posts WHERE k=? AND saved=1 AND "
                          + (no > 0 ? "no=?" : "n=?"),
                      k,
                      String.valueOf(no > 0 ? no : target))
                  > 0;
      if (!available) {
        a.message("新回复尚未归档，联网后再查看");
        return;
      }
    }
    if (!k.startsWith("x")) {
      a.read(k, target, no);
      return;
    }
    BookView reader = new BookView(a, k, target, no);
    reader.noticeVersion = m.optLong("latest");
    a.openPage(reader);
  }

  void inbox() {
    LinearLayout bar = title("消息中心", true);
    add(
        bar,
        button(
            "全部已读",
            () -> {
              markRead("");
              a.redraw();
            }));
    tool(bar, R.drawable.ic_settings, "提醒设置", () -> a.openPage(this::reminders));
    JSONArray list = messages();
    for (int i = 0; i < list.length(); i++) {
      JSONObject m = list.optJSONObject(i);
      String key = m.optString("key");
      Library.Topic t = lib.topic(key);
      cell(
          a.body,
          m.optBoolean("read") ? R.drawable.ic_mail : R.drawable.ic_bellring,
          (m.optBoolean("read") ? "" : "● ") + (t == null ? "No." + key.substring(1) : t.title),
          m.optInt("add")
              + " 条新回复 · PO "
              + m.optInt("po")
              + " 楼 · "
              + m.optInt("words")
              + " 字\n"
              + Library.day(m.optLong("at"))
              + (key.startsWith("x") ? " · X 岛" : " · 体验区"),
          () -> openNotice(key));
    }
    if (list.length() == 0) note(a.body, "暂无更新");
    note(a.body, "同一串合并未读数。点开更新跳到第一条未读回复。");
  }

  void reminders() {
    LinearLayout bar = title("消息提醒", true);
    tool(bar, R.drawable.ic_mail, "消息中心", () -> a.openPage(this::inbox));
    a.body.setBackgroundColor(panel);
    gap(a.body, 12);
    JSONObject s = status();
    boolean on = a.pref.getBoolean("notify", false);
    toggle(
        a.body,
        "自动检查新消息",
        on ? (a.online() ? "已开启" : "离线时暂停") : "关闭后仍可手动检查",
        on,
        b -> {
          a.pref.edit().putBoolean("notify", b).apply();
          a.configure();
          a.redraw();
          if (b && !s.optBoolean("allowed")) a.permission();
        });
    cell(
        a.body,
        R.drawable.ic_alarmclock,
        "检查间隔",
        "前台 " + minutes() + " 分钟 · Android 后台至少 " + Math.max(15, minutes()) + " 分钟",
        this::interval);
    heading(a.body, "检查范围");
    toggle(
        a.body,
        "检查全部订阅",
        all() ? "已开启 · 使用完整订阅列表" : "已关闭 · 仅检查单独的提醒名单",
        all(),
        b -> {
          a.pref.edit().putBoolean("all", b).apply();
          a.configure();
          a.redraw();
        });
    cell(
        a.body,
        R.drawable.ic_bellplus,
        "单独提醒名单",
        countIds("watch") + " 条 X 岛串 · " + (all() ? "切换范围后使用" : "可添加未订阅的串"),
        () -> a.openPage(() -> waitList("")));
    note(
        a.body,
        "当前检查"
            + (all() ? "全部订阅" : "独立名单")
            + "中的 "
            + countIds(all() ? "follow" : "watch")
            + " 条真实 X 岛串。示例串不会发起网络请求。");
    heading(a.body, "触发与通知");
    JSONObject rule = a.rules();
    ArrayList<String> triggers = new ArrayList<>();
    if (rule.optInt("replies") > 0) triggers.add("新回 " + rule.optInt("replies") + " 楼");
    if (rule.optInt("po") > 0) triggers.add("PO " + rule.optInt("po") + " 楼");
    if (rule.optInt("words") > 0) triggers.add("新增 " + rule.optInt("words") + " 字");
    cell(
        a.body,
        R.drawable.ic_slidershorizontal,
        "提醒条件",
        android.text.TextUtils.join(" 或 ", triggers),
        this::thresholds);
    cell(
        a.body,
        R.drawable.ic_smartphone,
        "Android 系统通知",
        s.optBoolean("allowed") ? "已允许 · 点此调整权限" : "未开启 · 点此授权",
        a::permission);
    for (String key : new String[] {Alerts.REPLIES, Alerts.AUTHOR}) {
      boolean po = Alerts.AUTHOR.equals(key);
      boolean allowed =
          s.optJSONObject("channels") != null && s.optJSONObject("channels").optBoolean(key);
      cell(
          a.body,
          po ? R.drawable.ic_userround : R.drawable.ic_bell,
          po ? "PO 更新渠道" : "订阅更新渠道",
          (allowed ? "已开启" : "系统未开启") + " · 设置声音和振动",
          () -> a.notificationSettings(key));
    }
    cell(
        a.body,
        R.drawable.ic_bellring,
        "发送本机测试通知",
        "不会请求原站",
        () -> a.message(a.alerts.show(-1, 0, false, true) ? "已发送本机测试通知" : "请先开启系统通知和订阅更新渠道"));
    note(
        a.body,
        "实际检查时间受系统休眠和网络条件影响。"
            + (on && countIds(all() ? "follow" : "watch") > 0 && !a.manualOffline
                ? "已请求系统后台检查。"
                : ""));
    primary(a.body, "立即检查", () -> a.check(true));
    note(
        a.body,
        (s.optLong("check") > 0 ? "上次检查 " + Library.day(s.optLong("check")) : "尚未检查")
            + (s.optInt("failures") > 0 ? " · 失败 " + s.optInt("failures") + " 串" : "")
            + (s.optInt("remaining") > 0 ? " · 余 " + s.optInt("remaining") + " 串下次继续" : ""));
  }

  void interval() {
    LinearLayout parent = col();
    parent.setBackgroundColor(bg);
    TextView help = note(parent, "填写 1 至 1440 之间的整数。");
    EditText input = field(parent, "自定义间隔（分钟）", String.valueOf(minutes()), 5, true);
    Runnable update =
        () -> {
          int m = number(input.getText().toString());
          help.setText(
              m >= 1 && m <= 1440
                  ? "前台每 " + m + " 分钟检查，后台至少 " + Math.max(15, m) + " 分钟。省电模式可能推迟执行。"
                  : "请输入 1 到 1440 之间的整数。");
        };
    changed(input, update);
    update.run();
    LinearLayout row = row();
    for (int m : new int[] {5, 15, 30, 60})
      grow(row, button(m + " 分", () -> input.setText(String.valueOf(m))));
    add(parent, row);
    AlertDialog dlg =
        new AlertDialog.Builder(a)
            .setTitle("检查间隔（分钟）")
            .setView(parent)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存间隔", null)
            .create();
    dlg.show();
    dlg.getButton(AlertDialog.BUTTON_POSITIVE)
        .setOnClickListener(
            v -> {
              int m = number(input.getText().toString());
              if (m < 1 || m > 1440) {
                input.setError("请输入 1 至 1440");
                return;
              }
              a.pref.edit().putInt("minutes", m).apply();
              dlg.dismiss();
              a.configure();
              a.redraw();
            });
  }

  void thresholds() {
    LinearLayout box = col();
    box.setBackgroundColor(bg);
    note(box, "满足任一启用条件时提醒。填 0 禁用该项。");
    JSONObject c = a.rules();
    String[] fields = {"replies", "po", "words"}, labels = {"新增回复数", "PO 新增回复数", "新增正文字数"};
    EditText[] inputs = new EditText[3];
    for (int i = 0; i < 3; i++) {
      heading(box, labels[i]);
      inputs[i] = field(box, labels[i], String.valueOf(c.optInt(fields[i])), 6, true);
    }
    android.widget.ScrollView sc = new android.widget.ScrollView(a);
    sc.addView(box);
    AlertDialog d =
        new AlertDialog.Builder(a)
            .setTitle("提醒条件")
            .setView(sc)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存", null)
            .create();
    d.show();
    d.getButton(AlertDialog.BUTTON_POSITIVE)
        .setOnClickListener(
            v -> {
              android.content.SharedPreferences.Editor pref = a.pref.edit();
              int sum = 0;
              for (int i = 0; i < 3; i++) {
                int n = Math.max(0, number(inputs[i].getText().toString()));
                sum += n;
                pref.putInt(fields[i], n);
              }
              if (sum == 0) {
                inputs[0].setError("至少启用一个条件");
                return;
              }
              pref.apply();
              d.dismiss();
              a.configure();
              a.redraw();
            });
  }

  void waitList(String query) {
    if (!query.isEmpty()) a.stack.peek().render = () -> waitList(query);
    LinearLayout bar = title("单独提醒名单", true);
    add(bar, button("完成", a::back));
    note(a.body, all() ? "正在检查全部订阅。关闭范围开关后使用这份名单。" : "只检查此处勾选的串，增删名单不影响订阅。");
    EditText search = field(a.body, "筛选，或输入 X 岛串号", query, 64, false);
    LinearLayout rows = add(a.body, col());
    Runnable refresh =
        () -> {
          rows.removeAllViews();
          String term = search.getText().toString().trim();
          int id = number(term);
          if (id > 0 && id != 9999999 && lib.topic("x" + id) == null)
            primary(rows, "添加 X 岛 No." + id, () -> a.catalog.getById(id, true));
          List<Library.Topic> choices =
              lib.topics(
                  "hidden=0 AND (k LIKE 'x%'"
                      + (a.isLive() ? "" : " OR k LIKE 'd%'")
                      + ") AND (instr(title,?)>0 OR instr(CAST(id AS TEXT),?)>0) ORDER BY watch"
                      + " DESC,follow DESC,viewed DESC LIMIT 200",
                  term,
                  term);
          for (Library.Topic t : choices) {
            LinearLayout line =
                cell(
                    rows,
                    0,
                    t.title,
                    (t.live() ? "X 岛" : "体验区") + " · No." + t.id + (t.follow ? " · 已订阅" : ""),
                    null);
            android.widget.CheckBox b = new android.widget.CheckBox(a);
            b.setChecked(t.watch);
            b.setContentDescription(t.title);
            b.setOnCheckedChangeListener(
                (v, on) -> {
                  lib.flag(t.k, "watch", on);
                  a.configure();
                });
            add(line, b, 42, 42);
            action(line, b::toggle);
          }
          if (choices.size() >= 200) note(rows, "显示前 200 条，请输入串号或标题筛选。");
        };
    changed(search, refresh);
    refresh.run();
  }
}
