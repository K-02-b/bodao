package app.bodao.mobile;

import android.app.AlertDialog;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

final class BookView extends Kit implements Runnable {
  final String k;
  int target, offset;
  long pin, noticeVersion, firstUnread, inboxVersion;
  boolean local, poOnly, loading;
  int requested = -1;
  String failure = "";
  final ArrayList<View> blocks = new ArrayList<>();
  List<Library.Floor> floors = new ArrayList<>();
  ScrollView list;
  TextView indicator;
  boolean aligned;

  BookView(MainActivity a, String key, int n, long no) {
    super(a);
    k = key;
    Library.Topic t = lib.topic(k);
    pin = no > 0 ? no : n > 0 || t == null ? 0 : t.lastNo;
    target = n > 0 ? n : t == null ? 1 : t.lastN;
    if (pin > 0) {
      Library.Floor saved = lib.floor(k, pin);
      if (saved != null) target = saved.n;
    }
    offset = no == 0 && n == 0 && t != null ? t.offset : 0;
  }

  boolean net() {
    return a.online() && !local;
  }

  void networkChanged() {
    remember();
    requested = -1;
    failure = "";
    a.leaving = null;
    a.draw();
  }

  void go(int n, long no, boolean keepPo) {
    if (n < 1) return;
    if (!keepPo) poOnly = false;
    a.leaving = null;
    target = n;
    pin = no;
    noticeVersion = 0;
    offset = 0;
    failure = "";
    a.stack.peek().y = 0;
    a.draw();
  }

  void identify() {
    if (!aligned || blocks.isEmpty() || a.scroll != list) return;
    int y = list.getScrollY(), index = 0;
    for (int i = 0; i < blocks.size(); i++) {
      if (blocks.get(i).getTop() <= y + dp(7)) index = i;
      else break;
    }
    Library.Floor first = floors.get(index);
    target = first.n;
    pin = first.no;
    offset = Math.max(0, y - blocks.get(index).getTop());
    if (indicator != null) indicator.setText(String.valueOf(target));
    // Opening a stale or partial archive must not acknowledge unseen replies.
    if (firstUnread > 0 && list.getHeight() > 0) {
      int bottom = y + list.getHeight();
      for (int j = index; j < floors.size() && blocks.get(j).getTop() < bottom; j++) {
        if (floors.get(j).no >= firstUnread) {
          try {
            a.alerts.mark(k, inboxVersion);
            firstUnread = 0;
          } catch (Exception ignored) {
            a.message("已读状态暂未保存");
          }
          break;
        }
      }
    }
  }

  void remember() {
    if (!aligned || blocks.isEmpty() || list != a.scroll) return;
    identify();
    if (pin > 0) lib.position(k, pin, target, offset);
  }

  void request(int page, String board) {
    if (loading || requested == page) return;
    requested = page;
    loading = true;
    failure = "";
    a.background(
        () -> {
          try {
            JSONObject payload = a.api.thread(Integer.parseInt(k.substring(1)), page);
            lib.merge(payload, board, false);
            failure = "";
          } catch (Exception e) {
            failure = "原站未能返回这一页，已保留本机副本。";
          }
          a.ui(
              () -> {
                loading = false;
                if (a.current() == this && net()) a.redraw();
              });
        });
  }

  void source(Library.Topic t) {
    ArrayList<String> names = new ArrayList<>();
    ArrayList<Runnable> handlers = new ArrayList<>();
    if (t.imported()) {
      names.add("接回 X 岛原串");
      handlers.add(() -> a.catalog.link(k));
    } else {
      names.add("在线阅读");
      handlers.add(
          () -> {
            if (!a.connected) {
              a.message("请先连接网络");
              return;
            }
            local = false;
            a.offline(false);
          });
    }
    if (t.archived) {
      names.add("读取本机副本 · " + lib.saved(k) + " 楼");
      handlers.add(
          () -> {
            local = true;
            networkChanged();
          });
    }
    names.add(a.manualOffline ? "恢复联网" : "离线阅读");
    handlers.add(
        () -> {
          local = false;
          a.offline(!a.manualOffline);
        });
    names.add(t.archived ? "管理本机归档" : "保存到本机");
    handlers.add(() -> a.catalog.archive(t));
    choose("阅读来源", names.toArray(new String[0]), i -> handlers.get(i).run());
  }

