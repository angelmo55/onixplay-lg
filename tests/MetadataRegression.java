package tv.orbita.app;

import org.json.JSONArray;
import org.json.JSONObject;

final class MetadataRegression {
  static int run() throws Exception {
    JSONObject provider = new JSONObject("{\"id\":\"brand:3\",\"type\":\"series\",\"name\":\"Provider title\",\"imdb_id\":\"tt1234567\",\"_addon\":\"original\"}");
    JSONObject partial = new JSONObject("{\"id\":\"brand:3\",\"poster\":\"https://example.test/poster.jpg\",\"videos\":[]}");
    JSONObject fallback = new JSONObject("{\"id\":\"tt1234567\",\"type\":\"series\",\"name\":\"Fallback title\",\"videos\":[{\"id\":\"tt1234567:1:4\",\"title\":\"Fourth\"},{\"id\":\"tt1234567:2:1\",\"title\":\"Next season\"}]}");
    EpisodeData.merge(provider, partial, true);
    check(EpisodeData.videos(provider).length() == 0, "partial metadata still needs a fallback");
    EpisodeData.merge(provider, fallback, false);
    JSONArray episodes = EpisodeData.videos(provider);
    check(episodes.length() == 2, "apply episodes from fallback");
    check(episodes.getJSONObject(0).getInt("episode") == 4, "read episode number from video ID");
    check(episodes.getJSONObject(1).getInt("season") == 2, "read season number from video ID");
    check(provider.getString("id").equals("brand:3") && provider.getString("_addon").equals("original"),
        "retain original title and provider identity");
    check(provider.getString("name").equals("Provider title"), "retain the provider's localized title");

    JSONObject alternative = new JSONObject(
        "{\"id\":\"brand:3\",\"type\":\"series\",\"imdbId\":\"tt1234567\",\"episodes\":[{\"id\":\"opaque\",\"season\":2,\"episode\":1}]}");
    check(EpisodeData.videos(alternative).length() == 1, "accept episodes arrays");
    alternative.put("videos", EpisodeData.videos(alternative));
    check("tt1234567:2:1".equals(EpisodeData.imdbVideo(alternative, "opaque")), "map a provider episode to its IMDb alias");
    EpisodeData.merge(alternative, fallback, false);
    check(EpisodeData.videos(alternative).length() == 2, "deduplicate matching season and episode");
    check(EpisodeData.videos(alternative).getJSONObject(0).getString("id").equals("opaque"),
        "retain the original provider video ID");
    JSONObject placeholder = new JSONObject("{\"id\":\"tt1234567\",\"type\":\"series\",\"videos\":[{\"id\":\"tt1234567\"}]}");
    check(EpisodeData.videos(placeholder).length() == 0, "do not mistake a series-level placeholder for an episode");

    JSONObject direct = new JSONObject("{\"url\":\" https://media.example.test/clip.mp4 \",\"infoHash\":\"0123456789012345678901234567890123456789\"}");
    check(PlaybackRoutes.kind(direct) == PlaybackRoutes.DIRECT, "prefer a valid direct source when both fields are present");
    JSONObject torrent = new JSONObject("{\"url\":null,\"infoHash\":\"0123456789012345678901234567890123456789\",\"fileIdx\":4}");
    check(PlaybackRoutes.kind(torrent) == PlaybackRoutes.TORRENT, "explicit null URL falls back to torrent");
    check(PlaybackRoutes.torrent("http://127.0.0.1:11470", torrent).endsWith("/4"), "keep the selected torrent file index");
    check(PlaybackRoutes.kind(new JSONObject("{\"url\":\"javascript:alert(1)\"}")) == PlaybackRoutes.UNSUPPORTED, "reject invalid playback URL");
    check(PlaybackRoutes.kind(new JSONObject("{\"externalUrl\":\"https://example.test/watch\"}")) == PlaybackRoutes.EXTERNAL,
        "route a web page separately from a direct video");
    torrent.put("sources", new JSONArray().put("tracker:udp://tracker.example.test:1234/announce")
        .put("https://example.test/announce").put("dht:0123").put("tracker:file:///tmp/untrusted"));
    String magnet = PlaybackRoutes.magnet(torrent);
    check(magnet.contains("&tr=udp%3A%2F%2Ftracker.example.test%3A1234%2Fannounce")
        && magnet.contains("&tr=https%3A%2F%2Fexample.test%2Fannounce"),
        "Convert tracker-prefixed and bare tracker URLs to valid magnet arguments");
    check(!magnet.contains("dht%3A") && !magnet.contains("file%3A"), "Reject unsupported tracker schemes");
    torrent.put("_profile", "first");
    JSONObject other = new JSONObject(torrent.toString()).put("_profile", "second")
        .put("sources", new JSONArray().put("tracker:https://two.example.test/announce"));
    JSONObject differentFile = new JSONObject(other.toString()).put("fileIdx", 5);
    java.util.List<JSONObject> merged = PlaybackRoutes.combineSources(
        java.util.Arrays.asList(torrent, other, differentFile));
    check(merged.size() == 2 && merged.get(1).optInt("fileIdx") == 5,
        "Combine matching torrents and keep distinct file indices");
    String combinedMagnet = PlaybackRoutes.magnet(merged.get(0));
    check(combinedMagnet.contains("tracker.example.test") && combinedMagnet.contains("two.example.test"),
        "Reuse trackers from both contributing add-ons");
    check("second".equals(merged.get(0).getJSONArray("_contributors").optString(0)),
        "Record where the extra torrent source came from");
    check(torrent.optJSONArray("_contributors") == null,
        "Leave the underlying provider response unmodified");
    return 22;
  }

  private static void check(boolean result, String name) {
    if (!result) throw new AssertionError(name);
    System.out.println("OK · " + name);
  }
}
