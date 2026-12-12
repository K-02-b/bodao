package app.bodao.mobile;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

/** Only plain text from the official API can reach the reader. */
final class IslandData {
  static final int SIZE = 19;
  static final String[] BOARDS = {
    "综合版1", "技术宅", "规则怪谈", "创作茶水间", "跑团", "文学", "游戏综合", "数码", "宠物", "社畜"
  };
  static final int[] FIDS = {4, 30, 91, 57, 111, 103, 2, 75, 118, 110};

  static int board(String name) {
    for (int i = 0; i < BOARDS.length; i++) if (BOARDS[i].equals(name)) return FIDS[i];
    throw new IllegalArgumentException();
  }

  static int requireId(long n) {
    if (n <= 0 || n == 9999999 || n > Integer.MAX_VALUE) throw new IllegalArgumentException();
    return (int) n;
  }

  static String plain(String html, int max) {
    Element el = Jsoup.parseBodyFragment(html).body();
    el.select("script,style,iframe").remove();
    String text = el.wholeText().trim().replaceAll("\\n{3,}", "\n\n");
    return text.substring(0, Math.min(max, text.length()));
  }

  static JSONObject post(JSONObject raw, String po) throws Exception {
    int id = requireId(raw.getLong("id"));
    String author = plain(raw.optString("user_hash"), 32);
    String title = plain(raw.optString("title"), 64);
    String text = plain(raw.optString("content"), 24000);
    String time = raw.optString("now").replaceAll("\\(.\\)", " ");
    if (text.isEmpty()) text = raw.optString("img").isEmpty() ? "[无正文]" : "[图片，请前往原站查看]";
    return new JSONObject()
        .put("no", id)
        .put("author", author.isEmpty() ? "匿名" : author)
        .put("po", po == null || (!author.isEmpty() && author.equals(po)))
        .put("time", time.substring(0, Math.min(time.length(), 16)))
        .put("title", "无标题".equals(title) ? "" : title)
        .put("body", text)
        .put("replies", Math.max(raw.optInt("ReplyCount"), 0));
  }

  static JSONObject boardPage(String json) throws Exception {
    JSONArray entries = new JSONArray(json), result = new JSONArray();
    for (int i = 0; i < entries.length(); i++) {
      JSONObject raw = entries.optJSONObject(i);
      if (raw != null && raw.has("fid") && raw.optInt("id") != 9999999) result.put(post(raw, null));
    }
    if (result.length() == 0) throw new IllegalArgumentException();
    return new JSONObject().put("items", result);
  }

  static JSONObject threadPage(String json, int expected, int page) throws Exception {
    JSONObject raw = new JSONObject(json);
    JSONObject op = post(raw, null);
    if (expected != op.getInt("no") || !raw.has("ReplyCount")) throw new IllegalArgumentException();
    int count = raw.getInt("ReplyCount"), pages = Math.max(1, (count + SIZE - 1) / SIZE);
    if (count < 0 || page < 1 || page > pages) throw new IllegalArgumentException();
    JSONArray rows = raw.getJSONArray("Replies"), result = new JSONArray();
    for (int i = 0; i < rows.length(); i++) {
      JSONObject row = rows.optJSONObject(i);
      if (row == null
          || !row.has("fid")
          || row.optInt("id") == 9999999
          || row.optInt("id") == expected) continue;
      result.put(post(row, op.getString("author")));
    }
    if (count > 0 && result.length() == 0) throw new IllegalArgumentException();
    return new JSONObject()
        .put("op", op)
        .put("replies", result)
        .put("page", page)
        .put("pages", pages)
        .put("total", 1 + count);
  }

  static JSONArray subscriptions(String json) throws Exception {
    JSONArray a = new JSONArray(json), result = new JSONArray();
    for (int i = 0; i < a.length(); i++) {
      JSONObject row = a.getJSONObject(i);
      long id = row.getLong("id");
      if (id <= 0 || id == 9999999 || id > Integer.MAX_VALUE) continue;
      row.put("ReplyCount", row.optInt("reply_count", row.optInt("ReplyCount")));
      JSONObject entry = post(row, null);
      String name = "X 岛";
      for (int j = 0; j < FIDS.length; j++) if (row.optInt("fid") == FIDS[j]) name = BOARDS[j];
      result.put(entry.put("board", name));
    }
    return result;
  }

  static int[] cookieIds(String html) {
    LinkedHashSet<Integer> values = new LinkedHashSet<>();
    for (Element cell : Jsoup.parse(html).select("div.am-g tr td:nth-child(2)")) {
      String s = cell.text().trim();
      if (s.matches("[1-9][0-9]{0,8}")) values.add(Integer.parseInt(s));
    }
    int[] ids = new int[values.size()];
    int i = 0;
    for (int n : values) ids[i++] = n;
    return ids;
  }

  private static String decoded(String encoded) throws Exception {
    String clean = encoded.trim().replace('-', '+').replace('_', '/');
    return new String(Base64.getDecoder().decode(clean), StandardCharsets.UTF_8);
  }

  static String officialExport(String html) throws Exception {
    Element img = Jsoup.parse(html).selectFirst(".tpl-form-maintext img");
    if (img == null) throw new IllegalArgumentException();
    Matcher q = Pattern.compile("[?&]text=([^&#]+)").matcher(img.attr("src"));
    if (!q.find()) throw new IllegalArgumentException();
    // The QR payload is already present. Never request the image or follow its URL.
    return cookie(decoded(URLDecoder.decode(q.group(1).replace("+", "%2B"), "UTF-8")), false);
  }

  static String cookie(String input, boolean qr) throws Exception {
    if (input == null || input.length() > 16384) throw new IllegalArgumentException();
    String value = input.trim();
    if (!value.startsWith("{") && !value.toLowerCase(java.util.Locale.ROOT).contains("userhash=")) {
      try {
        String d = decoded(value).trim();
        if (d.startsWith("{")) value = d;
      } catch (IllegalArgumentException ignored) {
      }
    }
    if (value.startsWith("{")) {
      JSONObject j = new JSONObject(value);
      Object field = j.has("cookie") ? j.get("cookie") : j.get("userhash");
      if (!(field instanceof String)) throw new IllegalArgumentException();
      value = ((String) field).trim();
    } else if (qr
        && !value.matches("(?i)userhash=[^;\\s]+;?")
        && !value.matches("[a-zA-Z0-9%+_./~-]{16,2048}={0,2}"))
      throw new IllegalArgumentException();
    if (value.contains("\r") || value.contains("\n")) throw new IllegalArgumentException();
    Matcher m =
        Pattern.compile("(?i)(?:^|;)\\s*(?:cookie:\\s*)?userhash=([^;\\s]+)\\s*(?:;|$)")
            .matcher(value);
    if (m.find()) value = m.group(1);
    if (!value.matches("[a-zA-Z0-9%+_./~:-]{6,2048}={0,2}")) throw new IllegalArgumentException();
    return value;
  }
}