  void jump(Library.Topic t) {
    choose(
        "读到 " + target + " / " + t.total + " 楼",
        new String[] {"跳到指定楼层", "跳到指定页", "回到首楼", "最新一楼", "本串书签"},
        i -> {
          if (i <= 1) {
            int max = i == 0 ? t.total : t.pages;
            ask(
                i == 0 ? "跳转楼层" : "跳转页码",
                "",
                "1 至 " + max,
                true,
                x -> {
                  int n = number(x);
                  if (n < 1 || n > max) {
                    a.message("超出范围");
                    return;
                  }
                  go(i == 0 ? n : t.first(n), 0, false);
                });
          } else if (i == 2) go(1, 0, false);
          else if (i == 3) go(t.total, 0, false);
          else marks();
        });
  }

  void marks() {
    List<Library.Floor> rows =
        lib.posts("k=? AND no IN(SELECT no FROM marks WHERE k=?) ORDER BY n", k, k);
    if (rows.isEmpty()) {
      a.message("点书签图标给喜欢的楼层命名");
      return;
    }
    String[] labels = new String[rows.size()];
    for (int i = 0; i < rows.size(); i++) {
      Library.Floor p = rows.get(i);
      labels[i] =
          p.n
              + " 楼 · "
              + lib.single("SELECT note FROM marks WHERE k=? AND no=?", k, String.valueOf(p.no));
    }
    choose(
        "本串书签",
        labels,
        i -> {
          Library.Floor p = rows.get(i);
          go(p.n, p.no, false);
        });
  }

  void addMark(Library.Floor p) {
    String before =
        lib.single("SELECT note FROM marks WHERE k=? AND no=?", k, String.valueOf(p.no));
    ask(
        before.isEmpty() ? "命名书签" : "编辑书签，留空移除",
        before.isEmpty() ? p.body.substring(0, Math.min(22, p.body.length())) : before,
        "给第 " + p.n + " 楼起个名字",
        false,
        n -> {
          lib.mark(p, n);
          a.changed(n.isEmpty() ? "已移除书签" : "已保存楼层书签");
        });
  }

  void quote(Library.Floor p) {
    Library.Floor prev = lib.floor(k, p.ref);
    if (prev == null
        || !net() && !prev.saved
        || lib.count("SELECT COUNT(*) FROM muted WHERE author=?", prev.author) > 0) {
      a.message("本机没有可显示的引用");
      return;
    }
    new AlertDialog.Builder(a)
        .setTitle(prev.author + " · " + prev.n + " 楼")
        .setMessage(prev.body)
        .setNegativeButton("关闭", null)
        .setPositiveButton("跳到该楼", (d, b) -> go(prev.n, prev.no, false))
        .show();
  }

  void postMenu(Library.Floor p) {
    choose(
        "第 " + p.n + " 楼",
        new String[] {"引用回复", "命名书签", "复制文字", "屏蔽发言 ID"},
        i -> {
          if (i == 0) a.compose(k, p.no, null);
          if (i == 1) addMark(p);
          if (i == 2) a.copy(p.body);
          if (i == 3) {
            lib.db.execSQL("INSERT OR IGNORE INTO muted VALUES(?)", new Object[] {p.author});
            a.changed("已屏蔽，可在阅读设置解除");
          }
        });
  }

