package tv.orbita.app;

import org.json.JSONArray;
import org.json.JSONObject;

final class AddonDirectory {
  static final String YOUTUBE = "https://fonte.example.invalid/manifest.json";
  static final String WATCHHUB = "https://fonte.example.invalid/manifest.json";
  static final String SUBTITLES = "https://fonte.example.invalid/manifest.json";
  static final String FENIX_CONFIG = "https://fonte.example.invalid/";
  static final String STREAM_CINEMA_CONFIG = "https://fonte.example.invalid/stremio/configure";
  static final String[] BUILT_INS = {YOUTUBE, WATCHHUB, SUBTITLES};
  static final String TRAKT_CONFIG = "https://fonte.example.invalid/configure/";

  enum Provider {
    MEDIAFUSION("MediaFusion", "https://fonte.example.invalid/app/configure",
        "https://fonte.example.invalid/manifest.json",
        "mediafusionfortheweebs.midnightignite.me", "mediafusion.elfhosted.com"),
    COMET("Comet", "https://fonte.example.invalid/configure",
        "https://fonte.example.invalid/manifest.json",
        "cometfortheweebs.midnightignite.me", "comet.elfhosted.com", "comet.feels.legal", "comet.forthewizards.uk"),
    AIOSTREAMS("AIOStreams", "https://fonte.example.invalid/stremio/configure", "",
        "aiostreams.elfhosted.com", "aiostreams.fortheweak.cloud", "aiostreams-nightly.fortheweak.cloud");

    final String label, configuration, starter;
    private final String[] hosts;

    Provider(String label, String configuration, String starter, String... hosts) {
      this.label = label;
      this.configuration = configuration;
      this.starter = starter;
      this.hosts = hosts;
    }

    boolean matches(String url) {
      String host = host(url);
      for (String supported : hosts) if (supported.equalsIgnoreCase(host)) return true;
      return false;
    }

    boolean identifies(JSONObject manifest) {
      String id = manifest.optString("id").toLowerCase(java.util.Locale.ROOT);
      String expected = label.toLowerCase(java.util.Locale.ROOT);
      return id.equals(expected) || id.startsWith(expected + ".") || id.contains("." + expected)
          || manifest.optString("name").toLowerCase(java.util.Locale.ROOT).startsWith(expected);
    }

    boolean ready(String url, JSONObject manifest) {
      if (this == COMET && "https://fonte.example.invalid/manifest.json".equalsIgnoreCase(url)) return false;
      JSONObject hints = manifest.optJSONObject("behaviorHints");
      if (hints != null && hints.optBoolean("configurationRequired")) return false;
      JSONArray resources = manifest.optJSONArray("resources");
      for (int i = 0; resources != null && i < resources.length(); i++) {
        JSONObject resource = resources.optJSONObject(i);
        if ("stream".equals(resource == null ? resources.optString(i) : resource.optString("name"))) return true;
      }
      return false;
    }
  }

  private static String host(String url) {
    try { return new java.net.URI(url).getHost(); }
    catch (java.net.URISyntaxException invalid) { return null; }
  }

  static boolean isFenix(String url) {
    return "fenixflix.fenixhub.online".equalsIgnoreCase(host(url));
  }

  static String youtubeUrl(String id) {
    String video = youtubeId(id);
    if (!video.isEmpty()) return "https://fonte.example.invalid/watch?v=" + video;
    if (id.matches("yt_id:UC[A-Za-z0-9_-]{22}"))
      return "https://fonte.example.invalid/channel/" + id.substring(6);
    return "";
  }

  static boolean supplemental(String url) {
    return SUBTITLES.equals(url);
  }

  static boolean hasCatalog(String url) {
    return !supplemental(url) && !WATCHHUB.equals(url)
        && !Provider.MEDIAFUSION.starter.equals(url) && !Provider.COMET.starter.equals(url);
  }

  static boolean hasStreams(String url) {
    return !supplemental(url) && !YOUTUBE.equals(url);
  }

  static String youtubeId(String id) {
    if (id == null || !id.startsWith("yt_id:")) return "";
    String video = id.substring(id.lastIndexOf(':') + 1);
    return video.matches("[A-Za-z0-9_-]{11}") ? video : "";
  }
}
