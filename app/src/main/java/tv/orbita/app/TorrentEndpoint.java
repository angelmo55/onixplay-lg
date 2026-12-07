package tv.orbita.app;

import java.net.URI;
import java.net.URLEncoder;
import java.util.List;
import java.util.Locale;

/** URI assembly for a user-configured Stremio-compatible streaming engine. */
final class TorrentEndpoint {
  private TorrentEndpoint() {}

  static String normalize(String value) throws Exception {
    URI uri = new URI(value.trim());
    String scheme = uri.getScheme();
    if ((!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))
        || uri.getHost() == null || uri.getUserInfo() != null
        || uri.getRawQuery() != null || uri.getRawFragment() != null) {
      throw new IllegalArgumentException("HTTP(S) origin required");
    }
    return uri.toASCIIString().replaceAll("/+$", "");
  }

  static String video(String origin, String hash, int index, List<String> trackers) {
    if (!hash.matches("(?i)[a-f0-9]{40}") || index < -1) return "";
    StringBuilder route = new StringBuilder(origin)
        .append('/').append(hash.toLowerCase(Locale.ROOT)).append('/').append(index);
    boolean first = true;
    for (String tracker : trackers) {
      if (tracker.isEmpty()) continue;
      route.append(first ? '?' : '&').append("tr=").append(encode(tracker));
      first = false;
    }
    return route.toString();
  }

  static String encode(String value) {
    try {
      return URLEncoder.encode(value, "UTF-8").replace("+", "%20");
    } catch (java.io.UnsupportedEncodingException impossible) {
      throw new AssertionError(impossible);
    }
  }

  static int timeoutMillis(String profile) {
    switch (profile) {
      case "smooth": return 90000;
      case "fast": return 40000;
      case "ultra": return 25000;
      default: return 60000;
    }
  }
}
