package tv.orbita.app;

import java.io.StringReader;
import java.text.SimpleDateFormat;
import java.util.*;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;

final class SaimoGuide {
  private SaimoGuide() { }

  static List<String> feedUrls(String config) {
    List<String> urls = new ArrayList<>();
    for (String row : config.split("\\r?\\n")) {
      String[] columns = row.split("\t", -1);
      if (columns.length < 2 || !Arrays.asList("feed", "pluto").contains(columns[0])) continue;
      String url = columns[columns.length - 1].trim();
      if (PlaybackRoutes.isWeb(url) && !urls.contains(url)) urls.add(url);
    }
    return urls;
  }

  static String channelAlias(String config, String channel) {
    String name = guideKey(channel);
    for (String row : config.split("\\r?\\n")) {
      String[] columns = row.split("\t", -1);
      if (columns.length >= 3 && "alias".equals(columns[0]) && guideKey(columns[1]).equals(name)) return columns[2];
    }
    return channel;
  }

  static String webGuide(String config, String channel) {
    String name = guideKey(channel), fallback = "";
    for (String row : config.split("\\r?\\n")) {
      String[] columns = row.split("\t", -1);
      if (columns.length < 3 || !guideKey(columns[1]).equals(name)) continue;
      if ("guiadetv".equals(columns[0]) && PlaybackRoutes.isWeb(columns[2])) return columns[2];
      if ("meuguia".equals(columns[0]) && columns[2].matches("[A-Za-z0-9_-]+"))
        fallback = "https://fonte.example.invalid/programacao/canal/" + columns[2];
    }
    return fallback;
  }

  private static String guideKey(String name) {
    return SaimoCatalog.searchKey(name).replaceAll("[^a-z0-9]", "").replaceFirst("(fhd|hd)$", "");
  }

  static final class Programme {
    final String title;
    final long start, end;

    Programme(String title, long start, long end) {
      this.title = title;
      this.start = start;
      this.end = end;
    }
  }

  static List<Programme> programmes(String input, String channel, long now) throws Exception {
    final class GuideHandler extends DefaultHandler {
      final Set<String> ids = new HashSet<>();
      final List<Programme> matches = new ArrayList<>();
      final SimpleDateFormat zoned = new SimpleDateFormat("yyyyMMddHHmmss Z", Locale.ROOT);
      final SimpleDateFormat utc = new SimpleDateFormat("yyyyMMddHHmmss", Locale.ROOT);
      final String match = guideKey(channel);
      String id;
      long start, stop;
      String reading = "";
      StringBuilder text;

      GuideHandler() {
        utc.setTimeZone(TimeZone.getTimeZone("UTC"));
        utc.setLenient(false);
        zoned.setLenient(false);
      }

      long parseDate(String value) {
        if (value == null || value.length() < 14) return -1;
        try {
          return value.length() >= 20 ? zoned.parse(value.substring(0, 20)).getTime()
              : utc.parse(value.substring(0, 14)).getTime();
        } catch (java.text.ParseException ignored) { return -1; }
      }

      @Override public void startElement(String uri, String local, String q, Attributes attributes) {
        if ("channel".equals(q)) {
          id = attributes.getValue("id");
          if (id != null && guideKey(id).equals(match)) ids.add(id);
        } else if ("programme".equals(q)) {
          if (ids.contains(attributes.getValue("channel"))) {
            start = parseDate(attributes.getValue("start"));
            stop = parseDate(attributes.getValue("stop"));
          } else start = -1;
        } else if (("display-name".equals(q) && id != null) || ("title".equals(q) && start >= 0)) {
          reading = q;
          text = new StringBuilder();
        }
      }

      @Override public void characters(char[] value, int first, int length) {
        if (text != null && text.length() < 1000) text.append(value, first, length);
      }

      @Override public void endElement(String uri, String local, String q) {
        if ("channel".equals(q)) id = null;
        if ("programme".equals(q)) start = -1;
        if (!reading.equals(q) || text == null) return;
        String value = text.toString().trim();
        text = null;
        reading = "";
        if ("display-name".equals(q) && id != null && guideKey(value).equals(match)) ids.add(id);
        if ("title".equals(q) && start >= 0 && !value.isEmpty() && stop > now
            && start < now + 86_400_000L && matches.size() < 180)
          matches.add(new Programme(value, start, stop));
      }
    }

    GuideHandler handler = new GuideHandler();
    SAXParserFactory factory = SAXParserFactory.newInstance();
    factory.setFeature("https://fonte.example.invalid/sax/features/external-general-entities", false);
    factory.setFeature("https://fonte.example.invalid/sax/features/external-parameter-entities", false);
    XMLReader reader = factory.newSAXParser().getXMLReader();
    reader.setEntityResolver((publicId, systemId) -> new InputSource(new StringReader("")));
    reader.setContentHandler(handler);
    reader.parse(new InputSource(new StringReader(input)));
    Collections.sort(handler.matches, Comparator.comparingLong(item -> item.start));
    return handler.matches;
  }
}
