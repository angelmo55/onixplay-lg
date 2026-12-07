package tv.orbita.app;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class EpisodeData {
  private static final Pattern IMDB = Pattern.compile("tt[0-9]{5,12}");
  private static final Pattern NUMBERED_ID = Pattern.compile("^(.+):([0-9]+):([0-9]+)$");

  private EpisodeData() {}

  static boolean isSeries(String type) {
    return "series".equals(type) || "anime".equals(type);
  }

  static String imdb(JSONObject meta) {
    for (String key : new String[] {"id", "imdb_id", "imdbId", "imdbID", "imdb"}) {
      String value = meta.optString(key);
      if (IMDB.matcher(value).matches()) return value;
    }
    JSONArray links = meta.optJSONArray("links");
    for (int i = 0; links != null && i < links.length(); i++) {
      JSONObject link = links.optJSONObject(i);
      if (link == null || !"imdb".equalsIgnoreCase(link.optString("category"))) continue;
      Matcher match = IMDB.matcher(link.optString("url"));
      if (match.find()) return match.group();
    }
    return "";
  }

  static String imdbVideo(JSONObject meta, String id) {
    String imdb = imdb(meta);
    if (imdb.isEmpty()) return "";
    if (!isSeries(meta.optString("type"))) return imdb;
    JSONArray episodes = meta.optJSONArray("videos");
    for (int i = 0; episodes != null && i < episodes.length(); i++) {
      JSONObject episode = episodes.optJSONObject(i);
      if (episode == null || !id.equals(episode.optString("id"))) continue;
      int season = episode.optInt("season", -1), number = episode.optInt("episode", -1);
      if (season >= 0 && number >= 0) return imdb + ":" + season + ":" + number;
    }
    Matcher parts = NUMBERED_ID.matcher(id);
    return parts.matches() ? imdb + ":" + parts.group(2) + ":" + parts.group(3) : "";
  }

  static JSONArray videos(JSONObject meta) throws JSONException {
    JSONArray primary = meta.optJSONArray("videos");
    JSONArray values = primary != null && primary.length() > 0 ? primary : meta.optJSONArray("episodes");
    JSONArray episodes = combine(new JSONArray(), values);
    if (!isSeries(meta.optString("type"))) return episodes;
    JSONArray playable = new JSONArray();
    for (int i = 0; i < episodes.length(); i++) {
      JSONObject episode = episodes.getJSONObject(i);
      if (!meta.optString("id").equals(episode.optString("id")) || episode.has("episode"))
        playable.put(episode);
    }
    return playable;
  }

  static void merge(JSONObject destination, JSONObject incoming, boolean preferIncoming)
      throws JSONException {
    JSONArray original = videos(destination), subsequent = videos(incoming);
    Iterator<String> keys = incoming.keys();
    while (keys.hasNext()) {
      String key = keys.next();
      if ("id".equals(key) || "type".equals(key) || "videos".equals(key) || "episodes".equals(key)
          || key.startsWith("_") || incoming.isNull(key) || incoming.optString(key).isEmpty()) continue;
      if (preferIncoming || destination.isNull(key) || destination.optString(key).isEmpty())
        destination.put(key, incoming.get(key));
    }
    JSONArray merged = combine(original, subsequent);
    if (merged.length() > 0) destination.put("videos", merged);
  }

  private static JSONArray combine(JSONArray first, JSONArray second) throws JSONException {
    Map<String, JSONObject> episodes = new LinkedHashMap<>();
    for (JSONArray source : new JSONArray[] {first, second}) {
      for (int i = 0; source != null && i < source.length(); i++) {
        JSONObject episode = source.optJSONObject(i);
        if (episode == null || episode.isNull("id") || episode.optString("id").isEmpty()) continue;
        JSONObject copy = new JSONObject(episode.toString());
        String id = copy.optString("id");
        Matcher parts = NUMBERED_ID.matcher(id);
        if (parts.matches() && parts.group(2).length() < 8 && parts.group(3).length() < 8) {
          if (copy.optInt("season", -1) < 0) copy.put("season", Integer.parseInt(parts.group(2)));
          if (copy.optInt("episode", -1) < 0) copy.put("episode", Integer.parseInt(parts.group(3)));
        }
        int season = copy.optInt("season", -1), number = copy.optInt("episode", -1);
        String key = season >= 0 && number >= 0 ? season + ":" + number : id;
        JSONObject existing = episodes.get(key);
        if (existing == null) {
          episodes.put(key, copy);
        } else {
          Iterator<String> fields = copy.keys();
          while (fields.hasNext()) {
            String field = fields.next();
            if (!"id".equals(field) && (existing.isNull(field) || existing.optString(field).isEmpty()))
              existing.put(field, copy.get(field));
          }
        }
      }
    }
    return new JSONArray(episodes.values());
  }
}
