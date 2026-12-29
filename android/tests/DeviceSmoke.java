package app.bodao.mobile;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.NotificationManager;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import org.json.JSONArray;
import org.json.JSONObject;

/** Isolated emulator only. The QA runner is never part of the application. */
public final class DeviceSmoke extends Instrumentation {
  private int n;
  private String stage;
  private Bundle options;
  private volatile MainActivity resumed;

  @Override
  public void callActivityOnResume(Activity activity) {
    super.callActivityOnResume(activity);
    if (activity instanceof MainActivity) resumed = (MainActivity) activity;
  }

  /** A recreated Activity owns a new Library. Never drive a detached View hierarchy. */
  private MainActivity launchForChecks(Intent intent) {
    MainActivity first = (MainActivity) startActivitySync(intent);
    if (!"yes".equals(options.getString("recreate"))) return first;
    if (!until(() -> first.ready && first.resumed && !first.isDestroyed()))
      throw new AssertionError("initial lifecycle");
    runOnMainSync(first::recreate);
    if (!until(
        () ->
            first.isDestroyed()
                && resumed != null
                && resumed != first
                && !resumed.isDestroyed()
                && resumed.ready
                && resumed.resumed
                && resumed.lib != first.lib
                && resumed.lib.db.isOpen()
                && find(resumed.root, "泊岛") != null))
      throw new AssertionError("activity recreation and new database handle");
    Bundle info = new Bundle();
    info.putString("lifecycle", "new activity and open database");
    sendStatus(0, info);
    return resumed;
  }

  private void ok(boolean truth, String description) {
    if (!truth) throw new AssertionError(description);
    Bundle b = new Bundle();
    b.putString("pass", description);
    sendStatus(++n, b);
  }

  @Override
  public void onCreate(Bundle args) {
    super.onCreate(args);
    options = args;
    start();
  }

  private View find(View v, String value) {
    return find(v, value, false);
  }

  private View find(View v, String value, boolean action) {
    if (!action || v.isClickable()) {
      if (value.contentEquals(v.getContentDescription() == null ? "" : v.getContentDescription()))
        return v;
      if (v instanceof TextView && value.contentEquals(((TextView) v).getText())) return v;
    }
    if (v instanceof ViewGroup) {
      ViewGroup g = (ViewGroup) v;
      for (int i = 0; i < g.getChildCount(); i++) {
        View found = find(g.getChildAt(i), value, action);
        if (found != null) return found;
      }
    }
    return null;
  }

  private boolean until(BooleanSupplier test) {
    long end = SystemClock.elapsedRealtime() + 120000;
    do {
      AtomicReference<Boolean> result = new AtomicReference<>(false);
      runOnMainSync(() -> result.set(test.getAsBoolean()));
      if (result.get()) return true;
      SystemClock.sleep(300);
    } while (SystemClock.elapsedRealtime() < end);
    return false;
  }

  private boolean click(MainActivity app, String value) {
    AtomicReference<Boolean> result = new AtomicReference<>(false);
    runOnMainSync(
        () -> {
          if (app.isDestroyed() || app.isFinishing()) return;
          View view = find(value.equals("归档") ? app.foot : app.root, value, true);
          if (view instanceof android.widget.CompoundButton) {
            android.widget.CompoundButton button = (android.widget.CompoundButton) view;
            boolean before = button.isChecked();
            button.performClick();
            result.set(button.isChecked() != before);
          } else if (view != null) result.set(view.performClick());
        });
    return result.get();
  }

