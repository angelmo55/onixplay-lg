package tv.orbita.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.json.*;

final class SaimoRegression {
  private static int count;

  private static void check(String description, boolean ok) {
    if (!ok) throw new AssertionError(description);
    count++;
    System.out.println("OK · " + description);
  }

  static int run(String[] args) throws Exception {
    String main = "\ufeffcanal: Canal Órbita HD\r\ncategoria: Noticias\nfonte: https://media.example/live.m3u8\n"
        + "referer: https://channel.example/\nagente: Test Player\nfonte: https://media.example/protected.mpd\nchave: test";
    String m3u = "#EXTM3U\n#EXTINF:-1 group-title=\"Noticias, 24h\" tvg-logo=\"https://media.example/logo.png\", Canal Orbita\n"
        + "https://backup.example/live.m3u8\n";
    List<JSONObject> live = SaimoCatalog.channels(main, m3u);
    check("Fuse a named IPTV channel with the M3U backup", live.size() == 1);
    JSONArray streams = live.get(0).getJSONArray("streams");
    check("Keep two ordered HTTP sources and skip the protected test stream", streams.length() == 2
        && streams.getJSONObject(1).getString("url").contains("backup.example"));
    check("Carry the per-channel Referer and User-Agent", "Test Player".equals(
        PlaybackRoutes.requestHeaders(streams.getJSONObject(0)).getString("User-Agent"))
        && PlaybackRoutes.requestHeaders(streams.getJSONObject(0)).has("Referer"));
    check("Use the fallback logo when the main catalog omits it",
        live.get(0).getString("logo").endsWith("/logo.png"));
    List<JSONObject> complete = SaimoCatalog.channels(main + "\ncanal: Canal sin enlace\ncategoria: Noticias\n"
        + "canal: Canal protegido\nfonte: https://media.example/protected.mpd\nchave: test",m3u);
    check("Keep catalog records without a published source", complete.size()==3);
    check("Keep unavailable channels visible without fabricating playable links",
        complete.get(1).getJSONArray("streams").length()==0 && complete.get(2).getJSONArray("streams").length()==0);

    Map<String, String> files = new HashMap<>();
    files.put("indice.txt", "base: 3 https://media.example/library/\nA\t1\t1");
    files.put("filmes-A.txt", "A Via (2020)\tdub=3:1,https://backup.example/film.mp4\tleg=3:2.mkv");
    files.put("series-A.txt", "Água\t2024\t2\t2");
    files.put("series-A-2.txt", "@Água\t2024\n1\t1\tdub\t3:10\n1\t1\tleg\t3:11\n2\t1\tdub\t3:12.mp4?test=1");
    files.put("busca.txt", "A Via (2020)\tf\tA\nÁgua\ts\tA\t2024");
    files.put("fichas.txt", "capa: https://image.example/w342\nf\tA Via (2020)\t1\t/a.jpg\tAção");
    files.put("destaques.txt", "capa: https://image.example/w342\nf\tA Via (2020)\tA\t2020\t/a.jpg");
    SaimoCatalog catalog = new SaimoCatalog((url, limit) -> {
      String item = files.get(url.substring(url.lastIndexOf('/') + 1));
      if (item == null) throw new java.io.IOException("unknown fixture");
      return item;
    });
    JSONObject film = catalog.browse("movie", "A").get(0);
    check("Resolve a movie with dubbed, subtitled and backup streams",
        catalog.resolve(film).getJSONArray("streams").length() == 3);
    JSONObject show = catalog.search("agua", null).get(0);
    JSONArray episodes = catalog.resolve(show).getJSONArray("videos");
    check("Find accented titles and locate series chunks through search", "Água".equals(show.getString("name")));
    check("Keep seasons and merge language variants for one episode",
        episodes.length() == 2 && episodes.getJSONObject(0).getJSONArray("streams").length() == 2
            && episodes.getJSONObject(1).getInt("season") == 2);
    check("Append the extension before query parameters",
        "https://media.example/library/id.mp4?test=1".equals(SaimoCatalog.mediaUrl("3:id?test=1",
            SaimoCatalog.bases(files.get("indice.txt")))));
    catalog.populateArtwork(Collections.singletonList(film));
    check("Load Saimo poster paths and genres", film.getString("poster").endsWith("/a.jpg")
        && film.getJSONArray("genres").length() == 1);
    check("Retain TMDB identity for matching localized synopses", "1".equals(film.optString("_tmdbId")));
    check("Resolve a featured movie against its source listing",
        catalog.resolve(catalog.highlights().get(0)).getJSONArray("streams").length() == 3);

    String xml = "<?xml version=\"1.0\"?><tv><channel id=\"station\"><display-name>Canal Órbita</display-name></channel>"
        + "<programme channel=\"station\" start=\"20261117110000 +0000\" stop=\"20261117120000 +0000\">"
        + "<title>Noticias</title></programme></tv>";
    check("Match XMLTV by channel name and read the current schedule",
        SaimoGuide.programmes(xml, "Canal Orbita HD", java.time.Instant.parse("2026-11-17T11:30:00Z").toEpochMilli())
            .get(0).title.equals("Noticias"));

    if (args.length > 0) verifySnapshot(Paths.get(args[0]));
    return count;
  }

  private static void verifySnapshot(Path data) throws Exception {
    SaimoCatalog snapshot = new SaimoCatalog((url, limit) -> {
      String path = url.substring(url.indexOf(".dev/") + 5).replace('/', '_');
      return new String(Files.readAllBytes(data.resolve(path)), StandardCharsets.UTF_8);
    });
    List<JSONObject> live = snapshot.live("", false);
    check("Parse the public Saimo snapshot with channel backups", live.size() >= 200
        && live.stream().anyMatch(channel -> channel.optJSONArray("streams").length() > 1));
    check("Parse the public Saimo radio snapshot", snapshot.live("", true).size() >= 20);
    JSONObject movie = snapshot.browse("movie", "A").get(0);
    check("Resolve a movie from the public snapshot", snapshot.resolve(movie).getJSONArray("streams").length() > 0);
    JSONObject series = snapshot.browse("series", "A").get(0);
    check("Resolve episodes from the public snapshot", snapshot.resolve(series).optJSONArray("videos").length() > 1);
    JSONObject fromSearch = snapshot.search(series.getString("name"), "series").stream()
        .filter(item -> item.optString("id").equals(series.optString("id"))).findFirst().orElseThrow(AssertionError::new);
    check("Open a series from public search", snapshot.resolve(fromSearch).optJSONArray("videos").length() > 1);
    List<JSONObject> anime = snapshot.browse("anime", "T");
    check("Open an anime from the separate public snapshot", anime.size() > 5
        && snapshot.resolve(anime.get(0)).optJSONArray("videos").length() > 0);
    List<JSONObject> doramas = snapshot.browse("dorama", "D");
    check("Open a dorama from the separate public snapshot", !doramas.isEmpty()
        && snapshot.resolve(doramas.get(0)).optJSONArray("videos").length() > 0);
    check("Read featured items from the public snapshot", !snapshot.highlights().isEmpty());
  }
}
