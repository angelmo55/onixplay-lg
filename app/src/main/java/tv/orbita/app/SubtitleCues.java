package tv.orbita.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Timestamp parsing shared by external SRT and WebVTT text tracks. */
final class SubtitleCues {
  private static final String TIMESTAMP = "(?:[0-9]{1,3}:)?[0-9]{2}:[0-9]{2}[.,][0-9]{3}";
  private static final Pattern CUE = Pattern.compile("^(" + TIMESTAMP + ")\\s+-->\\s+("
      + TIMESTAMP + ")(?:\\s+.*)?$");
  private final List<Cue> cues;

  private SubtitleCues(List<Cue> cues) {
    this.cues = cues;
  }

  static SubtitleCues parse(String content) {
    List<Cue> cueList = new ArrayList<>();
    String clean = content.replace("\r\n", "\n").replace('\r', '\n').replace("\uFEFF", "");
    for (String block : clean.split("\n[ \\t]*\n+")) {
      String[] lines = block.split("\n");
      if (lines.length == 0 || lines[0].startsWith("NOTE") || lines[0].equals("STYLE")
          || lines[0].equals("REGION")) continue;
      for (int i = 0; i < lines.length - 1; i++) {
        Matcher matcher = CUE.matcher(lines[i].trim());
        if (!matcher.matches()) continue;
        int from = timestamp(matcher.group(1)), to = timestamp(matcher.group(2));
        if (to <= from) break;
        StringBuilder text = new StringBuilder();
        for (int j = i + 1; j < lines.length; j++) {
          if (j > i + 1) text.append('\n');
          text.append(lines[j].replaceAll("</?[a-zA-Z][^>]*>", ""));
        }
        cueList.add(new Cue(from, to, text.toString().replace("&lt;", "<").replace("&gt;", ">")
            .replace("&nbsp;", " ").replace("&amp;", "&")));
        break;
      }
    }
    Collections.sort(cueList, (a, b) -> Integer.compare(a.from, b.from));
    return new SubtitleCues(cueList);
  }

  boolean isEmpty() {
    return cues.isEmpty();
  }

  String at(int millis) {
    int low = 0, high = cues.size();
    while (low < high) {
      int middle = (low + high) / 2;
      if (cues.get(middle).from <= millis) low = middle + 1;
      else high = middle;
    }
    // Include a nearby overlapping cue when the source supplies dialogue and captions together.
    StringBuilder result = new StringBuilder();
    for (int i = Math.max(0, low - 16); i < low; i++) {
      Cue cue = cues.get(i);
      if (cue.to <= millis) continue;
      if (result.length() > 0) result.append('\n');
      result.append(cue.text);
    }
    return result.toString();
  }

  private static int timestamp(String value) {
    String[] fields = value.split("[:,.]");
    int millis = Integer.parseInt(fields[fields.length - 1]);
    int factor = 1000;
    for (int i = fields.length - 2; i >= 0; i--) {
      millis += Integer.parseInt(fields[i]) * factor;
      factor *= 60;
    }
    return millis;
  }

  private static final class Cue {
    final int from, to;
    final String text;

    Cue(int from, int to, String text) {
      this.from = from;
      this.to = to;
      this.text = text;
    }
  }
}