  void renderPost(Library.Topic t, Library.Floor p) {
    LinearLayout article = col();
    pad(article, 17, 6);
    LinearLayout meta = row();
    add(meta, limit(text(p.author, 14, p.po ? blue : ink, true), 1), WRAP, 32);
    if (p.po) {
      gap(meta, 6);
      TextView tag = text("PO", 11, blue, true);
      pad(tag, 4, 1);
      surface(tag, soft, 4);
      add(meta, tag);
    }
    gap(meta, 7);
    grow(meta, limit(text(p.stamp, 11, muted, false), 1));
    TextView pos = text(p.n + " 楼", 12, muted, false);
    add(meta, pos);
    action(pos, () -> jump(t));
    boolean marked =
        lib.count("SELECT COUNT(*) FROM marks WHERE k=? AND no=?", k, String.valueOf(p.no)) > 0;
    tool(
        meta,
        marked ? R.drawable.ic_bookmarked : R.drawable.ic_bookmark,
        marked ? "编辑书签" : "添加书签",
        marked ? blue : muted,
        () -> addMark(p));
    add(article, meta);
    if (p.n == 1 && !p.body.startsWith(t.title)) {
      add(article, text(t.title, 18, ink, true));
      gap(article, 6);
    }
    if (p.ref > 0) {
      Library.Floor ref = lib.floor(k, p.ref);
      boolean known =
          ref != null
              && (net() || ref.saved)
              && lib.count("SELECT COUNT(*) FROM muted WHERE author=?", ref.author) == 0;
      TextView panel =
          limit(text("» No." + p.ref + (known ? "\n" + ref.body : ""), 13, blue, false), 3);
      pad(panel, 10, 9);
      surface(panel, soft, 9);
      action(panel, () -> quote(p));
      add(article, panel);
      gap(article, 8);
    }
    String body = p.ref > 0 ? p.body.replaceFirst(">>\\s*(?:No\\.)?" + p.ref, "").trim() : p.body;
    TextView content = text(body, a.pref.getInt("size", 16), ink, false);
    content.setLineSpacing(0, a.pref.getInt("spacing", 16) / 10f);
    content.setOnLongClickListener(
        v -> {
          postMenu(p);
          return true;
        });
    add(article, content);
    if (!a.pref.getBoolean("noPics", false) && !p.photo.isEmpty()) {
      gap(article, 12);
      ImageView image = image(p.photo);
      add(article, image, FULL, 173);
      action(
          image,
          () -> {
            ImageView full = image(p.photo);
            full.setAdjustViewBounds(true);
            full.setScaleType(ImageView.ScaleType.FIT_CENTER);
            new AlertDialog.Builder(a).setView(full).setNegativeButton("关闭", null).show();
          });
    }
    LinearLayout footer = row();
    TextView id = grow(footer, text("No." + p.no, 12, muted, false));
    action(id, () -> a.copy(">>No." + p.no));
    add(footer, button("引用", () -> a.compose(k, p.no, null))).setTextSize(13);
    tool(footer, R.drawable.ic_ellipsis, "楼层操作", muted, () -> postMenu(p));
    add(article, footer);
    blocks.add(article);
    article.setContentDescription("第 " + p.n + " 楼");
    add(a.body, article);
    divider(a.body);
  }

