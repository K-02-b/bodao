package app.bodao.mobile;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.google.zxing.qrcode.QRCodeWriter;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;

public final class DomainTest {
  static int assertions;

  static void ok(boolean v, String message) {
    assertions++;
    if (!v) throw new AssertionError(message);
  }

  interface Attempt {
    void run() throws Exception;
  }

  static void rejects(Attempt a, String message) throws Exception {
    try {
      a.run();
    } catch (Exception expected) {
      ok(true, message);
      return;
    }
    throw new AssertionError(message);
  }

  static JSONObject fixture(int id, int count, int page) throws Exception {
    JSONObject head =
        new JSONObject()
            .put("id", String.valueOf(id))
            .put("ReplyCount", String.valueOf(count))
            .put("title", "无标题")
            .put("user_hash", "abC")
            .put("fid", "4")
            .put("content", "第一行<br>第二行 <script>danger()</script><b>第三行</b>");
    JSONArray posts = new JSONArray();
    posts.put(new JSONObject().put("id", 9999999).put("content", "Tip"));
    for (int i = 1 + 19 * (page - 1); i <= Math.min(count, 19 * page); i++) {
      posts.put(
          new JSONObject()
              .put("id", id + 3 * i)
              .put("fid", 4)
              .put("content", "回<br>复 🌊")
              .put("user_hash", i % 5 == 0 ? "abC" : "qaz"));
    }
    return head.put("Replies", posts);
  }

  static Watch.Pages source(int n) {
    return (id, p) -> IslandData.threadPage(fixture(id, n, p).toString(), id, p);
  }

  static JSONObject step(JSONObject b, JSONObject c, int replies) throws Exception {
    return Watch.advance(100, b, c, source(replies), 1700000000000L);
  }

