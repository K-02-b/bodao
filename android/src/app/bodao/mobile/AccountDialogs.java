package app.bodao.mobile;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.io.InputStream;
import java.util.Arrays;
import org.json.JSONObject;

/** All account prompts are local native views. Only a display label crosses to the reader. */
final class AccountDialogs {
  private final MainActivity app;
  private final Vault vault;
  private AlertDialog active;
  private Island.Session session;

  AccountDialogs(MainActivity activity) {
    app = activity;
    vault = Vault.get(app);
  }

  private int dp(int n) {
    return (int) (app.getResources().getDisplayMetrics().density * n);
  }

  private LinearLayout column() {
    LinearLayout l = new LinearLayout(app);
    l.setOrientation(LinearLayout.VERTICAL);
    l.setPadding(dp(22), dp(12), dp(22), dp(12));
    l.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
    l.setSaveEnabled(false);
    return l;
  }

  private TextView text(LinearLayout body, String value) {
    TextView t = new TextView(app);
    t.setText(value);
    t.setTextSize(14);
    t.setPadding(0, dp(6), 0, dp(8));
    body.addView(t);
    return t;
  }

  private EditText input(LinearLayout parent, String hint, int type, int max) {
    EditText e = new EditText(app);
    e.setHint(hint);
    e.setInputType(InputType.TYPE_CLASS_TEXT | type | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    e.setSaveEnabled(false);
    e.setMaxLines(1);
    e.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING | EditorInfo.IME_ACTION_NEXT);
    e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(max)});
    parent.addView(e);
    return e;
  }

  private AlertDialog form(String title, LinearLayout box, String submit) {
    ScrollView scroll = new ScrollView(app);
    scroll.addView(box);
    return new AlertDialog.Builder(app)
        .setTitle(title)
        .setView(scroll)
        .setNegativeButton("取消", null)
        .setPositiveButton(submit, null)
        .create();
  }

  private void present(AlertDialog dialog) {
    active = dialog;
    dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    dialog.setCanceledOnTouchOutside(false);
    dialog.show();
  }

  void close() {
    if (active != null) active.dismiss();
    if (session != null) session.clear();
  }

  void manual(String fromQr, String suggestion) {
    LinearLayout box = column();
    text(
        box,
        fromQr == null
            ? "请粘贴自己的 userhash、Cookie 或导出 JSON。只读取 userhash，其他字段会丢弃。"
            : "已在本机读取所选饼干。确认后加密保存并切换到这枚饼干。");
    EditText raw =
        fromQr == null ? input(box, "自己的饼干", InputType.TYPE_TEXT_VARIATION_PASSWORD, 16384) : null;
    EditText alias = input(box, "备注（可选）", InputType.TYPE_TEXT_VARIATION_NORMAL, 30);
    alias.setText(suggestion);
    TextView result = text(box, "仅用于直连 www.nmbxd1.com，随时可切回匿名。");
    AlertDialog d = form("导入饼干", box, "保存并使用");
    d.setOnDismissListener(
        dialog -> {
          if (raw != null) raw.setText("");
        });
    present(d);
    Button save = d.getButton(AlertDialog.BUTTON_POSITIVE);
    save.setOnClickListener(
        v -> {
          String label = alias.getText().toString();
          String value = raw == null ? fromQr : raw.getText().toString();
          save.setEnabled(false);
          app.background(
              () -> {
                try {
                  vault.add(IslandData.cookie(value, false), label);
                  app.boards.evictAll();
                  app.ui(
                      () -> {
                        d.dismiss();
                        app.changed("已保存并启用饼干");
                      });
                } catch (Exception error) {
                  app.ui(
                      () -> {
                        result.setText("无法保存，请检查饼干格式和本机密钥库。");
                        save.setEnabled(true);
                      });
                }
              });
        });
  }

  void remove(int index) throws Exception {
    String label = vault.label(index);
    present(
        new AlertDialog.Builder(app)
            .setTitle("从本机移除饼干？")
            .setMessage("将移除「" + label + "」。原站账号和饼干不受影响。")
            .setNegativeButton("取消", null)
            .setPositiveButton(
                "移除",
                (d, b) ->
                    app.background(
                        () -> {
                          try {
                            vault.delete(index);
                            app.boards.evictAll();
                            app.changed("已从本机移除");
                          } catch (Exception e) {
                            app.message("未能移除，请重试");
                          }
                        }))
            .create());
  }

  private static Bitmap scaled(byte[] bytes, int limit) {
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inJustDecodeBounds = true;
    BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
    if (o.outWidth < 1 || o.outHeight < 1 || o.outWidth > 50000 || o.outHeight > 50000)
      throw new IllegalArgumentException();
    o.inJustDecodeBounds = false;
    o.inSampleSize = 1;
    while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > limit) o.inSampleSize *= 2;
    Bitmap image = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
    if (image == null) throw new IllegalArgumentException();
    return image;
  }

  void qr(Uri uri) {
    app.background(
        () -> {
          try (InputStream stream = app.getContentResolver().openInputStream(uri)) {
            Bitmap image = scaled(Island.read(stream, 12 * 1024 * 1024), 1800);
            int w = image.getWidth(), h = image.getHeight();
            int[] pixels = new int[w * h];
            image.getPixels(pixels, 0, w, 0, 0, w, h);
            image.recycle();
            BinaryBitmap b =
                new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(w, h, pixels)));
            String value = IslandData.cookie(new QRCodeReader().decode(b).getText(), true);
            Arrays.fill(pixels, 0);
            app.ui(() -> manual(value, ""));
          } catch (Exception error) {
            app.message("未识别到饼干，请选择清晰完整的导出二维码（12 MiB 以内）");
          }
        });
  }

  void login() {
    if (session != null) session.clear();
    session = new Island.Session();
    Island.Session current = session;
    LinearLayout l = column();
    text(l, "手机将通过 HTTPS 直连 www.nmbxd1.com。密码只用于本次登录，选完即清除临时会话。");
    EditText email = input(l, "X 岛账号邮箱", InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, 254);
    EditText pass = input(l, "密码", InputType.TYPE_TEXT_VARIATION_PASSWORD, 256);
    ImageView image = new ImageView(app);
    image.setContentDescription("X 岛验证码，点按更换");
    image.setAdjustViewBounds(true);
    image.setScaleType(ImageView.ScaleType.FIT_START);
    l.addView(image, LinearLayout.LayoutParams.MATCH_PARENT, dp(64));
    EditText code = input(l, "图形验证码", InputType.TYPE_TEXT_VARIATION_NORMAL, 20);
    TextView result = text(l, "正在获取验证码…");
    AlertDialog d = form("登录获取饼干", l, "登录");
    d.setOnDismissListener(
        ignored -> {
          email.setText("");
          pass.setText("");
          code.setText("");
          image.setImageDrawable(null);
          if (active == d) current.clear();
        });
    present(d);
    Button login = d.getButton(AlertDialog.BUTTON_POSITIVE);
    Runnable captcha =
        () -> {
          login.setEnabled(false);
          image.setEnabled(false);
          image.setImageDrawable(null);
          code.setText("");
          result.setText("正在获取验证码…");
          app.background(
              () -> {
                try {
                  Bitmap bitmap = scaled(current.captcha(), 750);
                  app.ui(
                      () -> {
                        if (!d.isShowing()) return;
                        image.setImageBitmap(bitmap);
                        image.setEnabled(true);
                        result.setText("看不清时点图片更换验证码。");
                        login.setEnabled(true);
                      });
                } catch (Exception error) {
                  app.ui(
                      () -> {
                        result.setText("验证码获取失败，请点此重新获取。");
                        image.setEnabled(true);
                      });
                }
              });
        };
    image.setOnClickListener(v -> captcha.run());
    result.setOnClickListener(
        v -> {
          if (image.isEnabled()) captcha.run();
        });
    captcha.run();
    login.setOnClickListener(
        v -> {
          String account = email.getText().toString().trim(),
              secret = pass.getText().toString(),
              verify = code.getText().toString().trim();
          if (account.isEmpty() || secret.isEmpty() || verify.isEmpty()) {
            result.setText("请填写邮箱、密码和验证码。");
            return;
          }
          login.setEnabled(false);
          image.setEnabled(false);
          pass.setText("");
          result.setText("正在向 X 岛登录并读取饼干列表…");
          app.background(
              () -> {
                try {
                  int[] ids = current.login(account, secret, verify);
                  app.ui(
                      () -> {
                        if (!d.isShowing()) return;
                        if (ids.length == 0) {
                          d.dismiss();
                          app.message("未读到可导入的饼干，可以使用手动导入");
                          return;
                        }
                        choose(current, ids);
                        d.dismiss();
                      });
                } catch (Exception error) {
                  app.ui(
                      () -> {
                        if (!d.isShowing()) return;
                        result.setText("登录未完成，请检查账号和网络，点此换验证码后重试。");
                        image.setEnabled(true);
                        image.setImageDrawable(null);
                        code.setText("");
                      });
                }
              });
        });
  }

  private void choose(Island.Session current, int[] ids) {
    String[] names = new String[ids.length];
    for (int i = 0; i < ids.length; i++) names[i] = "饼干 #" + ids[i];
    AlertDialog list =
        new AlertDialog.Builder(app)
            .setTitle("选择要导入的一枚饼干")
            .setSingleChoiceItems(names, 0, null)
            .setNegativeButton("取消", null)
            .setPositiveButton("读取选中项", null)
            .create();
    list.setOnDismissListener(d -> current.clear());
    present(list);
    Button submit = list.getButton(AlertDialog.BUTTON_POSITIVE);
    submit.setOnClickListener(
        v -> {
          int n = list.getListView().getCheckedItemPosition();
          if (n < 0) return;
          submit.setEnabled(false);
          list.getListView().setEnabled(false);
          app.background(
              () -> {
                try {
                  String only = current.obtain(ids[n]);
                  app.ui(
                      () -> {
                        if (list.isShowing()) {
                          list.dismiss();
                          manual(only, names[n]);
                        }
                      });
                } catch (Exception error) {
                  app.ui(
                      () -> {
                        list.dismiss();
                        app.message("未能读取这枚饼干，可改用手动导入");
                      });
                } finally {
                  current.clear();
                }
              });
        });
  }

  void importFeed(int req) {
    LinearLayout box = column();
    text(box, "请输入你自己的 X 岛订阅 ID。手机将逐页读取并合并到本机订阅，不会修改原站或单独提醒名单。");
    EditText field = input(box, "自己的订阅 ID（UUID）", InputType.TYPE_TEXT_VARIATION_PASSWORD, 128);
    TextView hint = text(box, "订阅 ID 仅使用一次，不会保存。重复导入按串号去重。");
    AlertDialog d = form("导入 X 岛订阅", box, "读取并合并");
    java.util.concurrent.atomic.AtomicBoolean stop =
        new java.util.concurrent.atomic.AtomicBoolean(false);
    d.setOnCancelListener(
        ignored -> {
          stop.set(true);
          app.answer(req, new JSONObject());
        });
    d.setOnDismissListener(
        ignored -> {
          stop.set(true);
          field.setText("");
        });
    present(d);
    Button confirm = d.getButton(AlertDialog.BUTTON_POSITIVE);
    d.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> d.cancel());
    confirm.setOnClickListener(
        v -> {
          String own = field.getText().toString().trim();
          if (!own.matches("[0-9A-Za-z_-]{8,128}")) {
            hint.setText("请检查订阅 ID 格式。");
            return;
          }
          field.setText("");
          field.setEnabled(false);
          confirm.setEnabled(false);
          hint.setText("准备读取，请保持应用打开…");
          app.background(
              () -> {
                try {
                  org.json.JSONArray all = new org.json.JSONArray();
                  java.util.HashSet<Integer> seen = new java.util.HashSet<>();
                  Island island = new Island(app);
                  for (int page = 1; !stop.get(); page++) {
                    org.json.JSONArray part = island.subscriptions(own, page);
                    int old = seen.size();
                    for (int i = 0; i < part.length(); i++) {
                      JSONObject item = part.getJSONObject(i);
                      if (seen.add(item.getInt("no"))) all.put(item);
                    }
                    int count = seen.size();
                    app.ui(() -> hint.setText("已读取 " + count + " 串，正在继续…"));
                    if (part.length() < 10) break;
                    if (count == old) throw new IllegalStateException();
                  }
                  if (stop.get()) return;
                  JSONObject result = new JSONObject().put("items", all);
                  app.ui(
                      () -> {
                        if (!stop.get()) {
                          d.dismiss();
                          app.answer(req, result);
                        }
                      });
                } catch (Exception e) {
                  app.ui(
                      () -> {
                        if (!stop.get()) {
                          d.dismiss();
                          app.fail(req, "订阅读取未完成，原列表没有改变。请检查网络和订阅 ID。");
                        }
                      });
                }
              });
        });
  }

  void post(int req, JSONObject data) throws Exception {
    int id = data.getInt("thread");
    String board = data.getString("board"),
        title = data.optString("title"),
        body = data.getString("body");
    if (id == 0) IslandData.board(board);
    else IslandData.requireId(id);
    JSONObject state = new JSONObject();
    vault.status(state);
    int selected = state.getInt("selected");
    if (selected < 0) {
      app.fail(req, "请先选择自己的饼干");
      return;
    }
    String alias = vault.label(selected);
    String chosen = vault.active();
    LinearLayout box = column();
    text(
        box,
        "将用「" + alias + "」" + (id == 0 ? "发布到「" + board + "」" : "回复 No." + id) + "。发布后其他岛民可见。");
    if (id == 0 && !title.trim().isEmpty()) text(box, title);
    text(box, body);
    AlertDialog confirm = form("确认发布到 X 岛？", box, "确认发布");
    confirm.setOnCancelListener(d -> app.answer(req, new JSONObject()));
    present(confirm);
    confirm.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> confirm.cancel());
    confirm
        .getButton(AlertDialog.BUTTON_POSITIVE)
        .setOnClickListener(
            v -> {
              confirm.dismiss();
              app.background(
                  () -> {
                    try {
                      if (!chosen.equals(vault.active())) {
                        app.fail(req, "已切换饼干，请重新确认");
                        return;
                      }
                      if (Island.submit(id, board, title, body, chosen))
                        app.answer(req, new JSONObject().put("success", true));
                      else app.fail(req, "原站没有确认发布成功。请先到原串核对，草稿已保留。");
                    } catch (Exception error) {
                      app.fail(req, "发送结果未知，请在原站核对。已保留草稿，不会自动重发。");
                    }
                  });
            });
  }
}
