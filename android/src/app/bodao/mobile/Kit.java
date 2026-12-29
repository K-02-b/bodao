package app.bodao.mobile;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.io.InputStream;
import java.util.function.Consumer;

class Kit {
  final MainActivity a;
  final Library lib;
  int bg, panel, ink, sub, muted, line, soft, blue, mint, accent;
  static final int WHITE = 0xffffffff, RED = 0xffd64b4b, ORANGE = 0xffeb9039, BLUE = 0xff316ef5;
  static final int FULL = -1, WRAP = -2;

  Kit(MainActivity main) {
    a = main;
    lib = a.lib;
    theme();
  }

  void theme() {
    boolean dark = a.pref.getBoolean("dark", false);
    bg = dark ? 0xff141b27 : WHITE;
    panel = dark ? 0xff0e1521 : 0xfff5f7fb;
    ink = dark ? 0xffeff4ff : 0xff172134;
    sub = dark ? 0xffc2cde1 : 0xff465976;
    muted = dark ? 0xffa9b8ce : 0xff687997;
    line = dark ? 0xff2a3546 : 0xffe7edf6;
    soft = dark ? 0xff223859 : 0xffedf4ff;
    blue = dark ? 0xff8bb6ff : 0xff2663e9;
    mint = dark ? 0xff68d9bf : 0xff158269;
    accent = dark ? 0xff3674ff : BLUE;
  }

  int dp(float n) {
    return Math.round(n * a.getResources().getDisplayMetrics().density);
  }

  void pad(View v, int x, int y) {
    v.setPadding(dp(x), dp(y), dp(x), dp(y));
  }

  LinearLayout col() {
    LinearLayout l = new LinearLayout(a);
    l.setOrientation(LinearLayout.VERTICAL);
    return l;
  }

  LinearLayout row() {
    LinearLayout l = new LinearLayout(a);
    l.setOrientation(LinearLayout.HORIZONTAL);
    l.setGravity(Gravity.CENTER_VERTICAL);
    return l;
  }