  // Encode a synthetic export and decode its actual black and white pixels, entirely in memory.
  static String scanFixture(String value, int edge) throws Exception {
    BitMatrix code = new QRCodeWriter().encode(value, BarcodeFormat.QR_CODE, edge, edge);
    int[] argb = new int[edge * edge];
    for (int y = 0; y < edge; y++)
      for (int x = 0; x < edge; x++) argb[y * edge + x] = code.get(x, y) ? 0xff151515 : 0xfffafafa;
    BinaryBitmap bitmap =
        new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(edge, edge, argb)));
    return IslandData.cookie(new QRCodeReader().decode(bitmap).getText(), true);
  }

  static void reminderBoundaries() throws Exception {
    JSONObject config = new JSONObject();
    ok(Watch.minutes(config) == 30, "initial interval");
    config.put("minutes", 1);
    ok(
        Watch.minutes(config) == 1 && Watch.backgroundMillis(config) == 900000L,
        "one minute foreground");
    ok(Watch.backgroundMillis(config.put("minutes", 15)) == 900000L, "exact Android minimum");
    ok(Watch.backgroundMillis(config.put("minutes", 1440)) == 86400000L, "whole day");
    config.put("follow", new JSONArray("[12,23,34]")).put("list", new JSONArray("[23,45,45]"));
    ok(Watch.scope(config).toString().equals("[12, 23, 34]"), "initial full list");
    ok(Watch.scope(config.put("all", false)).toString().equals("[23, 45]"), "overlapping lists");
    ok(Watch.scope(config.put("list", new JSONArray())).isEmpty(), "no fallback to full");
    ok(Watch.scope(config.put("all", true)).size() == 3, "independent edit leaves subscriptions");
    JSONObject diff = new JSONObject().put("add", 2).put("po", 1).put("words", 60);
    ok(!Watch.met(config, diff), "do not notify with all thresholds disabled");
    config.put("replies", 3).put("po", 1).put("words", 100);
    ok(Watch.met(config, diff), "PO only above threshold");
    ok(!Watch.met(config.put("po", 0), diff), "zero disables an individual rule");
    ok(Watch.met(config.put("words", 60), diff), "word count exactly meets threshold");
    JSONArray older = new JSONArray();
    for (int i = 1; i <= 250; i++)
      older.put(new JSONObject().put("key", "x" + i).put("latest", i + 1));
    JSONArray inbox = Watch.merge(older, new JSONObject().put("key", "x302").put("latest", 400));
    ok(
        inbox.length() == 250
            && "x302".equals(inbox.getJSONObject(0).getString("key"))
            && "x249".equals(inbox.getJSONObject(249).getString("key")),
        "bounded newest-first message history");
  }

  public static void main(String[] args) throws Exception {
    ReadingTrail trail = new ReadingTrail();
    ReadingTrail.Spot first = new ReadingTrail.Spot(186, 68612186L, 34, false);
    trail.savePage(13, first);
    ok(trail.page(13, false) == first, "round trip keeps precise scroll");
    ok(trail.page(13, true) == null && trail.page(14, false) == null, "PO and other pages isolated");
    trail.quote(first);
    trail.quote(new ReadingTrail.Spot(188, 68612188L, 19, true));
    ok(trail.quotes.pop().po && trail.quotes.pop().offset == 34, "nested references unwind in order");
    for (int i = 1; i < 80; i++) {
      trail.savePage(i, first);
      trail.quote(first);
    }
    ok(trail.page(1, false) == null && trail.quotes.size() == 16, "bounded history");
    reminderBoundaries();
    JSONObject c =
        new JSONObject(
            "{\"all\":true,\"follow\":[1,3,3,0,-5,9999999],\"list\":[5,6],\"minutes\":7,\"replies\":1}");
    ok(Watch.scope(c).toString().equals("[1, 3]"), "full subscriptions");
    c.put("all", false);
    ok(Watch.scope(c).toString().equals("[5, 6]"), "independent list");
    ok(Watch.scope(c.put("all", true)).size() == 2, "switch does not erase");
    ok(Watch.minutes(c) == 7 && Watch.backgroundMillis(c) == 900000L, "background minimum");
    c.put("minutes", 51);
    ok(Watch.backgroundMillis(c) == 3060000L, "custom interval");
    ok(
        Watch.minutes(c.put("minutes", 0)) == 1 && Watch.minutes(c.put("minutes", 2000)) == 1440,
        "clamp");
    JSONObject p = source(20).get(100, 1);
    ok(
        p.getInt("pages") == 2
            && p.getInt("total") == 21
            && p.getJSONArray("replies").length() == 19,
        "filter tips");
    ok(p.getJSONObject("op").getString("title").isEmpty(), "default title");
    String plain = p.getJSONObject("op").getString("body");
    ok(plain.equals("第一行\n第二行 第三行"), "HTML to plain text");
    ok(p.getJSONArray("replies").getJSONObject(4).getBoolean("po"), "public PO identity");
    ok(Watch.words(" 中 文\n🌊\u3000") == 3, "unicode scalar count");
    ok(
        IslandData.boardPage(new JSONArray().put(fixture(100, 20, 1)).toString())
                .getJSONArray("items")
                .getJSONObject(0)
                .getInt("replies")
            == 20,
        "listing count");
    rejects(() -> IslandData.board("invalid"), "unsupported board");
    rejects(() -> IslandData.threadPage(fixture(100, 20, 1).toString(), 101, 1), "wrong ID");
    rejects(() -> source(5).get(100, 2), "beyond last page");
    JSONObject b = new JSONObject();
    ok(step(b, c, 40) == null, "no historical notification");
    ok(b.getInt("latest") == 220, "baseline latest ID");
    ok(step(b, c, 40) == null, "no duplicate");
    JSONObject m1 = step(b, c, 45);
    ok(m1.getInt("add") == 5 && m1.getInt("po") == 1 && m1.getInt("words") == 15, "new posts only");
    ok(m1.getInt("first") == 223 && m1.getInt("firstAt") == 42, "first unread ID and floor");
    JSONObject m2 = step(b, c, 60);
    ok(m2.getInt("add") == 15 && m2.getInt("po") == 3, "cross-page");
    JSONArray msgs = Watch.merge(Watch.merge(new JSONArray(), m1), m2);
    ok(msgs.length() == 1 && msgs.getJSONObject(0).getInt("add") == 20, "coalesced unread");
    ok(
        msgs.getJSONObject(0).optInt("first") == 223
            && msgs.getJSONObject(0).optInt("firstAt") == 42,
        "coalesced jump starts at oldest unread");
    ok(Watch.merge(msgs, m1) == msgs, "ignore stale messages");
    msgs.getJSONObject(0).put("read", true);
    ok(
        Watch.merge(msgs, step(b, c, 61)).getJSONObject(0).getInt("add") == 1,
        "read resets counters");
    b = Watch.seed(new JSONObject().put("total", 20));
    ok(step(b, c, 20).getInt("add") == 1, "page seam, no latest");
    b = Watch.seed(new JSONObject().put("latest", 157).put("total", 20));
    ok(step(b, c, 20).getInt("add") == 1, "page seam with latest");
    c.put("replies", 0).put("po", 1);
    ok(step(b, c, 24) == null, "PO threshold not met");
    ok(step(b, c, 25).getInt("add") == 5, "PO threshold accumulates");
    c.put("po", 0).put("words", 6);
    ok(step(b, c, 26) == null, "length under threshold");
    ok(step(b, c, 27).getInt("words") == 6, "length threshold");
    c.put("replies", 1);
    ok(step(b, c, 27) == null, "avoid duplicate on reconfigure");
    b = Watch.seed(new JSONObject().put("total", 1));
    int sum = 0;
    for (int i = 0; i < 8; i++) {
      JSONObject result = step(b, c, 310);
      if (result != null) sum += result.getInt("add");
    }
    ok(sum == 310 && b.getInt("total") == 311, "large update resumes without loss or repetition");
    b = new JSONObject();
    ok(step(b, c, 0) == null && step(b, c, 1).getInt("add") == 1, "first new reply");
    JSONObject sampleFeed = fixture(101, 18, 1).put("reply_count", "73").put("uuid", "excluded");
    JSONObject imported =
        IslandData.subscriptions(new JSONArray().put(sampleFeed).toString()).getJSONObject(0);
    ok(
        imported.getInt("replies") == 73 && imported.getString("board").equals("综合版1"),
        "feed normalization");
    ok(
        !imported.has("uuid") && !imported.has("user_id"),
        "no feed identifiers in subscription data");
    String sample = "sample_123%2B";
    String js = new JSONObject().put("cookie", sample).put("name", "示例").toString();
    String qr = Base64.getEncoder().encodeToString(js.getBytes(StandardCharsets.UTF_8));
    ok(scanFixture(qr, 256).equals(sample), "ZXing export scan");
    ok(scanFixture("userhash=" + sample, 512).equals(sample), "ZXing userhash scan");
    rejects(
        () -> scanFixture("https://example.invalid/", 320),
        "reject a link even if QR image decodes");
    ok(IslandData.cookie(sample, false).equals(sample), "raw input");
    ok(
        IslandData.cookie("synthetic_value_1234", true).equals("synthetic_value_1234"),
        "raw value QR");
    ok(
        IslandData.cookie("Cookie: a=discard; userhash=" + sample + "; unrelated=discard", false)
            .equals(sample),
        "isolated cookie field");
    ok(
        IslandData.cookie(js, false).equals(sample) && IslandData.cookie(qr, true).equals(sample),
        "JSON and QR");
    ok(
        IslandData.officialExport(
                "<div class=tpl-form-maintext><img src='https://example.invalid/?text="
                    + qr
                    + "'></div>")
            .equals(sample),
        "no QR fetch");
    ok(
        Arrays.equals(
            IslandData.cookieIds(
                "<div class=am-g><table><tr><td>1</td><td>78</td></tr></table></div>"),
            new int[] {78}),
        "pick own ID");
    rejects(() -> IslandData.cookie("userhash=sample\r\nbar: test", false), "header injection");
    rejects(() -> IslandData.cookie("https://example.invalid", true), "QR URL rejected");
    rejects(() -> IslandData.cookie("PHPSESSID=discard", false), "foreign cookie");
    rejects(() -> IslandData.cookie("{\"name\":\"no cookie\"}", false), "missing field");
    System.out.println(
        "Native domain tests passed (" + assertions + " checks). No credentials or network used.");
  }
}
