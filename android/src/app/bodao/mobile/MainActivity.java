package app.bodao.mobile;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import org.json.JSONObject;

public final class MainActivity extends Activity {
  static final int PERMISSION = 31, QR = 32, IMPORT = 33, EXPORT = 34, FEED = 35, POST = 36;
  final ExecutorService pool = Executors.newFixedThreadPool(3);
  final ExecutorService changes = Executors.newSingleThreadExecutor();
  final Handler handler = new Handler(Looper.getMainLooper());
  final LruCache<String, Bitmap> pics = new LruCache<>(5);
  final ArrayDeque<Page> stack = new ArrayDeque<>();
  // Store only page data and scroll offsets. Never retain the old view hierarchy.
  final LruCache<String, Page> boards = new LruCache<>(24);
  final AtomicBoolean applying = new AtomicBoolean();
  final AtomicBoolean testing = new AtomicBoolean();
  private ConnectivityManager network;
  private ConnectivityManager.NetworkCallback monitor;
  volatile boolean connected;
  boolean ready, resumed;
  volatile boolean manualOffline;
  int rootTab;
  String board = "时间线", origin = "demo";
  private int pendingThread;
  SharedPreferences pref;
  Library lib;
  Island api;
  Alerts alerts;
  AccountDialogs accounts;
  Options options;
  Catalog catalog;
  Kit kit;
  LinearLayout head, body, foot;
  ScrollView scroll;
  FrameLayout root;
  Runnable leaving;
  String downloading;
  AtomicBoolean pause;
  String exporting;
  Consumer<Boolean> onPosted;

  static final class Page {
    Runnable render;
    int y;

    Page(Runnable action) {
      render = action;
    }
  }

  @Override
  protected void onCreate(Bundle saved) {
    super.onCreate(saved);
    pref = getSharedPreferences("preferences", MODE_PRIVATE);
    origin = pref.getString("origin", "demo");
    board = pref.getString("board", isLive() ? "综合版1" : "时间线");
    manualOffline = pref.getBoolean("offline", false);
    lib = new Library(this);
    api = new Island(this);
    alerts = Alerts.get(this);
    accounts = new AccountDialogs(this);
    kit = new Kit(this);
    catalog = new Catalog(this);
    options = new Options(this);
    root = new FrameLayout(this);
    if (Build.VERSION.SDK_INT >= 30) {
      getWindow().setDecorFitsSystemWindows(false);
      root.setOnApplyWindowInsetsListener(
          (v, insets) -> {
            android.graphics.Insets p =
                insets.getInsets(
                    WindowInsets.Type.systemBars()
                        | WindowInsets.Type.ime()
                        | WindowInsets.Type.displayCutout());
            v.setPadding(p.left, p.top, p.right, p.bottom);
            return WindowInsets.CONSUMED;
          });
    }
    setContentView(root);
    appearance();
    if (Build.VERSION.SDK_INT >= 33) ModernBack.register(this);
    LinearLayout opening = kit.col();
    opening.setGravity(Gravity.CENTER);
    android.widget.ImageView icon = new android.widget.ImageView(this);
    icon.setImageResource(R.drawable.launcher);
    kit.add(opening, icon, 78, 78);
    kit.gap(opening, 14);
    kit.add(opening, kit.text("泊岛", 24, kit.ink, true), Kit.WRAP, Kit.WRAP);
    kit.gap(opening, 8);
    kit.add(opening, kit.text("正在打开本机归档…", 13, kit.muted, false), Kit.WRAP, Kit.WRAP);
    root.addView(opening, -1, -1);
    network = getSystemService(ConnectivityManager.class);
    connected = available();
    monitor =
        new ConnectivityManager.NetworkCallback() {
          @Override
          public void onAvailable(Network n) {
            connection();
          }

          @Override
          public void onLost(Network n) {
            connection();
          }

          @Override
          public void onCapabilitiesChanged(Network n, NetworkCapabilities c) {
            connection();
          }
        };
    network.registerDefaultNetworkCallback(monitor);
    receive(getIntent());
    background(
        () -> {
          try {
            lib.open();
            lib.clearTemp();
            ui(
                () -> {
                  ready = true;
                  root(0);
                  configure();
                  receive(null);
                  if (resumed) startClock();
                });
          } catch (Exception e) {
            ui(
                () -> {
                  opening.removeAllViews();
                  kit.note(opening, "无法打开本机归档。请检查设备剩余空间，已有数据不会被自动清空。");
                  kit.primary(opening, "重新打开", this::recreate);
                });
          }
        });
  }

  boolean isLive() {
    return origin.equals("live");
  }

  boolean online() {
    return connected && !manualOffline;
  }

