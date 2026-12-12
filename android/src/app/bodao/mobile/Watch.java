package app.bodao.mobile;

import java.util.LinkedHashSet;
import org.json.JSONArray;
import org.json.JSONObject;

/** A run consumes a bounded set of pages, retaining a high-water ID per thread. */
final class Watch {
  interface Pages {
    JSONObject get(int id, int page) throws Exception;
  }

  static int minutes(JSONObject c) {
    return Math.max(1, Math.min(1440, c.optInt("minutes", 30)));
  }

  static long backgroundMillis(JSONObject c) {
    return Math.max(15, minutes(c)) * 60000L;
  }

  static LinkedHashSet<Integer> ids(JSONObject c, String field) {
    LinkedHashSet<Integer> ids = new LinkedHashSet<>();
    JSONArray a = c.optJSONArray(field);
    if (a != null)
      for (int i = 0; i < a.length(); i++) {
        long v = a.optLong(i);
        if (v > 0 && v <= Integer.MAX_VALUE && v != 9999999) ids.add((int) v);
      }
    return ids;
  }

  static LinkedHashSet<Integer> scope(JSONObject c) {
    return ids(c, c.optBoolean("all", true) ? "follow" : "list");
  }

  static boolean met(JSONObject c, JSONObject b) {
    return (c.optInt("replies") > 0 && b.optInt("add") >= c.optInt("replies"))
        || (c.optInt("po") > 0 && b.optInt("po") >= c.optInt("po"))
        || (c.optInt("words") > 0 && b.optInt("words") >= c.optInt("words"));
  }

  static int words(String s) {
    String t = s.replaceAll("[\\s\\p{Z}]+", "");
    return t.codePointCount(0, t.length());
  }

  static JSONObject seed(JSONObject ref) throws Exception {
    return new JSONObject()
        .put("total", Math.max(0, ref.optInt("total")))
        .put("latest", Math.max(0, ref.optInt("latest")));
  }

  private static void add(JSONObject o, String key, int n) throws Exception {
    o.put(key, (int) Math.min(Integer.MAX_VALUE, (long) o.optInt(key) + n));
  }

  static JSONObject advance(int id, JSONObject b, JSONObject c, Pages loader, long at)
      throws Exception {
    JSONObject first = loader.get(id, 1);
    int total = first.getInt("total"), pages = first.getInt("pages");
    int prior = b.optInt("total"), high = b.optInt("latest");
    // Absence of a baseline never turns a whole old thread into a new notification.
    if (prior == 0 && high == 0) prior = total;
    int start = Math.max(1, Math.min(pages, (Math.max(1, prior) - 1) / IslandData.SIZE + 1));
    if (prior >= total) start = pages;
    // Recheck the previous tail if a deletion might have shifted page boundaries.
    if (high > 0 && start > 1 && total > prior && (prior - 1) % IslandData.SIZE == 0) start--;
    int stop = Math.min(start + 3, pages), consumed = 0;
    int watermark = high;
    for (int page = start; page <= stop; page++) {
      JSONObject part = page == 1 ? first : loader.get(id, page);
      JSONArray posts = part.getJSONArray("replies");
      if (part.getInt("page") != page) throw new IllegalStateException();
      int previous = id;
      for (int i = 0; i < posts.length(); i++) {
        JSONObject p = posts.getJSONObject(i);
        int no = p.getInt("no");
        if (no <= previous) throw new IllegalArgumentException();
        previous = no;
        int pos = 2 + (page - 1) * IslandData.SIZE + i;
        consumed = pos;
        boolean fresh = high > 0 ? no > high : pos > prior;
        if (fresh && no > watermark) {
          if (b.optInt("add") == 0) b.put("first", no).put("firstAt", pos);
          add(b, "add", 1);
          add(b, "words", words(p.optString("body")));
          if (p.optBoolean("po")) add(b, "po", 1);
        }
        watermark = Math.max(watermark, no);
      }
    }
    b.put("total", stop == pages ? total : Math.max(consumed, prior));
    b.put("latest", Math.max(id, watermark));
    if (b.optInt("add") == 0 || !met(c, b)) return null;
    JSONObject n =
        new JSONObject()
            .put("key", "x" + id)
            .put("latest", b.getInt("latest"))
            .put("at", at)
            .put("read", false)
            .put("total", b.getInt("total"))
            .put("first", b.optInt("first"))
            .put("firstAt", b.optInt("firstAt"));
    b.remove("first");
    b.remove("firstAt");
    for (String k : new String[] {"add", "po", "words"}) {
      n.put(k, b.optInt(k));
      b.put(k, 0);
    }
    return n;
  }

  static JSONArray merge(JSONArray old, JSONObject next) throws Exception {
    JSONArray result = new JSONArray();
    result.put(next);
    String key = next.getString("key");
    for (int i = 0; i < old.length(); i++) {
      JSONObject prev = old.getJSONObject(i);
      if (key.equals(prev.optString("key"))) {
        if (prev.optInt("latest") >= next.optInt("latest")) return old;
        if (!prev.optBoolean("read")) {
          for (String k : new String[] {"add", "words", "po"}) add(next, k, prev.optInt(k));
          next.put("first", prev.optInt("first")).put("firstAt", prev.optInt("firstAt"));
        }
      } else if (result.length() < 250) result.put(prev);
    }
    return result;
  }
}