  LinearLayout.LayoutParams dim(int w, int h) {
    return new LinearLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h));
  }

  <T extends View> T add(LinearLayout parent, T child, int w, int h) {
    parent.addView(child, dim(w, h));
    return child;
  }

  <T extends View> T add(LinearLayout parent, T child) {
    return add(parent, child, parent.getOrientation() == LinearLayout.VERTICAL ? FULL : WRAP, WRAP);
  }

  <T extends View> T grow(LinearLayout parent, T child) {
    boolean v = parent.getOrientation() == LinearLayout.VERTICAL;
    parent.addView(child, new LinearLayout.LayoutParams(v ? FULL : 0, v ? 0 : WRAP, 1f));
    return child;
  }

  void spacer(LinearLayout bar) {
    // A plain View measured with WRAP_CONTENT can consume the whole available height.
    bar.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
  }

  void gap(LinearLayout l, int n) {
    boolean v = l.getOrientation() == LinearLayout.VERTICAL;
    add(l, new View(a), v ? FULL : n, v ? n : 1);
  }

  void divider(LinearLayout l) {
    View d = new View(a);
    d.setBackgroundColor(line);
    l.addView(d, FULL, Math.max(1, dp(.65f)));
  }

  void margin(View v, int h, int vert) {
    ViewGroup.MarginLayoutParams p = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
    p.setMargins(dp(h), dp(vert), dp(h), dp(vert));
    v.setLayoutParams(p);
  }

  GradientDrawable shape(int color, int radius) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(color);
    d.setCornerRadius(dp(radius));
    return d;
  }

  void surface(View v, int color, int radius) {
    v.setBackground(shape(color, radius));
  }

  void action(View v, Runnable r) {
    if (r == null) return;
    v.setClickable(true);
    v.setFocusable(true);
    v.setOnClickListener(x -> r.run());
    v.setForeground(new RippleDrawable(ColorStateList.valueOf(0x25316ef5), null, shape(WHITE, 10)));
  }

  TextView text(String value, float size, int color, boolean bold) {
    TextView t = new TextView(a);
    t.setText(value);
    t.setTextColor(color);
    t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
    t.setIncludeFontPadding(false);
    t.setLineSpacing(0, 1.18f);
    t.setGravity(Gravity.CENTER_VERTICAL);
    if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
    return t;
  }

  TextView limit(TextView t, int n) {
    t.setMaxLines(n);
    t.setEllipsize(TextUtils.TruncateAt.END);
    return t;
  }

  TextView note(LinearLayout parent, String content) {
    TextView t = text(content, 13, muted, false);
    t.setLineSpacing(0, 1.38f);
    pad(t, 17, 10);
    return add(parent, t);
  }

  void heading(LinearLayout parent, String title) {
    TextView t = text(title, 13, muted, true);
    t.setPadding(dp(19), dp(18), dp(18), dp(7));
    add(parent, t);
  }

  TextView button(String title, Runnable on) {
    TextView t = text(title, 14, blue, true);
    pad(t, 11, 7);
    t.setMinHeight(dp(42));
    t.setGravity(Gravity.CENTER);
    action(t, on);
    return t;
  }

  TextView primary(LinearLayout parent, String title, Runnable on) {
    TextView t = button(title, on);
    t.setTextColor(WHITE);
    t.setTextSize(16);
    surface(t, accent, 14);
    add(parent, t, FULL, 50);
    margin(t, 16, 10);
    return t;
  }

  ImageView icon(int id, String label, int size, int tint, Runnable click) {
    ImageView im = new ImageView(a);
    im.setImageResource(id);
    im.setColorFilter(tint);
    im.setScaleType(ImageView.ScaleType.FIT_CENTER);
    int p = Math.max(1, (42 - size) / 2);
    pad(im, p, p);
    if (label != null) im.setContentDescription(label);
    action(im, click);
    return im;
  }

  ImageView tool(LinearLayout bar, int id, String label, Runnable callback) {
    return tool(bar, id, label, ink, callback);
  }

  ImageView tool(LinearLayout bar, int id, String label, int color, Runnable callback) {
    return add(bar, icon(id, label, 21, color, callback), 42, 42);
  }

  ImageView image(String key) {
    ImageView v = new ImageView(a);
    v.setScaleType(ImageView.ScaleType.CENTER_CROP);
    surface(v, soft, 12);
    v.setClipToOutline(true);
    if (key == null
        || key.isEmpty()
        || !key.matches("[a-z]+")
        || a.pref.getBoolean("noPics", false)) return v;
    Bitmap b = a.pics.get(key);
    if (b == null) {
      try (InputStream in = a.getAssets().open("media/" + key + ".jpg")) {
        b = BitmapFactory.decodeStream(in);
        if (b != null) a.pics.put(key, b);
      } catch (Exception ignored) {
      }
    }
    if (b != null) v.setImageBitmap(b);
    return v;
  }

  LinearLayout cell(LinearLayout parent, int icon, String name, String hint, Runnable on) {
    LinearLayout bar = row();
    bar.setMinimumHeight(dp(hint.isEmpty() ? 52 : 68));
    pad(bar, 9, 7);
    bar.setBackgroundColor(bg);
    if (icon != 0) add(bar, icon(icon, null, 20, blue, null), 40, 42);
    else gap(bar, 8);
    LinearLayout main = grow(bar, col());
    pad(main, 3, 1);
    add(main, limit(text(name, 15, ink, false), 2));
    if (!hint.isEmpty()) {
      gap(main, 4);
      add(main, limit(text(hint, 12, muted, false), 3));
    }
    if (on != null) add(bar, icon(R.drawable.ic_chevronright, null, 17, muted, null), 36, 40);
    action(bar, on);
    bar.setContentDescription(name);
    add(parent, bar);
    divider(parent);
    return bar;
  }

  Switch toggle(
      LinearLayout parent, String title, String hint, boolean on, Consumer<Boolean> handler) {
    LinearLayout l = cell(parent, 0, title, hint, null);
    Switch w = new Switch(a);
    w.setChecked(on);
    w.setContentDescription(title);
    w.setTrackTintList(
        new ColorStateList(
            new int[][] {new int[] {android.R.attr.state_checked}, new int[0]},
            new int[] {blue, 0xffb9c7da}));
    w.setThumbTintList(
        new ColorStateList(
            new int[][] {new int[] {android.R.attr.state_checked}, new int[0]},
            new int[] {blue, WHITE}));
    w.setSwitchMinWidth(dp(44));
    w.setShowText(false);
    w.setOnCheckedChangeListener((v, b) -> handler.accept(b));
    add(l, w, WRAP, 44);
    l.setContentDescription(null);
    action(l, w::toggle);
    return w;
  }

  EditText field(LinearLayout parent, String hint, String value, int max, boolean number) {
    EditText e = new EditText(a);
    e.setInputType(
        number
            ? InputType.TYPE_CLASS_NUMBER
            : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
    e.setSingleLine(true);
    e.setHint(hint);
    e.setContentDescription(hint);
    e.setTextSize(16);
    e.setTextColor(ink);
    e.setHintTextColor(muted);
    e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(max)});
    surface(e, panel, 12);
    pad(e, 14, 12);
    e.setText(value);
    add(parent, e, FULL, 50);
    margin(e, 16, 7);
    return e;
  }

  void changed(EditText field, Runnable job) {
    field.addTextChangedListener(
        new TextWatcher() {
          public void beforeTextChanged(CharSequence s, int n, int c, int after) {}

          public void onTextChanged(CharSequence s, int n, int b, int count) {}

          public void afterTextChanged(Editable s) {
            job.run();
          }
        });
  }

  void ask(String title, String initial, String hint, boolean numeric, Consumer<String> submit) {
    LinearLayout box = col();
    box.setBackgroundColor(bg);
    gap(box, 12);
    EditText e = field(box, hint, initial, numeric ? 12 : 100, numeric);
    if (numeric) note(box, hint);
    AlertDialog d =
        new AlertDialog.Builder(a)
            .setTitle(title)
            .setView(box)
            .setNegativeButton("取消", null)
            .setPositiveButton("确定", null)
            .create();
    d.show();
    d.getButton(AlertDialog.BUTTON_POSITIVE)
        .setOnClickListener(
            v -> {
              String value = e.getText().toString().trim();
              if (numeric && value.isEmpty()) {
                e.setError("请输入数字");
                return;
              }
              d.dismiss();
              submit.accept(value);
            });
    e.requestFocus();
    e.setSelection(e.length());
  }

  static int number(String x) {
    try {
      return Integer.parseInt(x);
    } catch (Exception e) {
      return -1;
    }
  }

  void choose(String title, String[] values, Consumer<Integer> selected) {
    new AlertDialog.Builder(a)
        .setTitle(title)
        .setItems(values, (d, i) -> selected.accept(i))
        .setNegativeButton("取消", null)
        .show();
  }

  AlertDialog sheet(String title, LinearLayout content) {
    ScrollView scroll = new ScrollView(a);
    scroll.setBackgroundColor(bg);
    LinearLayout box = col();
    scroll.addView(box);
    AlertDialog dialog = new AlertDialog.Builder(a).setView(scroll).create();
    LinearLayout header = add(box, row());
    pad(header, 16, 6);
    grow(header, limit(text(title, 17, ink, true), 2));
    add(header, button("关闭", dialog::dismiss));
    divider(box);
    add(box, content);
    gap(box, 12);
    dialog.getWindow().setGravity(Gravity.BOTTOM);
    return dialog;
  }

  void confirm(String title, String message, String yes, Runnable callback) {
    new AlertDialog.Builder(a)
        .setTitle(title)
        .setMessage(message)
        .setNegativeButton("取消", null)
        .setPositiveButton(yes, (d, i) -> callback.run())
        .show();
  }

  void tabs(LinearLayout parent, String[] values, String current, Consumer<String> pick) {
    HorizontalScrollView scroll = new HorizontalScrollView(a);
    scroll.setHorizontalScrollBarEnabled(false);
    scroll.setBackgroundColor(bg);
    LinearLayout row = row();
    scroll.addView(row);
    gap(row, 6);
    for (String label : values) {
      boolean active = label.equals(current);
      TextView t = button(label, () -> pick.accept(label));
      t.setTextSize(active ? 16 : 15);
      t.setTextColor(active ? blue : muted);
      t.setTypeface(Typeface.DEFAULT, active ? Typeface.BOLD : Typeface.NORMAL);
      t.setSingleLine(true);
      add(row, t, WRAP, 44);
      if (active) scroll.post(() -> scroll.scrollTo(Math.max(0, t.getLeft() - dp(65)), 0));
    }
    add(parent, scroll, FULL, 46);
    divider(parent);
  }

  LinearLayout title(String name, boolean back) {
    LinearLayout h = row();
    h.setBackgroundColor(bg);
    pad(h, back ? 4 : 12, 3);
    if (back) tool(h, R.drawable.ic_chevronleft, "返回", a::back);
    TextView caption = limit(text(name, back ? 18 : 22, ink, true), 1);
    if (!back) pad(caption, 4, 0);
    grow(h, caption);
    add(a.head, h, FULL, 57);
    return h;
  }

  void bar() {
    LinearLayout nav = row();
    nav.setBackgroundColor(bg);
    pad(nav, 5, 4);
    int[] icons = {
      R.drawable.ic_compass,
      R.drawable.ic_radio,
      R.drawable.ic_plus,
      R.drawable.ic_archive,
      R.drawable.ic_userround
    };
    boolean home = a.rootTab == 0;
    String[] names = {home ? "选版 ▾" : "逛岛", "追更", "发串", "归档", "我的"};
    for (int i = 0; i < 5; i++) {
      final int n = i;
      int color = n == a.rootTab ? blue : muted;
      LinearLayout entry = col();
      entry.setGravity(Gravity.CENTER);
      entry.setMinimumHeight(dp(56));
      entry.setContentDescription(names[i]);
      if (i == 2) {
        ImageView plus = icon(icons[i], null, 25, WHITE, null);
        surface(plus, BLUE, 15);
        add(entry, plus, 47, 43);
      } else {
        ImageView image = icon(icons[i], null, 22, color, null);
        pad(image, 2, 2);
        add(entry, image, 27, 27);
        TextView label = text(names[i], 11, color, n == a.rootTab);
        label.setGravity(Gravity.CENTER);
        add(entry, label);
      }
      action(
          entry,
          () -> {
            if (n == 0 && home) a.catalog.boards();
            else if (n == 2) a.compose(null, 0, null);
            else if (n == a.rootTab) a.scroll.smoothScrollTo(0, 0);
            else a.root(n);
          });
      grow(nav, entry);
    }
    divider(a.foot);
    add(a.foot, nav, FULL, 65);
  }

  String scope() {
    return a.isLive() ? " AND (k LIKE 'x%' OR k LIKE 'i%')" : "";
  }
}
