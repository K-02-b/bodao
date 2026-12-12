package app.bodao.mobile;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;
import org.jsoup.Jsoup;

/** Fixed HTTPS origin. No external redirects and no use of browser cookie storage. */
final class Island {
  static final String HOST = "www.nmbxd1.com", BASE = "https://" + HOST;
  private static final String USER = "/Member/User/";
  private static final Object gate = new Object();
  private static long next;
  private final Vault vault;

  Island(Context context) {
    vault = Vault.get(context);
  }

  private static void throttle() throws Exception {
    synchronized (gate) {
      long delay = next - System.currentTimeMillis();
      if (delay > 3000) throw new IOException();
      if (delay > 0) Thread.sleep(delay);
      next = System.currentTimeMillis() + 2100;
    }
  }

  private static byte[] request(
      String path, String value, CookieManager session, byte[] body, String type) throws Exception {
    if (!path.startsWith("/") || path.startsWith("//") || path.indexOf('\\') >= 0)
      throw new IllegalArgumentException();
    URL url = new URL(BASE + path);
    HttpsURLConnection c = (HttpsURLConnection) url.openConnection();
    c.setConnectTimeout(11000);
    c.setReadTimeout(14000);
    c.setInstanceFollowRedirects(false);
    c.setUseCaches(false);
    c.setRequestProperty("User-Agent", "Bodao/0.1 Android (X Island reader)");
    c.setRequestProperty("Referer", BASE + "/");
    if (session != null) {
      for (Map.Entry<String, List<String>> row :
          session.get(url.toURI(), Collections.emptyMap()).entrySet())
        for (String v : row.getValue()) if (!v.isEmpty()) c.addRequestProperty(row.getKey(), v);
    } else if (!value.isEmpty()) c.setRequestProperty("Cookie", "userhash=" + value);
    try {
      if (body != null) {
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setFixedLengthStreamingMode(body.length);
        c.setRequestProperty("Content-Type", type);
        try (OutputStream out = c.getOutputStream()) {
          out.write(body);
        }
      }
      int response = c.getResponseCode();
      if (response == 429 || response == 503) {
        int seconds = c.getHeaderFieldInt("Retry-After", 60);
        synchronized (gate) {
          next = System.currentTimeMillis() + 1000L * Math.max(60, seconds);
        }
      }
      if (response != 200) throw new IOException();
      if (session != null) session.put(url.toURI(), c.getHeaderFields());
      try (InputStream in = c.getInputStream()) {
        return read(in, 4000000);
      }
    } finally {
      c.disconnect();
    }
  }

  static byte[] read(InputStream in, int limit) throws IOException {
    if (in == null) throw new IOException();
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buf = new byte[8192];
    int n;
    while ((n = in.read(buf)) != -1) {
      if (out.size() + n > limit) throw new IOException();
      out.write(buf, 0, n);
    }
    return out.toByteArray();
  }

  private static String utf(byte[] b) {
    return new String(b, StandardCharsets.UTF_8);
  }

  private static String encode(String s) throws Exception {
    return URLEncoder.encode(s, "UTF-8");
  }

  JSONObject board(String name, int page) throws Exception {
    if (page < 1 || page > 100) throw new IllegalArgumentException();
    int fid = IslandData.board(name);
    throttle();
    String raw =
        utf(request("/Api/showf?id=" + fid + "&page=" + page, vault.active(), null, null, null));
    return IslandData.boardPage(raw);
  }

  JSONObject thread(int id, int page) throws Exception {
    IslandData.requireId(id);
    if (page < 1 || page > 20000) throw new IllegalArgumentException();
    throttle();
    String raw =
        utf(request("/Api/thread?id=" + id + "&page=" + page, vault.active(), null, null, null));
    return IslandData.threadPage(raw, id, page);
  }

  org.json.JSONArray subscriptions(String ownId, int page) throws Exception {
    if (!ownId.matches("[0-9A-Za-z_-]{8,128}") || page < 1) throw new IllegalArgumentException();
    throttle();
    String data =
        utf(
            request(
                "/Api/feed?uuid=" + encode(ownId) + "&page=" + page,
                vault.active(),
                null,
                null,
                null));
    return IslandData.subscriptions(data);
  }

  static final class Session {
    private final CookieManager jar = new CookieManager(null, CookiePolicy.ACCEPT_ORIGINAL_SERVER);
    private volatile boolean closed;

    private byte[] fetch(String path, byte[] form) throws Exception {
      if (closed) throw new IOException();
      byte[] result =
          request(USER + path, "", jar, form, "application/x-www-form-urlencoded; charset=UTF-8");
      if (closed) {
        clear();
        throw new IOException();
      }
      return result;
    }

    byte[] captcha() throws Exception {
      return fetch("Index/verify.html", null);
    }

    int[] login(String email, String password, String verify) throws Exception {
      String form =
          "email=" + encode(email) + "&password=" + encode(password) + "&verify=" + encode(verify);
      String html = utf(fetch("Index/login.html", form.getBytes(StandardCharsets.UTF_8)));
      if (Jsoup.parse(html).selectFirst("p.error") != null) throw new IOException();
      boolean found = false;
      for (HttpCookie c : jar.getCookieStore().getCookies())
        if ("memberUserspapapa".equals(c.getName()) && !c.hasExpired()) found = true;
      if (!found) throw new IOException();
      return IslandData.cookieIds(utf(fetch("Cookie/index.html", null)));
    }

    String obtain(int id) throws Exception {
      if (id <= 0) throw new IllegalArgumentException();
      return IslandData.officialExport(utf(fetch("Cookie/export/id/" + id + ".html", null)));
    }

    void clear() {
      closed = true;
      jar.getCookieStore().removeAll();
    }
  }

  private static void field(StringBuilder b, String sep, String name, String value) {
    b.append("--")
        .append(sep)
        .append("\r\nContent-Disposition: form-data; name=\"")
        .append(name)
        .append("\"\r\n\r\n")
        .append(value)
        .append("\r\n");
  }

  static boolean submit(int id, String board, String title, String text, String approved)
      throws Exception {
    if (approved.isEmpty() || text.trim().isEmpty() || text.length() > 3300 || title.length() > 100)
      throw new IllegalArgumentException();
    String sep = "Bodao" + UUID.randomUUID().toString().replace("-", "");
    StringBuilder b = new StringBuilder();
    if (id == 0) {
      field(b, sep, "fid", String.valueOf(IslandData.board(board)));
      if (!title.trim().isEmpty()) field(b, sep, "title", title);
    } else field(b, sep, "resto", String.valueOf(IslandData.requireId(id)));
    field(b, sep, "content", text);
    b.append("--").append(sep).append("--\r\n");
    String path = id == 0 ? "/Home/Forum/doPostThread.html" : "/Home/Forum/doReplyThread.html";
    String response =
        utf(
            request(
                path,
                approved,
                null,
                b.toString().getBytes(StandardCharsets.UTF_8),
                "multipart/form-data; boundary=" + sep));
    return Jsoup.parse(response).selectFirst("p.success") != null;
  }
}
