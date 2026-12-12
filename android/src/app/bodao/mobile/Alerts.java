package app.bodao.mobile;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONArray;
import org.json.JSONObject;

final class Alerts {
  static final int TASK = 7665;
  static final String REPLIES = "replies", AUTHOR = "author";
  private static final AtomicBoolean busy = new AtomicBoolean(false);
  private static Alerts instance;
  private final Context ctx;
  private final NotificationManager notifications;
  private final JobScheduler jobs;
  private final SharedPreferences prefs;
  private final Island api;
  private int generation;

  static synchronized Alerts get(Context ctx) {
    if (instance == null) instance = new Alerts(ctx.getApplicationContext());
    return instance;
  }

  private Alerts(Context context) {
    ctx = context;
    notifications = ctx.getSystemService(NotificationManager.class);
    jobs = ctx.getSystemService(JobScheduler.class);
    prefs = ctx.getSharedPreferences("alerts", Context.MODE_PRIVATE);
    api = new Island(ctx);
    register(REPLIES, "订阅更新", "订阅或单独提醒名单里的新回复");
    register(AUTHOR, "PO 更新", "订阅或单独提醒名单中楼主的新回复");
  }

  private void register(String id, String title, String desc) {
    NotificationChannel channel =
        new NotificationChannel(id, title, NotificationManager.IMPORTANCE_DEFAULT);
    channel.setDescription(desc);
    channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
    notifications.createNotificationChannel(channel);
  }

  private boolean allowed(String id) {
    NotificationChannel c = notifications.getNotificationChannel(id);
    return c != null
        && c.getImportance() != NotificationManager.IMPORTANCE_NONE
        && notifications.areNotificationsEnabled();
  }

  synchronized JSONObject status() throws Exception {
    JSONObject device = new JSONObject();
    Vault.get(ctx).status(device);
    return device
        .put("allowed", notifications.areNotificationsEnabled())
        .put(
            "channels",
            new JSONObject().put(REPLIES, allowed(REPLIES)).put(AUTHOR, allowed(AUTHOR)))
        .put("scheduled", jobs.getPendingJob(TASK) != null)
        .put("check", prefs.getLong("checked", 0))
        .put("checking", busy.get())
        .put("failures", prefs.getInt("failures", 0))
        .put("remaining", prefs.getInt("remaining", 0));
  }

  private JSONObject config() throws Exception {
    return new JSONObject(prefs.getString("rules", "{}"));
  }

  synchronized JSONArray notices() throws Exception {
    return new JSONArray(prefs.getString("notices", "[]"));
  }

  synchronized void configure(JSONObject input) throws Exception {
    JSONObject c = new JSONObject();
    c.put("on", input.optBoolean("on"))
        .put("all", input.optBoolean("all", true))
        .put("minutes", Watch.minutes(input));
    for (String field : new String[] {"replies", "po", "words"})
      c.put(field, Math.max(0, Math.min(999999, input.optInt(field))));
    LinkedHashSet<Integer> both = Watch.ids(input, "follow");
    c.put("follow", new JSONArray(both));
    LinkedHashSet<Integer> list = Watch.ids(input, "list");
    c.put("list", new JSONArray(list));
    both.addAll(list);
    boolean changed = !prefs.getString("rules", "").equals(c.toString());
    SharedPreferences.Editor edit = prefs.edit();
    if (changed) {
      generation++;
      edit.putString("rules", c.toString()).putInt("cursor", 0).putInt("remaining", 0);
      // Preserve both sets of baselines when switching mode. Drop only IDs removed from both.
      for (String key : prefs.getAll().keySet())
        if (key.startsWith("base:") && !both.contains(Integer.parseInt(key.substring(5))))
          edit.remove(key);
    }
    JSONArray refs = input.optJSONArray("refs");
    if (refs != null)
      for (int i = 0; i < refs.length(); i++) {
        JSONObject ref = refs.optJSONObject(i);
        if (ref == null) continue;
        int id = ref.optInt("id");
        if (both.contains(id) && !prefs.contains("base:" + id))
          edit.putString("base:" + id, Watch.seed(ref).toString());
      }
    if (!edit.commit()) throw new IllegalStateException();
    JobInfo old = jobs.getPendingJob(TASK);
    if (!c.optBoolean("on") || Watch.scope(c).isEmpty()) {
      if (old != null) jobs.cancel(TASK);
      return;
    }
    long interval = Watch.backgroundMillis(c);
    if (old != null && old.getIntervalMillis() == interval) return;
    JobInfo job =
        new JobInfo.Builder(TASK, new ComponentName(ctx, UpdateJob.class))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(interval)
            .setPersisted(true)
            .build();
    if (jobs.schedule(job) != JobScheduler.RESULT_SUCCESS) throw new IllegalStateException();
  }

