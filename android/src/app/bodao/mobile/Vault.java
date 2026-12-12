package app.bodao.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONArray;
import org.json.JSONObject;

/** The account screen sees labels only. Cookie values stay inside the native client. */
final class Vault {
  private static final String KEY = "Bodao.v1.cookies";
  private final SharedPreferences storage;
  private static Vault instance;

  static synchronized Vault get(Context ctx) {
    if (instance == null) instance = new Vault(ctx.getApplicationContext());
    return instance;
  }

  private Vault(Context ctx) {
    storage = ctx.getSharedPreferences("vault", Context.MODE_PRIVATE);
  }

  private SecretKey key() throws Exception {
    KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
    ks.load(null);
    if (ks.containsAlias(KEY)) return (SecretKey) ks.getKey(KEY, null);
    KeyGenerator gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
    gen.init(
        new KeyGenParameterSpec.Builder(
                KEY, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setKeySize(256)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build());
    return gen.generateKey();
  }

  private JSONObject read() throws Exception {
    String data = storage.getString("box", "");
    if (data.isEmpty()) return new JSONObject().put("items", new JSONArray()).put("selected", -1);
    String[] parts = data.split("\\.");
    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    cipher.init(
        Cipher.DECRYPT_MODE,
        key(),
        new GCMParameterSpec(128, Base64.getDecoder().decode(parts[0])));
    byte[] plain = cipher.doFinal(Base64.getDecoder().decode(parts[1]));
    return new JSONObject(new String(plain, StandardCharsets.UTF_8));
  }

  private void write(JSONObject box) throws Exception {
    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    cipher.init(Cipher.ENCRYPT_MODE, key());
    byte[] encrypted = cipher.doFinal(box.toString().getBytes(StandardCharsets.UTF_8));
    String data =
        Base64.getEncoder().encodeToString(cipher.getIV())
            + "."
            + Base64.getEncoder().encodeToString(encrypted);
    if (!storage.edit().putString("box", data).commit()) throw new IllegalStateException();
  }

  synchronized void status(JSONObject out) throws Exception {
    JSONObject box = read();
    JSONArray rows = box.getJSONArray("items"), names = new JSONArray();
    for (int i = 0; i < rows.length(); i++) names.put(rows.getJSONObject(i).getString("name"));
    out.put("selected", box.getInt("selected")).put("names", names);
  }

  synchronized String active() throws Exception {
    JSONObject box = read();
    int i = box.getInt("selected");
    if (i < 0) return "";
    return box.getJSONArray("items").getJSONObject(i).getString("value");
  }

  synchronized String label(int index) throws Exception {
    return read().getJSONArray("items").getJSONObject(index).getString("name");
  }

  synchronized void add(String value, String label) throws Exception {
    String clean = IslandData.cookie(value, false);
    JSONObject box = read();
    JSONArray rows = box.getJSONArray("items");
    int slot = rows.length();
    for (int i = 0; i < rows.length(); i++)
      if (rows.getJSONObject(i).getString("value").equals(clean)) {
        slot = i;
        break;
      }
    String name = label.trim().replaceAll("[\\p{Cntrl}]", "");
    if (name.isEmpty()
        || name.contains(clean)
        || name.toLowerCase(java.util.Locale.ROOT).contains("userhash="))
      name = slot < rows.length() ? rows.getJSONObject(slot).getString("name") : "饼干 " + (slot + 1);
    rows.put(
        slot,
        new JSONObject()
            .put("value", clean)
            .put("name", name.substring(0, Math.min(30, name.length()))));
    write(box.put("selected", slot));
  }

  synchronized void select(int i) throws Exception {
    JSONObject box = read();
    if (i < -1 || i >= box.getJSONArray("items").length()) throw new IllegalArgumentException();
    write(box.put("selected", i));
  }

  synchronized void delete(int i) throws Exception {
    JSONObject box = read();
    JSONArray rows = box.getJSONArray("items");
    if (i < 0 || i >= rows.length()) throw new IllegalArgumentException();
    int old = box.getInt("selected");
    rows.remove(i);
    write(box.put("selected", old == i ? -1 : (old > i ? old - 1 : old)));
  }
}