  boolean available() {
    NetworkCapabilities c = network.getNetworkCapabilities(network.getActiveNetwork());
    return c != null && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
  }

  void ui(Runnable r) {
    runOnUiThread(
        () -> {
          if (!isDestroyed() && !isFinishing()) r.run();
        });
  }

  void background(Runnable r) {
    if (!pool.isShutdown()) pool.execute(r);
  }

  void message(String s) {
    ui(
        () -> {
          if (s != null && !s.isEmpty()) Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
        });
  }

  void changed(String s) {
    ui(
        () -> {
          if (ready) redraw();
          message(s);
        });
  }

  void connection() {
    ui(
        () -> {
          boolean now = available();
          if (connected == now) return;
          connected = now;
          if (ready) {
            Runnable view = current();
            if (view instanceof BookView) ((BookView) view).networkChanged();
            else if (view instanceof Catalog.Board) root(0);
            else redraw();
          }
        });
  }

  void offline(boolean off) {
    manualOffline = off;
    pref.edit().putBoolean("offline", off).apply();
    configure();
    Runnable view = current();
    if (view instanceof BookView) ((BookView) view).networkChanged();
    else if (view instanceof Catalog.Board) root(0);
    else redraw();
  }

  void appearance() {
    kit.theme();
    catalog.theme();
    options.theme();
    root.setBackgroundColor(kit.bg);
    boolean dark = pref.getBoolean("dark", false);
    if (Build.VERSION.SDK_INT >= 30) {
      android.view.WindowInsetsController controller = getWindow().getInsetsController();
      int mask =
          android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
              | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
      if (controller != null) controller.setSystemBarsAppearance(dark ? 0 : mask, mask);
    } else {
      getWindow()
          .getDecorView()
          .setSystemUiVisibility(
              dark
                  ? 0
                  : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                      | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }
    if (Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
    getWindow().setStatusBarColor(kit.bg);
    getWindow().setNavigationBarColor(kit.bg);
    android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
    lp.screenBrightness = pref.getBoolean("dim", false) ? .12f : -1f;
    getWindow().setAttributes(lp);
  }

  void remember() {
    if (scroll != null && !stack.isEmpty()) stack.peek().y = scroll.getScrollY();
    if (leaving != null) leaving.run();
  }

  Runnable current() {
    return stack.isEmpty() ? null : stack.peek().render;
  }

  void openPage(Runnable target) {
    remember();
    if (stack.size() > 30) stack.removeLast();
    stack.push(new Page(target));
    draw();
  }

  void root(int n) {
    remember();
    stack.clear();
    rootTab = n;
    switch (n) {
      case 0:
        String place = origin + ":" + (online() ? board : "offline");
        Page page = boards.get(place);
        if (page == null) {
          page = new Page(new Catalog.Board(this));
          boards.put(place, page);
        }
        stack.push(page);
        break;
      case 1:
        stack.push(new Page(options::follow));
        break;
      case 3:
        stack.push(new Page(new Catalog.Archive(this)));
        break;
      default:
        stack.push(new Page(options::profile));
        break;
    }
    draw();
  }

  void redraw() {
    if (ready && !stack.isEmpty()) {
      remember();
      draw();
    }
  }

  void draw() {
    if (stack.isEmpty()) return;
    leaving = null;
    if (getCurrentFocus() != null)
      getSystemService(InputMethodManager.class)
          .hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
    root.removeAllViews();
    appearance();
    LinearLayout frame = kit.col();
    head = kit.add(frame, kit.col());
    scroll = kit.grow(frame, new ScrollView(this));
    scroll.setFillViewport(true);
    scroll.setVerticalScrollBarEnabled(false);
    body = kit.col();
    scroll.addView(body, -1, -2);
    foot = kit.add(frame, kit.col());
    root.addView(frame, -1, -1);
    Page shown = stack.peek();
    if (!online() && !(shown.render instanceof BookView)) {
      TextView notice =
          kit.button(
              manualOffline ? "离线阅读 · 点此恢复联网" : "网络不可用 · 显示本机内容",
              () -> {
                if (connected) offline(false);
                else message("请先连接网络");
              });
      notice.setTextSize(12);
      notice.setTextColor(kit.blue);
      notice.setBackgroundColor(kit.soft);
      notice.setMinHeight(0);
      kit.add(head, notice, -1, 34);
    }
    shown.render.run();
    if (stack.size() == 1 && !(shown.render instanceof BookView)) kit.bar();
    if (!(shown.render instanceof BookView) && shown.y > 0) {
      ScrollView view = scroll;
      view.post(() -> view.scrollTo(0, shown.y));
    }
  }

  void back() {
    if (current() instanceof BookView && ((BookView) current()).returnFromQuote()) return;
    if (stack.size() > 1) {
      remember();
      stack.pop();
      draw();
    } else if (rootTab != 0) root(0);
    else moveTaskToBack(true);
  }

  // Android 16+ no longer delivers legacy onBackPressed events to apps targeting API 36+.
  @android.annotation.TargetApi(33)
  private static final class ModernBack {
    static void register(MainActivity a) {
      a.getOnBackInvokedDispatcher()
          .registerOnBackInvokedCallback(
              android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
              () -> {
                if (a.ready) a.back();
                else a.finish();
              });
    }
  }

  @Override
  public void onBackPressed() {
    if (ready) back();
    else super.onBackPressed();
  }

  void read(String k, int n, long no) {
    if (!online() && lib.saved(k) == 0) {
      message("本机还没有保存这条串");
      return;
    }
    BookView page = new BookView(this, k, n, no);
    if (k.startsWith("x")) {
      JSONObject incoming = options.notice(k);
      if (incoming != null) {
        page.firstUnread = incoming.optLong("first", incoming.optLong("latest"));
        page.inboxVersion = incoming.optLong("latest");
      }
    } else options.markRead(k);
    openPage(page);
  }

  void compose(String k, long ref, String fixed) {
    if (k != null && k.startsWith("i")) {
      catalog.link(k);
      return;
    }
    openPage(new Compose(this, k, ref, fixed));
  }

  void switchBoard(boolean real, String name) {
    board = name;
    origin = real ? "live" : "demo";
    pref.edit()
        .putString("board", name)
        .putString("origin", origin)
        .putBoolean("offline", manualOffline && !real)
        .apply();
    if (real) manualOffline = false;
    configure();
    root(0);
  }

  void copy(String text) {
    getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("泊岛", text));
    message("已复制");
  }

  void external(String path) {
    try {
      startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Island.BASE + path)));
    } catch (Exception e) {
      message("本机没有可用的浏览器");
    }
  }

  void receive(Intent intent) {
    if (intent != null && "app.bodao.mobile.OPEN".equals(intent.getAction())) {
      int id = intent.getIntExtra("thread", 0);
      if (id > 0 && id != 9999999) pendingThread = id;
      intent.removeExtra("thread");
    }
    if (ready && pendingThread != 0) {
      String key = "x" + pendingThread;
      pendingThread = 0;
      options.openNotice(key);
    }
  }

  @Override
  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    receive(i);
  }

  @Override
  protected void onResume() {
    super.onResume();
    resumed = true;
    if (ready) {
      connection();
      startClock();
      if (current() != null && options.needsRefresh) {
        options.needsRefresh = false;
        redraw();
      }
    }
  }

  @Override
  protected void onPause() {
    resumed = false;
    handler.removeCallbacks(tick);
    remember();
    super.onPause();
  }

  @Override
  protected void onDestroy() {
    if (monitor != null) network.unregisterNetworkCallback(monitor);
    if (pause != null) pause.set(true);
    handler.removeCallbacksAndMessages(null);
    accounts.close();
    pics.evictAll();
    changes.shutdown();
    pool.shutdown();
    new Thread(
            () -> {
              try {
                while (!changes.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS)) {}
                while (!pool.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS)) {}
                lib.close();
              } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
              }
            },
            "Bodao-close-library")
        .start();
    super.onDestroy();
  }

  JSONObject rules() {
    return Library.obj(
        "on",
        pref.getBoolean("notify", false) && !manualOffline,
        "minutes",
        pref.getInt("minutes", 30),
        "all",
        pref.getBoolean("all", true),
        "replies",
        pref.getInt("replies", 1),
        "po",
        pref.getInt("po", 0),
        "words",
        pref.getInt("words", 0));
  }

  void configure() {
    if (!ready || changes.isShutdown()) return;
    JSONObject config = rules();
    changes.execute(
        () -> {
          try {
            alerts.configure(lib.rules(config));
          } catch (Exception error) {
            message("后台任务未能保存，请检查系统权限和剩余空间");
          }
        });
  }

  long started = System.currentTimeMillis();
  final Runnable tick =
      new Runnable() {
        @Override
        public void run() {
          if (!resumed || !ready) return;
          JSONObject c = rules();
          long last =
              Math.max(started, getSharedPreferences("alerts", MODE_PRIVATE).getLong("checked", 0));
          if (online()
              && c.optBoolean("on")
              && System.currentTimeMillis() - last >= Watch.minutes(c) * 60000L) {
            started = System.currentTimeMillis();
            check(false);
          }
          handler.postDelayed(this, 15000);
        }
      };

  void startClock() {
    handler.removeCallbacks(tick);
    handler.postDelayed(tick, 15000);
  }

  void check(boolean manual) {
    if (!online()) {
      message("离线时暂停检查");
      return;
    }
    if (!testing.compareAndSet(false, true)) {
      if (manual) message("正在检查更新");
      return;
    }
    JSONObject c = rules();
    if (manual) message("正在检查更新…");
    changes.execute(
        () -> {
          try {
            JSONObject actual = lib.rules(c);
            alerts.configure(actual);
            if (Watch.scope(actual).isEmpty()) {
              testing.set(false);
              if (manual) message(c.optBoolean("all") ? "没有订阅的 X 岛串" : "单独名单里没有 X 岛串");
              return;
            }
            background(
                () -> {
                  try {
                    JSONObject answer = alerts.run(manual, new AtomicBoolean(false));
                    String result =
                        answer.optBoolean("busy")
                            ? "后台正在检查"
                            : "检查 "
                                + answer.optInt("checked")
                                + " 串，更新 "
                                + answer.optInt("changed")
                                + " 串"
                                + (answer.optInt("failures") > 0
                                    ? "，失败 " + answer.optInt("failures") + " 串"
                                    : "")
                                + (answer.optInt("remaining") > 0
                                    ? "，余 " + answer.optInt("remaining") + " 串下次继续"
                                    : "");
                    ui(
                        () -> {
                          if (manual) message(result);
                          if (rootTab == 1 || rootTab == 4) redraw();
                        });
                  } catch (Exception e) {
                    if (manual) message("检查中断，下次可继续");
                  } finally {
                    testing.set(false);
                  }
                });
          } catch (Exception error) {
            testing.set(false);
            if (manual) message("未能保存检查设置");
          }
        });
  }

  void permission() {
    if (Build.VERSION.SDK_INT >= 33
        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {
      if (pref.getBoolean("asked", false)
          && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
        notificationSettings(null);
      else {
        pref.edit().putBoolean("asked", true).apply();
        requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, PERMISSION);
      }
    } else notificationSettings(null);
  }

  void notificationSettings(String channel) {
    Intent i =
        new Intent(
            channel == null
                ? Settings.ACTION_APP_NOTIFICATION_SETTINGS
                : Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS);
    i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
    if (channel != null) i.putExtra(Settings.EXTRA_CHANNEL_ID, channel);
    try {
      options.needsRefresh = true;
      startActivity(i);
    } catch (Exception e) {
      message("请从系统设置中打开泊岛通知");
    }
  }

  @Override
  public void onRequestPermissionsResult(int req, String[] p, int[] r) {
    super.onRequestPermissionsResult(req, p, r);
    if (req == PERMISSION)
      changed(
          r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED
              ? "系统通知已开启"
              : "未授权系统通知，站内消息仍会保留");
  }

  void pick(int type) {
    Intent i =
        new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(type == QR ? "image/*" : "*/*");
    if (type == IMPORT)
      i.putExtra(
          Intent.EXTRA_MIME_TYPES,
          new String[] {"application/json", "text/plain", "application/octet-stream"});
    try {
      startActivityForResult(i, type);
    } catch (Exception e) {
      message("本机没有可用的文件选择器");
    }
  }

  void export(String name, String content) {
    exporting = content;
    Intent i =
        new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(name.endsWith(".json") ? "application/json" : "text/plain")
            .putExtra(Intent.EXTRA_TITLE, name);
    try {
      startActivityForResult(i, EXPORT);
    } catch (Exception e) {
      exporting = null;
      message("无法打开文件选择器");
    }
  }

  @Override
  protected void onActivityResult(int req, int code, Intent data) {
    super.onActivityResult(req, code, data);
    Uri uri = code == RESULT_OK && data != null ? data.getData() : null;
    if (uri == null || !"content".equals(uri.getScheme())) {
      if (req == EXPORT) exporting = null;
      return;
    }
    if (req == QR) accounts.qr(uri);
    if (req == IMPORT) catalog.importJson(uri);
    if (req == EXPORT && exporting != null) {
      String text = exporting;
      exporting = null;
      background(
          () -> {
            try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
              if (out == null) throw new java.io.IOException();
              out.write(text.getBytes(StandardCharsets.UTF_8));
            } catch (Exception e) {
              message("文件写入失败，归档仍在本机");
              return;
            }
            message("已保存到文件");
          });
    }
  }

  void fail(int request, String reason) {
    message(reason);
    if (request == POST) answer(request, new JSONObject());
  }

  void answer(int request, JSONObject value) {
    ui(
        () -> {
          if (request == FEED && value.optJSONArray("items") != null)
            options.applyFeed(value.optJSONArray("items"));
          if (request == POST && onPosted != null) {
            Consumer<Boolean> done = onPosted;
            onPosted = null;
            done.accept(value.optBoolean("success"));
          }
        });
  }
}
