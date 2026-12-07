package tv.orbita.app;

import java.util.Arrays;
import java.util.Collections;
import org.json.JSONObject;

public final class RegressionTests {
  private static int passed = 0;

  public static void main(String[] args) throws Exception {
    equal("Normalize local server", "http://127.0.0.1:11470", TorrentEndpoint.normalize(" http://127.0.0.1:11470/ "));
    equal("Keep reverse-proxy path", "https://demo.invalid/engine", TorrentEndpoint.normalize("https://demo.invalid/engine//"));
    for (String bad : Arrays.asList("file:///tmp/test", "ftp://demo.invalid", "https://fonte.example.invalid@demo.invalid",
        "https://demo.invalid/#test", "https://demo.invalid/?test=1", "http:/missing-host")) {
      boolean rejected = false;
      try { TorrentEndpoint.normalize(bad); } catch (Exception e) { rejected = true; }
      equal("Reject invalid server URL", true, rejected);
    }
    String engine = "http://127.0.0.1:11470";
    String lowerHash = "abcdef0123456789abcdef0123456789abcdef01";
    equal("Preserve explicit torrent file index", engine + "/" + lowerHash + "/3",
        TorrentEndpoint.video(engine, lowerHash.toUpperCase(java.util.Locale.ROOT), 3, Collections.emptyList()));
    equal("Use the largest file only when the index is absent", engine + "/" + lowerHash + "/-1",
        TorrentEndpoint.video(engine, lowerHash, -1, Collections.emptyList()));
    equal("Encode tracker query values",
        engine + "/" + lowerHash + "/0?tr=tracker%3Audp%3A%2F%2Fa.invalid%3A80&tr=https%3A%2F%2Fb.invalid%2Fx%3Fa%3D1%26b%3D2",
        TorrentEndpoint.video(engine, lowerHash, 0, Arrays.asList("tracker:udp://a.invalid:80", "", "https://b.invalid/x?a=1&b=2")));
    equal("Reject malformed torrent hash", "", TorrentEndpoint.video(engine, "bad/hash", 0, Collections.emptyList()));
    equal("Reject negative torrent index", "", TorrentEndpoint.video(engine, lowerHash, -2, Collections.emptyList()));
    equal("Default engine startup timeout", 60000, TorrentEndpoint.timeoutMillis("unknown"));
    equal("Smooth engine startup timeout", 90000, TorrentEndpoint.timeoutMillis("smooth"));
    equal("Fast engine startup timeout", 40000, TorrentEndpoint.timeoutMillis("fast"));
    equal("Ultra fast engine startup timeout", 25000, TorrentEndpoint.timeoutMillis("ultra"));
    SubtitleCues srt = SubtitleCues.parse("\ufeff1\r\n00:00:01,000 --> 00:00:02,000\r\n<i>Olá!</i>\r\n\r\n"
        + "2\r\n00:00:01,500 --> 00:00:02,500\r\n&lt;Segundo&gt;\r\n");
    equal("SRT starts at cue boundary", "Olá!", srt.at(1000));
    equal("Overlapping SRT cues", "Olá!\n<Segundo>", srt.at(1500));
    equal("SRT exclusive end", "<Segundo>", srt.at(2000));
    equal("SRT clears after the last cue", "", srt.at(2500));
    SubtitleCues vtt = SubtitleCues.parse("WEBVTT\n\nNOTE Ignore me\n\nitem\n00:02.500 --> 00:05.500 line:90%\nCaption text\n");
    equal("WebVTT accepts placement settings", "Caption text", vtt.at(4000));
    equal("Reject non-caption content", true, SubtitleCues.parse("<html>unavailable</html>").isEmpty());
    long mib = TorrentBufferPlan.MIB;
    TorrentBufferPlan standard = TorrentBufferPlan.create(200 * mib, 1000 * mib, "");
    equal("Retain the legacy 32 MiB preset", 32 * mib, standard.target());
    equal("Reserve the last 2 MiB for end-of-file metadata", 198 * mib, standard.tailStart);
    equal("Honor the 64 MiB configuration", 64 * mib,
        TorrentBufferPlan.create(200 * mib, 1000 * mib, "64").target());
    equal("Honor the 10 MiB configuration", 10 * mib,
        TorrentBufferPlan.create(200 * mib, 1000 * mib, "10").target());
    equal("Reduce the buffer when storage is limited", 12 * mib,
        TorrentBufferPlan.create(200 * mib, 116 * mib, "64").target());
    equal("Do not wait for more than the full file", 3 * mib,
        TorrentBufferPlan.create(3 * mib, 1000 * mib, "64").target());
    equal("Reject a large file when there is insufficient space", false,
        TorrentBufferPlan.create(200 * mib, 106 * mib, "32").canStart());
    TorrentBufferPlan automatic = TorrentBufferPlan.create(200 * mib, 1000 * mib, "auto");
    equal("Automatic requests 4 MiB of disk cache", 4 * mib, automatic.target());
    equal("Automatic prioritizes a 3 MiB prefix", 3 * mib, automatic.headEnd);
    equal("No early start before the initial prefix", false, automatic.ready(2 * mib, mib, 5000));
    equal("Wait briefly for end-of-file metadata", false, automatic.ready(3 * mib, 0, 2499));
    equal("Start after the prefix when the tail is slow", true, automatic.ready(3 * mib, 0, 2500));
    equal("Start immediately when both portions are present", true, automatic.ready(3 * mib, mib, 0));
    equal("Manual presets still require the whole buffer", false, standard.ready(standard.headEnd, 0, 5000));
    equal("Identify Fenix configured manifest", true,
        AddonDirectory.isFenix("https://fonte.example.invalid/options/manifest.json"));
    equal("Open the exact YouTube episode", "https://fonte.example.invalid/watch?v=Z3_1abc-def",
        AddonDirectory.youtubeUrl("yt_id:UCJFuJ_DUoYUqLUYcXyBqczQ:Z3_1abc-def"));
    equal("Open an official YouTube channel", "https://fonte.example.invalid/channel/UCJFuJ_DUoYUqLUYcXyBqczQ",
        AddonDirectory.youtubeUrl("yt_id:UCJFuJ_DUoYUqLUYcXyBqczQ"));
    org.json.JSONObject populated = new org.json.JSONObject().put("infoHash", lowerHash).put("title", "720p 👤 12");
    org.json.JSONObject sparse = new org.json.JSONObject().put("infoHash", lowerHash).put("seeders", 2);
    equal("Rank torrents using advertised seeds", true, PlaybackRoutes.compareSources(populated, sparse) < 0);
    equal("Keep subtitles outside playback source lookups", false, AddonDirectory.hasStreams(AddonDirectory.SUBTITLES));
    AddonDirectory.Provider mediaFusion = AddonDirectory.Provider.MEDIAFUSION;
    AddonDirectory.Provider comet = AddonDirectory.Provider.COMET;
    AddonDirectory.Provider aio = AddonDirectory.Provider.AIOSTREAMS;
    JSONObject mfManifest = new JSONObject().put("id", "stremio.addons.mediafusion|midnight")
        .put("resources", new org.json.JSONArray().put(new JSONObject().put("name", "stream")));
    JSONObject cometManifest = new JSONObject().put("id", "stremio.comet.fast")
        .put("resources", new org.json.JSONArray().put("stream"));
    JSONObject aioManifest = new JSONObject().put("id", "com.aiostreams.viren070")
        .put("resources", new org.json.JSONArray().put("stream"));
    equal("Identify MediaFusion with a hosted variant ID", true, mediaFusion.identifies(mfManifest));
    equal("MediaFusion starter exposes streams", true, mediaFusion.ready(mediaFusion.starter, mfManifest));
    equal("Comet starter exposes streams", true, comet.ready(comet.starter, cometManifest));
    equal("Skip catalog lookup for the stream-only Comet starter", false, AddonDirectory.hasCatalog(comet.starter));
    equal("Comet ElfHosted needs a configured URL", false,
        comet.ready("https://fonte.example.invalid/manifest.json", cometManifest));
    equal("Identify configured AIOStreams on its public host", true,
        aio.matches("https://fonte.example.invalid/stremio/user/token/manifest.json"));
    equal("Keep the AIOStreams public bootstrap out of the source list", false,
        aio.ready("https://fonte.example.invalid/stremio/manifest.json", new JSONObject(aioManifest.toString())
            .put("behaviorHints", new JSONObject().put("configurationRequired", true))));
    equal("Accept configured AIOStreams with a stream resource", true,
        aio.ready("https://fonte.example.invalid/stremio/user/token/manifest.json", aioManifest));
    equal("Reject an unrelated provider imported as AIOStreams", false, aio.identifies(cometManifest));
    passed += MetadataRegression.run();
    passed += SaimoRegression.run(args);
    System.out.println("TOTAL: " + passed + " checks passed");
  }

  private static void equal(String name, Object expected, Object actual) {
    if (!expected.equals(actual))
      throw new AssertionError(name + " expected [" + expected + "] got [" + actual + "]");
    System.out.println("OK · " + name);
    passed++;
  }
}
