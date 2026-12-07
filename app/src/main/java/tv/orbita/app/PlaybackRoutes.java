package tv.orbita.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class PlaybackRoutes {
  static final String LOCAL_SERVER = "http://127.0.0.1:11470";
  static final String VLC = "org.videolan.vlc";
  static final int DIRECT = 0, TORRENT = 1, EXTERNAL = 2, UNSUPPORTED = 3;

  static int kind(JSONObject source) {
    if (isWeb(text(source, "url"))) return DIRECT;
    if (text(source, "infoHash").matches("(?i)[a-f0-9]{40}")) return TORRENT;
    if (!externalUrl(source).isEmpty()) return EXTERNAL;
    return UNSUPPORTED;
  }

  static int compareSources(JSONObject first, JSONObject second) {
    int firstKind = kind(first), secondKind = kind(second);
    if (firstKind != secondKind) return Integer.compare(firstKind, secondKind);
    return firstKind == TORRENT ? Integer.compare(seeders(second), seeders(first)) : 0;
  }

  private static final java.util.regex.Pattern SEEDERS =
      java.util.regex.Pattern.compile("👤[\\s:]*(\\d{1,9})");

  private static int seeders(JSONObject source) {
    int count = source.optInt("seeders", -1);
    if (count >= 0) return count;
    java.util.regex.Matcher label = SEEDERS.matcher(text(source, "title") + " " + text(source, "description"));
    return label.find() ? Integer.parseInt(label.group(1)) : -1;
  }

  static String key(JSONObject source) {
    switch (kind(source)) {
      case DIRECT: return text(source, "url") + "|" + requestHeaders(source);
      case TORRENT: return text(source, "infoHash").toLowerCase(Locale.ROOT) + "/" + source.optInt("fileIdx", -1);
      default: return externalUrl(source);
    }
  }

  static String combinationKey(JSONObject source) {
    int kind = kind(source);
    return kind + "|" + (kind == TORRENT ? "" : text(source, "_profile") + "|") + key(source);
  }

  static List<JSONObject> combineSources(List<JSONObject> sources) {
    Map<String, JSONObject> results = new LinkedHashMap<>();
    for (JSONObject source : sources) {
      int kind = kind(source);
      if (kind == UNSUPPORTED) continue;
      String profile = text(source, "_profile");
      String key = combinationKey(source);
      JSONObject first = results.get(key);
      if (first == null) {
        results.put(key, source);
        continue;
      }
      if (kind != TORRENT) continue;
      try {
        JSONObject merged = new JSONObject(first.toString());
        Set<String> combined = new LinkedHashSet<>(trackers(first));
        combined.addAll(trackers(source));
        merged.put("sources", new JSONArray(combined));
        merged.remove("announce");
        JSONArray contributors = merged.optJSONArray("_contributors");
        if (contributors == null) contributors = new JSONArray();
        if (!profile.isEmpty() && !profile.equals(text(first, "_profile"))
            && !Store.contains(contributors, profile)) contributors.put(profile);
        merged.put("_contributors", contributors);
        results.put(key, merged);
      } catch (JSONException ignored) {
        // Keep a playable copy even if an add-on sent invalid optional fields.
      }
    }
    return new ArrayList<>(results.values());
  }

  static String externalUrl(JSONObject source) {
    String webpage = text(source, "externalUrl"), youtubeId = text(source, "ytId");
    if (isWeb(webpage)) return webpage;
    return youtubeId.matches("[a-zA-Z0-9_-]{11}") ? "https://fonte.example.invalid/watch?v=" + youtubeId : "";
  }

  static String server(String value) throws Exception {
    return TorrentEndpoint.normalize(value);
  }

  static boolean isWeb(String url) {
    try {
      URI uri = new URI(url);
      return uri.getHost() != null && uri.getUserInfo() == null
          && ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()));
    } catch (Exception e) {
      return false;
    }
  }

  static String torrent(String base, JSONObject stream) {
    return TorrentEndpoint.video(base, text(stream, "infoHash"), stream.optInt("fileIdx", -1),
        trackers(stream));
  }

  static String magnet(JSONObject stream) {
    StringBuilder magnet = new StringBuilder("magnet:?xt=urn:btih:")
        .append(text(stream, "infoHash").toLowerCase(java.util.Locale.ROOT));
    for (String raw : trackers(stream)) {
      String tracker = raw.startsWith("tracker:") ? raw.substring(8) : raw;
      try {
        URI uri = new URI(tracker);
        String scheme = uri.getScheme();
        if (uri.getHost() != null && ("udp".equalsIgnoreCase(scheme)
            || "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
          magnet.append("&tr=").append(TorrentEndpoint.encode(tracker));
        }
      } catch (Exception ignored) { }
    }
    return magnet.toString();
  }

  private static ArrayList<String> trackers(JSONObject stream) {
    Set<String> unique = new LinkedHashSet<>();
    for (String field : new String[] {"sources", "announce"}) {
      JSONArray entries = stream.optJSONArray(field);
      for (int i = 0; entries != null && i < Math.min(entries.length(), 64); i++) {
        String value = entries.optString(i).trim();
        if (!value.isEmpty() && !entries.isNull(i)) unique.add(value);
      }
    }
    return new ArrayList<>(unique);
  }

  static String text(JSONObject object, String key) {
    return object.isNull(key) ? "" : object.optString(key).trim();
  }

  static JSONObject requestHeaders(JSONObject stream) {
    JSONObject hints = stream.optJSONObject("behaviorHints");
    JSONObject proxy = hints == null ? null : hints.optJSONObject("proxyHeaders");
    JSONObject headers = proxy == null ? null : proxy.optJSONObject("request");
    return headers == null ? new JSONObject() : headers;
  }

  static boolean hasVlc(Activity activity) {
    try {
      return activity.getPackageManager().getApplicationInfo(VLC, 0).enabled;
    } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
      return false;
    }
  }

  static boolean external(Activity activity, String url, String title, String mode, boolean webPage) {
    if (!isWeb(url)) return false;
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
    if (!webPage) intent.setDataAndType(Uri.parse(url), "video/*");
    if ("vlc".equals(mode) && !webPage) intent.setPackage(VLC);
    intent.putExtra("title", title);
    try {
      if (intent.getPackage() == null && !webPage) {
        if (intent.resolveActivity(activity.getPackageManager()) == null)
          throw new android.content.ActivityNotFoundException();
        activity.startActivity(Intent.createChooser(intent, I18n.get(activity, "Abrir externo")));
      } else activity.startActivity(intent);
      return true;
    } catch (android.content.ActivityNotFoundException missing) {
      if (intent.getPackage() != null) {
        intent.setPackage(null);
        new android.app.AlertDialog.Builder(activity)
            .setTitle(Ui.tr(activity, "VLC no está instalado", "VLC não está instalado", "VLC is not installed"))
            .setPositiveButton(Ui.tr(activity, "Elegir otro reproductor", "Escolher outro player", "Choose another player"),
                (dialog, which) -> external(activity, url, title, "chooser", webPage))
            .setNegativeButton(I18n.get(activity, "Cancelar"), null).show();
      } else {
        Ui.dialog(activity, "Sin reproductor compatible",
            "Instala un reproductor compatible para abrir esta fuente.");
      }
      return false;
    }
  }
}
