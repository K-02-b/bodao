package app.bodao.mobile;

import android.database.Cursor;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Arrays;

final class Compose extends Kit implements Runnable {
  final String k, target;
  final long ref;
  final boolean live;
  String board;
  boolean pending;
  EditText title, body;

  Compose(MainActivity a, String key, long quote, String fixed) {
    super(a);
    k = key;
    ref = quote;
    live = k != null ? k.startsWith("x") : fixed != null ? fixed.equals("new-live") : a.isLive();
    target = k != null ? k : live ? "new-live" : "new-demo";
    board = a.board;
    if (board.equals("时间线") || board.equals("热榜")) board = "综合版1";
  }

  void save() {
    if (title == null || body == null) return;
    lib.draft(target, ref, board, title.getText().toString(), body.getText().toString());
  }

  void clear() {
    lib.draft(target, ref, board, "", "");
  }

  void publish() {
    if (pending) return;
    String plain = body.getText().toString().trim(), heading = title.getText().toString().trim();
    if (plain.isEmpty()) {
      a.message("请先填写正文");
      return;
    }
    if (!a.online() && live) {
      save();
      a.message("已暂存，联网后需要手动确认发布");
      return;
    }
    Library.Topic t = lib.topic(k);
    if (k != null && t == null) {
      a.message("请先重新打开原串");
      return;
    }
    if (!live) {
      if (t != null && t.imported()) return;
      String posted = lib.testPost(t, board, heading, plain, ref);
      clear();
      a.leaving = null;
      if (t == null) {
        a.switchBoard(false, "时间线");
      } else {
        a.stack.pop();
        if (a.current() instanceof BookView) {
          BookView reader = (BookView) a.current();
          Library.Topic next = lib.topic(posted);
          reader.go(next.lastN, next.lastNo, false);
        } else a.read(posted, 0, 0);
      }
      a.message("试发成功，仅本机可见");
      return;
    }
    if (a.options.status().optInt("selected", -1) < 0) {
      save();
      a.openPage(a.options::cookies);
      return;
    }
    save();
    pending = true;
    a.onPosted =
        ok -> {
          pending = false;
          if (!ok) return;
          clear();
          if (a.current() != this) return;
          a.leaving = null;
          if (t == null) a.switchBoard(true, board);
          else {
            a.stack.pop();
            if (a.current() instanceof BookView) ((BookView) a.current()).requested = -1;
            a.draw();
          }
          a.message("原站已确认发布");
        };
    String message = (ref > 0 ? ">>No." + ref + "\n" : "") + plain;
    try {
      a.accounts.post(
          MainActivity.POST,
          Library.obj(
              "thread", t == null ? 0 : t.id, "board", board, "title", heading, "body", message));
    } catch (Exception e) {
      pending = false;
      a.onPosted = null;
      a.message("无法确认发布，草稿已保留");
    }
  }

  @Override
  public void run() {
    theme();
    Library.Topic t = lib.topic(k);
    LinearLayout top = title((k == null ? "发新串" : "回复串") + " · " + (live ? "X 岛" : "体验区"), true);
    TextView publish =
        button(
            live ? (a.options.status().optInt("selected", -1) < 0 ? "选择饼干" : "发布") : "试发",
            this::publish);
    surface(publish, BLUE, 12);
    publish.setTextColor(WHITE);
    add(top, publish, WRAP, 40);
    gap(top, 7);
    String heading = "", value = "";
    try (Cursor c =
        lib.db.rawQuery(
            "SELECT board,title,body FROM drafts WHERE k=?",
            new String[] {lib.draftKey(target, ref)})) {
      if (c.moveToFirst()) {
        board = c.getString(0);
        heading = c.getString(1);
        value = c.getString(2);
      }
    }
    if (k == null) {
      cell(
          a.body,
          R.drawable.ic_layoutgrid,
          "版块",
          board,
          () -> {
            String[] choices =
                live
                    ? IslandData.BOARDS
                    : Arrays.copyOfRange(lib.demoBoards, 2, lib.demoBoards.length);
            choose(
                "选择版块",
                choices,
                i -> {
                  board = choices[i];
                  a.redraw();
                });
          });
    } else if (t != null) cell(a.body, R.drawable.ic_reply, t.title, "No." + t.id, null);
    if (ref > 0) {
      Library.Floor quoted = lib.floor(k, ref);
      note(
          a.body,
          "» No."
              + ref
              + (quoted == null
                  ? ""
                  : "   " + quoted.body.substring(0, Math.min(90, quoted.body.length()))));
    }
    title = field(a.body, "标题（可选）", heading, 60, false);
    if (k != null) title.setVisibility(android.view.View.GONE);
    body = field(a.body, k == null ? "和岛民们分享点什么…" : "想说点什么？", value, 3000, false);
    body.setSingleLine(false);
    body.setGravity(Gravity.TOP | Gravity.START);
    body.setInputType(
        InputType.TYPE_CLASS_TEXT
            | InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
    body.setMinLines(6);
    body.getLayoutParams().height = dp(197);
    body.requestLayout();
    body.setSelection(body.length());
    LinearLayout tools = row();
    pad(tools, 12, 0);
    add(
        tools,
        button(
            "颜文字",
            () -> {
              String[] faces = {"( ﾟ∀。)", "( ´∀｀)", "(σﾟ∀ﾟ)σ", "| ω・´)"};
              choose("颜文字", faces, i -> body.append(faces[i]));
            }));
    add(
        tools,
        button(
            "清空",
            () -> {
              title.setText("");
              body.setText("");
              clear();
            }));
    TextView count = grow(tools, text(body.length() + "/3000", 12, muted, false));
    count.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
    add(a.body, tools);
    changed(title, this::save);
    changed(
        body,
        () -> {
          save();
          count.setText(body.length() + "/3000");
        });
    if (live)
      cell(
          a.body,
          R.drawable.ic_cookie,
          a.options.alias(),
          "选择发言饼干",
          () -> a.openPage(a.options::cookies));
    note(a.body, live ? "正文会自动保存为本机草稿。发布需要再次确认，断网或失败不会自动重发。" : "体验区只在这台设备上试发，内容不会发给 X 岛。");
    a.leaving = this::save;
  }
}
