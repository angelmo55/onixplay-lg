package tv.orbita.app;

import android.content.*;
import org.json.*;

public final class Store {
  private final android.content.SharedPreferences prefs;

  public Store(Context c) {
    prefs = c.getSharedPreferences("orbita", Context.MODE_PRIVATE);
    if (!prefs.getBoolean("profiles:v2", false)) {
      JSONArray profiles = array("addons");
      for (String url : new String[] {Api.DEFAULT_MANIFEST, Api.TORRENTIO_MANIFEST})
        if (!contains(profiles, url)) profiles.put(url);
      prefs.edit().putString("addons", profiles.toString()).putBoolean("profiles:v2", true).apply();
    }
    if (!prefs.getBoolean("profiles:v3", false)) {
      JSONArray profiles = array("addons");
      for (String url : AddonDirectory.BUILT_INS)
        if (!contains(profiles, url)) profiles.put(url);
      prefs.edit().putString("addons", profiles.toString()).putBoolean("profiles:v3", true).apply();
    }
    if (!prefs.getBoolean("profiles:v4", false)) {
      JSONArray profiles = array("addons");
      for (AddonDirectory.Provider provider : AddonDirectory.Provider.values())
        if (!provider.starter.isEmpty() && providerUrl(provider, profiles).isEmpty()) profiles.put(provider.starter);
      prefs.edit().putString("addons", profiles.toString()).putBoolean("profiles:v4", true).apply();
    }
  }

  public static boolean contains(JSONArray list, String value) {
    for (int i = 0; i < list.length(); i++) if (value.equals(list.optString(i))) return true;
    return false;
  }

  String providerUrl(AddonDirectory.Provider provider, JSONArray installed) {
    String saved = value("provider:" + provider.name(), "");
    if (!saved.isEmpty() && contains(installed, saved)) return saved;
    for (int i = 0; i < installed.length(); i++) {
      String url = installed.optString(i);
      if (provider.matches(url)) return url;
    }
    return "";
  }

  AddonDirectory.Provider providerFor(String url) {
    for (AddonDirectory.Provider provider : AddonDirectory.Provider.values())
      if (provider.matches(url) || url.equals(value("provider:" + provider.name(), "")) && !url.isEmpty())
        return provider;
    return null;
  }

  void rememberProvider(AddonDirectory.Provider provider, String url) {
    set("provider:" + provider.name(), url);
  }

  JSONArray enabledAddons() {
    JSONArray profiles = array("addons"), muted = array("addons:disabled"), active = new JSONArray();
    for (int i = 0; i < profiles.length(); i++) {
      String url = profiles.optString(i);
      if (!url.isEmpty() && !contains(muted, url) && !contains(active, url)) active.put(url);
    }
    return active;
  }

  public JSONArray activeProfiles() {
    JSONArray enabled = enabledAddons(), active = new JSONArray();
    String selected = selectedProfile();
    if (!selected.isEmpty()) return new JSONArray().put(selected);
    String preferred = value("profile", "");
    if (contains(enabled, preferred) && !AddonDirectory.supplemental(preferred)) active.put(preferred);
    for (int i = 0; i < enabled.length(); i++) {
      String url = enabled.optString(i);
      if (!AddonDirectory.supplemental(url) && !contains(active, url)) active.put(url);
    }
    return active;
  }

  String selectedProfile() {
    String url = value("profile", "");
    return flag("profile:solo", false) && !AddonDirectory.supplemental(url)
        && contains(enabledAddons(), url) ? url : "";
  }

  void selectProfile(String url) {
    prefs.edit().putString("profile", url).putBoolean("profile:solo", !url.isEmpty()).apply();
  }

  boolean addonEnabled(String url) {
    return !contains(array("addons:disabled"), url);
  }

  void setAddonEnabled(String url, boolean enabled) {
    JSONArray old = array("addons:disabled"), updated = new JSONArray();
    for (int i = 0; i < old.length(); i++)
      if (!url.equals(old.optString(i))) updated.put(old.optString(i));
    if (!enabled) updated.put(url);
    save("addons:disabled", updated);
    if (!enabled && url.equals(value("profile", ""))) selectProfile("");
  }

  void enableAllAddons() {
    save("addons:disabled", new JSONArray());
  }

  public String value(String key, String fallback) {
    return prefs.getString(key, fallback);
  }

  public void set(String key, String value) {
    prefs.edit().putString(key, value).apply();
  }

  public boolean flag(String key, boolean fallback) {
    return prefs.getBoolean(key, fallback);
  }

  public void set(String key, boolean value) {
    prefs.edit().putBoolean(key, value).apply();
  }

  public int number(String key, int fallback) {
    return prefs.getInt(key, fallback);
  }

  public void set(String key, int value) {
    prefs.edit().putInt(key, value).apply();
  }

  String engineMode() {
    return value("engineMode", defaultEngineMode());
  }

  String defaultEngineMode() {
    if (android.os.Build.VERSION.SDK_INT < 28) return "external";
    String endpoint = value("engine", PlaybackRoutes.LOCAL_SERVER);
    return PlaybackRoutes.LOCAL_SERVER.equals(endpoint) || "http://localhost:11470".equals(endpoint)
        ? "embedded" : "external";
  }

  public String playerMode() {
    return value("player", external() ? "chooser" : "internal");
  }

  public int jumpMs() {
    return number("jump", 10) * 1000;
  }

  public JSONArray array(String key) {
    try {
      return new JSONArray(prefs.getString(key, "[]"));
    } catch (Exception e) {
      return new JSONArray();
    }
  }

  public void save(String key, JSONArray value) {
    prefs.edit().putString(key, value.toString()).apply();
  }

  public boolean has(String key, String id) {
    JSONArray a = array(key);
    for (int i = 0; i < a.length(); i++)
      if (id.equals(a.optJSONObject(i) == null ? "" : a.optJSONObject(i).optString("id")))
        return true;
    return false;
  }

  public void toggle(JSONObject meta) {
    String id = meta.optString("id");
    if (has("favorites", id)) remove("favorites", id);
    else put("favorites", meta);
  }

  public void put(String key, JSONObject value) {
    JSONArray old = array(key), a = new JSONArray();
    a.put(value);
    for (int i = 0; i < old.length() && a.length() < 200; i++) {
      JSONObject o = old.optJSONObject(i);
      if (o != null && !o.optString("id").equals(value.optString("id"))) a.put(o);
    }
    save(key, a);
  }

  public void remove(String key, String id) {
    JSONArray old = array(key), a = new JSONArray();
    for (int i = 0; i < old.length(); i++) {
      JSONObject o = old.optJSONObject(i);
      if (o != null && !id.equals(o.optString("id"))) a.put(o);
    }
    save(key, a);
  }

  public int position(String id) {
    return prefs.getInt("pos:" + id, 0);
  }

  public void progress(String id, int position) {
    prefs.edit().putInt("pos:" + id, Math.max(0, position)).apply();
  }

  public void clearHistory() {
    android.content.SharedPreferences.Editor e = prefs.edit().remove("history");
    for (String k : prefs.getAll().keySet()) if (k.startsWith("pos:") || k.startsWith("watched:")) e.remove(k);
    e.apply();
  }

  public void playerExternal(boolean b) {
    prefs.edit().putBoolean("external", b).apply();
  }

  public boolean external() {
    return prefs.getBoolean("external", false);
  }
}
