package app.bodao.mobile;

import android.app.AlertDialog;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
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
  final ReadingTrail trail = new ReadingTrail();

  ReadingTrail.Spot spot() {
    identify();
    return new ReadingTrail.Spot(target, pin, offset, poOnly);
  }

  void restore(ReadingTrail.Spot spot) {
    poOnly = spot.po;
    navigate(spot.floor, spot.no, spot.offset);
  }

  boolean returnFromQuote() {
    if (trail.quotes.isEmpty()) return false;
    restore(trail.quotes.pop());
    return true;
  }

  void turn(Library.Topic t, int page, int next) {
    if (next < 1 || next > t.pages) return;
    if (aligned) trail.savePage(page, spot());
    ReadingTrail.Spot prior = trail.page(next, poOnly);
    if (prior != null) restore(prior);
    else go(t.first(next), 0, true);
  }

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
    navigate(n, no, 0);
  }

  void navigate(int n, long no, int dy) {
    a.leaving = null;
    target = n;
    pin = no;
    noticeVersion = 0;
    offset = dy;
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
    if (indicator != null) indicator.setText(target + " 楼 ▾");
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

  void jump(Library.Topic t, boolean pages) {
    LinearLayout box = col();
    AlertDialog dialog = sheet(target + "/" + t.total + " 楼 · " + t.page(target) + "/" + t.pages + " 页", box);
    LinearLayout units = add(box, row());
    pad(units, 16, 6);
    EditText input = field(box, "", "", 9, true);
    TextView floor = grow(units, button("楼层", null));
    TextView page = grow(units, button("页码", null));
    java.util.function.Consumer<Boolean> select = byPage -> {
      page.setSelected(byPage);
      surface(page, byPage ? soft : bg, 12);
      surface(floor, byPage ? bg : soft, 12);
      input.setText("");
      input.setError(null);
      input.setHint(byPage ? "输入页码，1 至 " + t.pages : "输入楼层，1 至 " + t.total);
      input.setContentDescription(input.getHint());
    };
    action(page, () -> select.accept(true));
    action(floor, () -> select.accept(false));
    select.accept(pages);
    Runnable submit = () -> {
      int n = number(input.getText().toString());
      int max = page.isSelected() ? t.pages : t.total;
      if (n < 1 || n > max) { input.setError("请输入 1 至 " + max + " 的整数"); return; }
      dialog.dismiss();
      go(page.isSelected() ? t.first(n) : n, 0, false);
    };
    input.setOnEditorActionListener((v, code, event) -> { submit.run(); return true; });
    primary(box, "跳转", submit);
    LinearLayout shortcuts = add(box, row());
    pad(shortcuts, 8, 0);
    grow(shortcuts, button("首楼", () -> { dialog.dismiss(); go(1, 0, false); }));
    grow(shortcuts, button("本串书签", () -> { dialog.dismiss(); marks(); }));
    grow(shortcuts, button("最新一楼", () -> { dialog.dismiss(); go(t.total, 0, false); }));
    dialog.show();
    input.requestFocus();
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
      if (prev == null && net() && k.startsWith("x"))
        confirm("本机还没有这一楼", "No." + p.ref + " 的引用未缓存。", "在原站查看", () -> a.external("/Home/Forum/ref?id=" + p.ref));
      else a.message("本机没有可显示的引用");
      return;
    }
    LinearLayout box = col();
    AlertDialog dialog = sheet(prev.author + " · " + prev.n + " 楼", box);
    note(box, "No." + prev.no + " · " + prev.stamp);
    TextView content = add(box, text(prev.body, 16, ink, false));
    pad(content, 17, 6);
    content.setTextIsSelectable(true);
    primary(box, "定位到这一楼", () -> {
      dialog.dismiss();
      trail.quote(spot());
      go(prev.n, prev.no, false);
    });
    add(box, button(k.startsWith("i") ? "接回原串" : "引用回复", () -> {
      dialog.dismiss();
      a.compose(k, prev.no, null);
    }));
    dialog.show();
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
    pos.setMinHeight(dp(44));
    action(pos, () -> jump(t, false));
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
          limit(text("» No." + p.ref + (known ? "   查看 " + ref.n + " 楼 ›\n" + ref.body : "   查看引用 ›"), 13, blue, false), 3);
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
    add(footer, button(t.imported() ? "接回原串" : "引用回复", () -> a.compose(k, p.no, null))).setTextSize(13);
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
    action(caption, () -> jump(t, false));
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
    if (!trail.quotes.isEmpty()) {
      TextView undo = button("↩ 回到 " + trail.quotes.peek().floor + " 楼", this::returnFromQuote);
      undo.setTextSize(12);
      pad(undo, 4, 2);
      surface(undo, soft, 10);
      add(filters, undo);
      spacer(filters);
    }
    Switch toggle = new Switch(a);
    toggle.setText("只看 PO  ");
    toggle.setTextColor(poOnly ? blue : muted);
    toggle.setTextSize(13);
    toggle.setChecked(poOnly);
    toggle.setOnCheckedChangeListener(
        (v, b) -> {
          if (aligned) trail.savePage(page, spot());
          ReadingTrail.Spot prior = trail.page(page, b);
          if (prior != null && !b) { restore(prior); return; }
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
      if (page < t.pages) add(a.body, button("下一页 ↓", () -> turn(t, page, page + 1)));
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
    pad(foot, 6, 4);
    TextView reply =
        grow(
            foot,
            button(t.imported() ? "接回原串" : live && !net() ? "写草稿" : "写回复", () -> a.compose(k, 0, null)));
    reply.setTextColor(WHITE);
    surface(reply, accent, 21);
    pad(reply, 3, 4);
    tool(foot, R.drawable.ic_search, "串内搜索", () -> a.openPage(() -> a.catalog.search(k, !net())));
    indicator = button(target + " 楼 ▾", () -> jump(t, false));
    indicator.setTextSize(13);
    pad(indicator, 3, 2);
    grow(foot, indicator);
    ImageView prev = tool(
        foot,
        R.drawable.ic_chevronleft,
        "上一页",
        page <= 1 ? muted : ink,
        () -> turn(t, page, page - 1));
    prev.setEnabled(page > 1);
    if (!prev.isEnabled()) prev.setAlpha(.35f);
    TextView number = button(page + "/" + t.pages + " 页", () -> jump(t, true));
    number.setTextSize(13);
    pad(number, 2, 2);
    number.setTextColor(ink);
    surface(number, panel, 10);
    grow(foot, number);
    ImageView next = tool(
        foot,
        R.drawable.ic_chevronright,
        "下一页",
        page >= t.pages ? muted : ink,
        () -> turn(t, page, page + 1));
    next.setEnabled(page < t.pages);
    if (!next.isEnabled()) next.setAlpha(.35f);
    add(a.foot, foot, FULL, 58);
  }
}