  @Override
  public void run() {
    theme();
    Library.Topic t = lib.topic(k);
    int page = t == null ? 1 : t.page(target);
    boolean live = k.startsWith("x");
    if (live && net() && requested != page && !loading) request(page, t == null ? "X 岛" : t.board);
    aligned = false;
    blocks.clear();
    list = a.scroll;
    if (t == null) {
      title("X 岛 · No." + k.substring(1), true);
      note(a.body, loading ? "正在读取串首…" : failure);
      if (!loading)
        primary(
            a.body,
            "重试",
            () -> {
              requested = -1;
              a.redraw();
            });
      return;
    }
    LinearLayout bar = row();
    pad(bar, 2, 4);
    tool(bar, R.drawable.ic_chevronleft, "返回", a::back);
    LinearLayout caption = grow(bar, col());
    add(caption, limit(text(t.title, 16, ink, true), 1));
    gap(caption, 4);
    add(caption, limit(text(t.board + " · No." + t.id, 11, muted, false), 1));
    action(caption, () -> jump(t));
    if (!t.imported())
      tool(
          bar,
          R.drawable.ic_star,
          t.follow ? "取消订阅" : "订阅追更",
          t.follow ? ORANGE : muted,
          () -> a.options.toggleKey(t, "follow"));
    tool(
        bar,
        t.archived ? R.drawable.ic_circlecheck : R.drawable.ic_clouddownload,
        t.archived ? "管理归档" : "保存归档",
        t.archived ? blue : ink,
        () -> a.catalog.archive(t));
    tool(bar, R.drawable.ic_ellipsis, "串菜单", () -> a.catalog.menu(t));
    add(a.head, bar, FULL, 59);
    LinearLayout filters = row();
    pad(filters, 8, 0);
    TextView source =
        button(
            !net() ? "本机副本 ▾" : t.live() ? "X 岛在线 ▾" : t.imported() ? "本机导入 ▾" : "体验区 ▾",
            () -> source(t));
    source.setTextColor(net() ? mint : ORANGE);
    source.setTextSize(12);
    add(filters, source);
    spacer(filters);
    Switch toggle = new Switch(a);
    toggle.setText("只看 PO  ");
    toggle.setTextColor(poOnly ? blue : muted);
    toggle.setTextSize(13);
    toggle.setChecked(poOnly);
    toggle.setOnCheckedChangeListener(
        (v, b) -> {
          remember();
          poOnly = b;
          offset = 0;
          a.leaving = null;
          a.draw();
        });
    add(filters, toggle, WRAP, 40);
    add(a.head, filters);
    divider(a.head);
    if (!failure.isEmpty() && net())
      add(
          a.head,
          button(
              "读取失败 · 点击重试",
              () -> {
                requested = -1;
                failure = "";
                a.redraw();
              }));
    floors =
        lib.posts(
            "k=? AND page=?"
                + (net() ? "" : " AND saved=1")
                + (poOnly ? " AND po=1" : "")
                + " AND author NOT IN(SELECT author FROM muted) ORDER BY n,no",
            k,
            String.valueOf(page));
    boolean awaiting = noticeVersion > 0;
    if (awaiting) {
      for (Library.Floor p : floors)
        if (pin > 0 ? p.no == pin : p.n == target) {
          awaiting = false;
          break;
        }
    }
    boolean missing =
        !net() && (!lib.cached(k, page, true) && t.live() || target > lib.saved(k) && !t.live());
    if (awaiting) {
      note(a.body, loading ? "正在定位首条未读回复…" : "未能定位新回复，已保留未读标记。楼层可能被删除或尚未保存。");
      if (!loading) primary(a.body, "查看这一页", () -> go(target, 0, false));
    } else if (missing) {
      note(a.body, "这一页还未保存到本机。已为你保留原位置，联网后可以继续阅读。");
      primary(
          a.body,
          "看已保存的楼层",
          () -> {
            int first =
                (int) lib.count("SELECT COALESCE(MIN(n),1) FROM posts WHERE k=? AND saved=1", k);
            go(first, 0, false);
          });
    } else if (floors.isEmpty()) {
      note(a.body, loading ? "正在读取…" : poOnly ? "本页没有 PO 发言" : "本页没有可读的楼层");
      if (poOnly)
        primary(
            a.body,
            "显示全部回复",
            () -> {
              poOnly = false;
              a.redraw();
            });
    } else {
      int where = 0;
      for (int i = 0; i < floors.size(); i++) {
        Library.Floor p = floors.get(i);
        renderPost(t, p);
        if (p.n <= target) where = i;
      }
      for (int i = 0; i < floors.size(); i++)
        if (floors.get(i).no == pin) {
          where = i;
          break;
        }
      final int anchor = where;
      if (page < t.pages) add(a.body, button("下一页 ↓", () -> go(t.first(page + 1), 0, true)));
      else note(a.body, "已读到最后一楼");
      View room = new View(a);
      add(
          a.body,
          room,
          FULL,
          Math.max(
              130,
              (int)
                      (a.getResources().getDisplayMetrics().heightPixels
                          / a.getResources().getDisplayMetrics().density)
                  - 245));
      ScrollView bound = list;
      bound.post(
          () -> {
            if (bound != a.scroll || blocks.size() <= anchor) return;
            bound.scrollTo(0, blocks.get(anchor).getTop() + offset);
            aligned = true;
            identify();
            remember();
            if (noticeVersion > 0) {
              try {
                a.alerts.mark(k, noticeVersion);
                noticeVersion = 0;
              } catch (Exception ignored) {
                a.message("已读状态暂未保存");
              }
            }
          });
      bound.setOnScrollChangeListener((v, x, y, oldX, oldY) -> identify());
      a.leaving = this::remember;
    }
    divider(a.foot);
    LinearLayout foot = row();
    pad(foot, 7, 5);
    TextView reply =
        grow(
            foot,
            button(t.imported() ? "接回原串" : net() ? "写回复…" : "写草稿…", () -> a.compose(k, 0, null)));
    reply.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    reply.setTextColor(muted);
    surface(reply, panel, 21);
    tool(foot, R.drawable.ic_search, "串内搜索", () -> a.openPage(() -> a.catalog.search(k, !net())));
    indicator = text(String.valueOf(target), 13, blue, true);
    pad(indicator, 3, 6);
    action(indicator, () -> jump(t));
    add(foot, indicator);
    int displayTotal = !net() && !live ? lib.saved(k) : t.total;
    TextView all = text("/" + displayTotal, 12, muted, false);
    action(all, () -> jump(t));
    add(foot, all);
    tool(
        foot,
        R.drawable.ic_chevronleft,
        "上一页",
        page <= 1 ? muted : ink,
        () -> {
          if (page > 1) go(t.first(page - 1), 0, true);
        });
    tool(
        foot,
        R.drawable.ic_chevronright,
        "下一页",
        page >= t.pages ? muted : ink,
        () -> {
          if (page < t.pages) go(t.first(page + 1), 0, true);
        });
    add(a.foot, foot, FULL, 58);
  }
}