  private void capture(String name) throws Exception {
    if (!"yes".equals(options.getString("gallery"))) return;
    waitForIdleSync();
    CountDownLatch frames = new CountDownLatch(3);
    runOnMainSync(
        () ->
            android.view.Choreographer.getInstance()
                .postFrameCallback(
                    new android.view.Choreographer.FrameCallback() {
                      @Override
                      public void doFrame(long time) {
                        frames.countDown();
                        if (frames.getCount() > 0)
                          android.view.Choreographer.getInstance().postFrameCallback(this);
                      }
                    }));
    if (!frames.await(12, TimeUnit.SECONDS)) throw new IllegalStateException("frame timeout");
    getUiAutomation().waitForIdle(850, 15000);
    android.graphics.Bitmap b = getUiAutomation().takeScreenshot();
    java.io.File dir = getTargetContext().getExternalFilesDir("screenshots");
    if (b == null || dir == null) throw new IllegalStateException();
    try (java.io.FileOutputStream file =
        new java.io.FileOutputStream(new java.io.File(dir, name + ".png"))) {
      if (!b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, file))
        throw new java.io.IOException();
    } finally {
      b.recycle();
    }
  }

  @Override
  public void onStart() {
    Bundle out = new Bundle();
    try {
      Context ctx = getTargetContext();
      if (!android.os.Build.HARDWARE.contains("ranchu")
          && !android.os.Build.HARDWARE.contains("goldfish"))
        throw new IllegalStateException("emulator only");
      ok(
          android.os.Build.VERSION.SDK_INT >= 29,
          "tested Android API " + android.os.Build.VERSION.SDK_INT);
      stage = "channels";
      NotificationManager manager = ctx.getSystemService(NotificationManager.class);
      Alerts alerts = Alerts.get(ctx);
      ok(manager.getNotificationChannel(Alerts.REPLIES) != null, "Android replies channel");
      ok(manager.getNotificationChannel(Alerts.AUTHOR) != null, "Android PO channel");
      stage = "vault";
      Vault vault = Vault.get(ctx);
      JSONObject original = alerts.status();
      if (original.getJSONArray("names").length() != 0)
        throw new IllegalStateException("Use a fresh AVD without user data");
      String sample = "synthetic_test_123456789";
      try {
        vault.add(sample, "演示账号");
        JSONObject status = alerts.status();
        ok(sample.equals(vault.active()), "Keystore decryption");
        ok(
            status.getJSONArray("names").getString(0).equals("演示账号")
                && !status.toString().contains(sample),
            "no secret in status");
        String saved = ctx.getSharedPreferences("vault", Context.MODE_PRIVATE).getString("box", "");
        ok(
            saved.length() > 0 && !saved.contains(sample) && !saved.contains("演示账号"),
            "ciphertext at rest");
        vault.add(sample, "更换备注");
        ok(alerts.status().getJSONArray("names").length() == 1, "duplicate import");
        vault.select(-1);
        ok(vault.active().isEmpty(), "anonymous mode");
      } finally {
        if (alerts.status().getJSONArray("names").length() == 1) vault.delete(0);
      }
      ok(alerts.status().getJSONArray("names").length() == 0, "remove cookie");
      stage = "on-device parser";
      ok(
          IslandData.plain("第一行<br>第二行 <script>none</script>", 32).equals("第一行\n第二行"),
          "native HTML parsing");
      String payload =
          java.util.Base64.getEncoder()
              .encodeToString(
                  new JSONObject()
                      .put("cookie", sample)
                      .toString()
                      .getBytes(java.nio.charset.StandardCharsets.UTF_8));
      ok(
          IslandData.cookie(payload, true).equals(sample)
              && IslandData.officialExport(
                      "<div class=tpl-form-maintext><img src='https://example.invalid/?text="
                          + payload
                          + "'></div>")
                  .equals(sample),
          "manual QR and account export parsing");
      stage = "jobs";
      SharedPreferences prefs = ctx.getSharedPreferences("alerts", Context.MODE_PRIVATE);
      JSONObject before = new JSONObject(prefs.getString("rules", "{}"));
      if (Watch.scope(before).size() > 0 || before.optBoolean("on")) {
        if (Watch.ids(before, "follow").toString().equals("[71231001]")) before = new JSONObject();
        else throw new IllegalStateException("clean AVD required");
      }
      JSONObject input =
          new JSONObject(
              "{\"on\":true,\"all\":true,\"follow\":[71231001],\"list\":[],\"minutes\":7,\"replies\":1}");
      try {
        alerts.configure(input);
        JobScheduler jobs = ctx.getSystemService(JobScheduler.class);
        JobInfo job = jobs.getPendingJob(Alerts.TASK);
        ok(
            job != null && job.isPersisted() && job.getIntervalMillis() == 900000L,
            "persisted 15 min Android minimum");
        alerts.configure(input.put("minutes", 47));
        ok(jobs.getPendingJob(Alerts.TASK).getIntervalMillis() == 47 * 60000L, "47 min reschedule");
        alerts.configure(input.put("all", false));
        ok(jobs.getPendingJob(Alerts.TASK) == null, "empty manual list cancels");
        alerts.configure(input.put("list", new JSONArray().put(71232001)));
        ok(jobs.getPendingJob(Alerts.TASK) != null, "dedicated list reschedules");
        alerts.configure(input.put("on", false));
        ok(jobs.getPendingJob(Alerts.TASK) == null, "master off");
      } finally {
        alerts.configure(before);
        prefs.edit().putBoolean("instrumented", true).commit();
      }
      stage = "notifications";
      if (manager.areNotificationsEnabled()) {
        ok(alerts.show(-1, 0, false, true), "system test notification sent");
        ok(alerts.show(71231001, 2, true, false), "PO notification sent");
        boolean hasPO = false, hasReply = false;
        long deadline = SystemClock.elapsedRealtime() + 30000;
        do {
          for (StatusBarNotification sbn : manager.getActiveNotifications()) {
            if (sbn.getId() == 71231001
                && sbn.getNotification().getChannelId().equals(Alerts.AUTHOR)) hasPO = true;
            if (sbn.getId() == -1 && sbn.getNotification().getChannelId().equals(Alerts.REPLIES))
              hasReply = true;
          }
          if (hasPO && hasReply) break;
          SystemClock.sleep(300);
        } while (SystemClock.elapsedRealtime() < deadline);
        ok(hasPO && hasReply, "both native notifications present");
        manager.cancel(-1);
        manager.cancel(71231001);
      } else ok(!alerts.show(-1, 0, false, true), "no notification before permission");
      if (!"skip".equals(options.getString("screens"))) {
        stage = "render";
        Intent launch = new Intent(ctx, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        MainActivity app = launchForChecks(launch);
        ok(until(() -> app.ready && find(app.root, "泊岛") != null), "native home and SQLite ready");
        Library lib = app.lib;
        ok(lib.saved("d0") == 206 && lib.topic("d0").total == 218, "partial local copy");
        // The AVD stays in airplane mode. These calls only use fiction from the APK.
        runOnMainSync(
            () -> {
              app.connected = true;
              app.manualOffline = false;
              app.pref.edit().putBoolean("all", true).apply();
              app.root(0);
            });
        ok(until(() -> find(app.root, "被楼下的橘猫碰瓷了") != null), "demo board");
        capture("home");
        runOnMainSync(() -> app.scroll.scrollTo(0, app.kit.dp(106)));
        int feedY = app.scroll.getScrollY();
        ok(feedY > 0 && click(app, "归档") && click(app, "逛岛")
            && until(() -> app.scroll.getScrollY() == feedY), "board position after tab switch");
        ok(click(app, "回复 被楼下的橘猫碰瓷了") && app.current() instanceof Compose
            && "d1".equals(((Compose)app.current()).k), "board direct reply");
        runOnMainSync(app::back);
        ok(until(() -> app.scroll.getScrollY() == feedY), "cancel reply preserves board");
        runOnMainSync(() -> app.scroll.scrollTo(0, 0));
        ok(click(app, "继续阅读 在海边开一家旧书店"), "continue reading button");
        ok(
            until(() -> app.current() instanceof BookView && ((BookView) app.current()).aligned),
            "reading page ready");
        BookView book = (BookView) app.current();
        ok(book.target == 186 && book.pin == 68612186L, "exact floor pin");
        runOnMainSync(() -> app.scroll.scrollBy(0, 34));
        ok(click(app, "下一页") && until(() -> book.aligned && book.target == 196), "turn to page 14");
        ok(click(app, "上一页") && until(() -> book.aligned && book.target == 186 && book.offset == 34),
            "page round trip restores exact floor and offset");
        runOnMainSync(() -> app.scroll.scrollBy(0, -34));
        ok(click(app, "引用回复") && app.current() instanceof Compose && ((Compose)app.current()).ref > 0,
            "floor reply includes reference");
        runOnMainSync(app::back);
        ok(until(() -> book.aligned && book.target == 186), "reader returns after reply");
        runOnMainSync(() -> app.offline(true));
        ok(until(() -> book.aligned && find(app.root, "本机副本 ▾") != null), "offline reading");
        ok(book.target == 186 && book.pin == 68612186L, "pin after disconnect");
        ok(
            until(
                () ->
                    app.scroll.getHeight() > app.root.getHeight() / 2
                        && app.foot.getHeight() > 0
                        && find(app.root, "第 186 楼") != null
                        && Math.abs(find(app.root, "第 186 楼").getTop() - app.scroll.getScrollY())
                            <= app.kit.dp(8)),
            "floor 186 visible at top of viewport");
        capture("reader");
        runOnMainSync(() -> app.offline(false));
        ok(until(() -> book.aligned && book.target == 186), "pin after reconnect");
        stage = "system back";
        sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
        ok(
            until(() -> app.current() instanceof Catalog.Board && find(app.root, "泊岛") != null),
            "system back returns to board");
        stage = "settings";
        ok(click(app, "我的") && click(app, "消息提醒"), "native profile to reminder settings");
        ok(until(() -> find(app.root, "检查全部订阅") != null), "scope switch");
        ok(click(app, "检查全部订阅") && !app.options.all(), "independent list mode");
        if (manager.areNotificationsEnabled()) {
          ok(click(app, "自动检查新消息") && app.rules().optBoolean("on"), "auto switch on");
          capture("reminders");
          ok(click(app, "自动检查新消息") && !app.rules().optBoolean("on"), "auto switch off");
        }
        ok(
            click(app, "单独提醒名单") && until(() -> find(app.root, "被楼下的橘猫碰瓷了") != null),
            "pick a separate thread");
        boolean following = lib.topic("d1").follow;
        boolean watching = lib.topic("d1").watch;
        ok(
            click(app, "被楼下的橘猫碰瓷了")
                && lib.topic("d1").watch != watching
                && lib.topic("d1").follow == following,
            "watch changes independently of starring");
        capture("list");
        ok(
            click(app, "被楼下的橘猫碰瓷了") && lib.topic("d1").watch == watching && click(app, "完成"),
            "restore demo list");
        ok(click(app, "检查全部订阅") && app.options.all(), "return to full subscription mode");
        runOnMainSync(() -> app.back());
        ok(
            click(app, "饼干管理")
                && until(
                    () ->
                        find(app.root, "登录获取饼干") != null
                            && find(app.root, "手动导入") != null
                            && find(app.root, "从二维码图片导入") != null),
            "three account entry points");
        capture("cookies");
        runOnMainSync(() -> app.root(1));
        ok(
            until(() -> find(app.root, "在海边开一家旧书店") != null && find(app.root, "未读") != null),
            "all subscriptions render");
        ok(
            click(app, "未读") && until(() -> find(app.root, "提醒范围") != null),
            "unread subscriptions filter");
        ok(click(app, "全部"), "restore subscription filter");
        runOnMainSync(() -> app.root(3));
        ok(until(() -> find(app.root, "本机归档") != null), "archive opens");
        ok(
            until(
                () -> {
                  TextView update = (TextView) find(app.root, "补 12 楼");
                  return update != null
                      && update.getLayout() != null
                      && update.getLineCount() == 1
                      && update.getLayout().getEllipsisCount(0) == 0;
                }),
            "archive action fits on one line");
        capture("archive");
        ok(
            click(app, "搜索本机")
                && until(
                    () ->
                        app.scroll.getHeight() > app.root.getHeight() / 2
                            && find(app.root, "关键词、串号或楼号") != null),
            "native search viewport");
        runOnMainSync(() -> ((android.widget.EditText) find(app.root, "关键词、串号或楼号")).setText("金色"));
        ok(until(() -> find(app.root, "在海边开一家旧书店 · 186 楼") != null), "search saved posts");
        runOnMainSync(() -> app.back());
        ok(click(app, "发串") && until(() -> app.current() instanceof Compose), "new native draft");
        runOnMainSync(
            () -> {
              Compose composer = (Compose) app.current();
              composer.body.setText("体验区草稿测试");
              app.back();
            });
        ok(
            lib.count("SELECT COUNT(*) FROM drafts WHERE body=?", "体验区草稿测试") == 1,
            "demo draft saved without publication");
        lib.db.delete("drafts", "body=?", new String[] {"体验区草稿测试"});
        stage = "portable JSON";
        String backup = ArticleFile.export(lib, lib.topic("d0"), true, false, "json");
        ok(
            new JSONObject(backup).getJSONArray("posts").length() == 206
                && !backup.contains("userhash="),
            "export cached posts");
        lib.db.beginTransaction();
        try {
          ArticleFile file = new ArticleFile(backup);
          file.save(lib);
          ok(
              lib.saved(file.key) == 206 && lib.floor(file.key, 68612186L).po,
              "import backup preserves PO and IDs");
          ArticleFile paged =
              new ArticleFile(
                  "{\"0\":[{\"id\":765431,\"content\":\"title\"}],\"1\":[{\"id\":765433,\"content\":\"next\",\"is_po\":false}]}");
          paged.save(lib);
          ok(
              lib.saved(paged.key) == 2 && !lib.floor(paged.key, 765433).po,
              "exporter page dictionary");
          ArticleFile flat = new ArticleFile("[{\"id\":765432,\"content\":\"demo\"}]");
          flat.save(lib);
          ok(lib.saved(flat.key) == 1, "flat JSON import");
        } finally {
          lib.db.endTransaction();
        }
        stage = "notification route";
        JSONObject op =
            Library.obj(
                "no", 71231001, "author", "sample", "body", "fixture", "title", "消息定位测试", "time",
                "sample");
        JSONArray replies =
            new JSONArray()
                .put(Library.obj("no", 71231004, "author", "sample", "body", "reply", "po", true));
        lib.merge(
            Library.obj("op", op, "page", 1, "pages", 1, "total", 2, "replies", replies),
            "测试",
            true);
        JSONObject notice =
            Library.obj(
                "key",
                "x71231001",
                "latest",
                71231004,
                "first",
                71231004,
                "firstAt",
                2,
                "add",
                1,
                "total",
                2,
                "words",
                5,
                "po",
                1,
                "at",
                System.currentTimeMillis(),
                "read",
                false);
        JSONObject forTest = Library.obj("on", true, "all", true, "minutes", 47);
        lib.db.beginTransaction();
        try {
          lib.flag("x71231001", "follow", true);
          JSONObject rule = lib.rules(forTest);
          ok(
              Watch.scope(rule).contains(71231001)
                  && rule.getJSONArray("refs").getJSONObject(0).getLong("latest") == 71231004,
              "subscription list includes the cached tail");
          ok(Watch.scope(rule.put("all", false)).isEmpty(), "independent empty list stays empty");
          lib.flag("x71231001", "watch", true);
          lib.flag("x71231001", "follow", false);
          rule = lib.rules(forTest.put("all", false));
          ok(
              Watch.scope(rule).contains(71231001) && Watch.scope(rule.put("all", true)).isEmpty(),
              "independent watch does not subscribe");
        } finally {
          lib.db.endTransaction();
        }
        String originalNotices = prefs.getString("notices", "[]");
        prefs.edit().putString("notices", new JSONArray().put(notice).toString()).commit();
        try {
          runOnMainSync(
              () -> {
                app.connected = false;
                callActivityOnNewIntent(
                    app,
                    new Intent(ctx, MainActivity.class)
                        .setAction("app.bodao.mobile.OPEN")
                        .putExtra("thread", 71231001));
              });
          ok(
              until(
                  () ->
                      app.current() instanceof BookView
                          && ((BookView) app.current()).aligned
                          && ((BookView) app.current()).k.equals("x71231001")
                          && ((BookView) app.current()).target == 2),
              "notification opens first unread");
          ok(alerts.notices().getJSONObject(0).optBoolean("read"), "read acknowledgement");
          notice
              .put("first", 71231008)
              .put("latest", 71231008)
              .put("firstAt", 3)
              .put("total", 3)
              .put("read", false);
          prefs.edit().putString("notices", new JSONArray().put(notice).toString()).commit();
          alerts.mark("x71231001", 71231004);
          ok(
              !alerts.notices().getJSONObject(0).optBoolean("read"),
              "a newer reply survives an older acknowledgement");
          runOnMainSync(
              () -> {
                app.root(3);
                app.options.openNotice("x71231001");
              });
          ok(
              !(app.current() instanceof BookView)
                  && !alerts.notices().getJSONObject(0).optBoolean("read"),
              "partial offline page leaves missing reply unread");
        } finally {
          prefs.edit().putString("notices", originalNotices).commit();
          runOnMainSync(() -> app.root(0));
          for (String table : new String[] {"topics", "posts", "cached"})
            lib.db.delete(table, "k=?", new String[] {"x71231001"});
          runOnMainSync(app::finish);
        }
      }
      out.putString("result", "PASS " + n);
      finish(Activity.RESULT_OK, out);
    } catch (Throwable e) {
      out.putString(
          "result",
          "FAIL "
              + stage
              + " "
              + e.getClass().getSimpleName()
              + (e instanceof AssertionError
                  ? " " + e.getMessage()
                  : " " + e.getStackTrace()[0].toString()));
      finish(Activity.RESULT_CANCELED, out);
    }
  }
}