  synchronized void mark(String key) throws Exception {
    mark(key, 0);
  }

  synchronized void mark(String key, long through) throws Exception {
    JSONArray all = notices();
    for (int i = 0; i < all.length(); i++) {
      JSONObject m = all.getJSONObject(i);
      if ((key.isEmpty() || key.equals(m.optString("key")))
          && (through == 0 || m.optLong("latest") <= through)) {
        m.put("read", true);
        notifications.cancel(Integer.parseInt(m.getString("key").substring(1)));
      }
    }
    prefs.edit().putString("notices", all.toString()).apply();
  }

  boolean show(int id, int count, boolean author, boolean test) {
    String channel = author ? AUTHOR : REPLIES;
    if (!allowed(channel)) return false;
    Intent open =
        new Intent(ctx, MainActivity.class)
            .setAction("app.bodao.mobile.OPEN")
            .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    if (!test) open.putExtra("thread", id);
    PendingIntent action =
        PendingIntent.getActivity(
            ctx, id, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    Notification hidden =
        new Notification.Builder(ctx, channel)
            .setSmallIcon(R.drawable.sail)
            .setContentTitle("泊岛")
            .setContentText("有新的串更新")
            .build();
    Notification n =
        new Notification.Builder(ctx, channel)
            .setSmallIcon(R.drawable.sail)
            .setContentTitle(test ? "泊岛 · 通知测试" : (author ? "PO 更新" : "订阅更新") + " · No." + id)
            .setContentText(test ? "系统通知已送达，本次测试没有访问 X 岛。" : "有 " + count + " 条新回复，点此继续阅读")
            .setShowWhen(true)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_SOCIAL)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(hidden)
            .setContentIntent(action)
            .setColor(0xFF356AF4)
            .build();
    try {
      notifications.notify(id, n);
      return true;
    } catch (SecurityException ignored) {
      return false;
    }
  }

  private synchronized void save(int id, JSONObject b, JSONObject message, int cursor, int left)
      throws Exception {
    SharedPreferences.Editor editor =
        prefs
            .edit()
            .putString("base:" + id, b.toString())
            .putInt("cursor", cursor)
            .putInt("remaining", left);
    boolean isPo = message != null && message.optInt("po") > 0;
    if (message != null) editor.putString("notices", Watch.merge(notices(), message).toString());
    if (!editor.commit()) throw new IllegalStateException();
    if (message != null) show(id, message.getInt("add"), isPo, false);
  }

  private synchronized boolean valid(int gen, AtomicBoolean stop) {
    return generation == gen && !stop.get();
  }

  JSONObject run(boolean manual, AtomicBoolean stop) throws Exception {
    if (!busy.compareAndSet(false, true)) return new JSONObject().put("busy", true);
    try {
      int epoch;
      JSONObject c;
      int cursor;
      synchronized (this) {
        c = config();
        epoch = generation;
        cursor = prefs.getInt("cursor", 0);
      }
      if (!manual && !c.optBoolean("on")) return new JSONObject();
      ArrayList<Integer> ids = new ArrayList<>(Watch.scope(c));
      int size = ids.size(), n = 0, changed = 0, failures = 0;
      if (size == 0) return new JSONObject().put("checked", 0);
      int remaining = prefs.getInt("remaining", 0);
      if (remaining <= 0 || remaining > size) remaining = size;
      long until = SystemClock.elapsedRealtime() + 180000;
      // A budget avoids monopolising a job window. The cursor is durable, even on failure.
      for (; n < remaining && SystemClock.elapsedRealtime() < until && valid(epoch, stop); n++) {
        int id = ids.get((cursor + n) % size), next = (cursor + n + 1) % size;
        try {
          JSONObject b = new JSONObject(prefs.getString("base:" + id, "{}"));
          JSONObject m =
              Watch.advance(
                  id,
                  b,
                  c,
                  (number, page) -> {
                    if (!valid(epoch, stop)) throw new InterruptedException();
                    return api.thread(number, page);
                  },
                  System.currentTimeMillis());
          synchronized (this) {
            if (!valid(epoch, stop)) break;
            save(id, b, m, next, remaining - n - 1);
            if (m != null) changed++;
          }
        } catch (Exception e) {
          synchronized (this) {
            if (!valid(epoch, stop)) break;
            failures++;
            prefs.edit().putInt("cursor", next).putInt("remaining", remaining - n - 1).apply();
          }
        }
      }
      synchronized (this) {
        if (valid(epoch, stop))
          prefs
              .edit()
              .putLong("checked", System.currentTimeMillis())
              .putInt("failures", failures)
              .apply();
      }
      return new JSONObject()
          .put("changed", changed)
          .put("failures", failures)
          .put("checked", n)
          .put("remaining", remaining - n);
    } finally {
      busy.set(false);
    }
  }
}
