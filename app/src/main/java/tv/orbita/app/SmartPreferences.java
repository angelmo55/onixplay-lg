package tv.orbita.app;

import java.util.*;
import org.json.*;

/** Typed access to the same preferences used by Orbita's native player. */
final class SmartPreferences {
  private static final String[] FLAGS = {"blurEpisodes","posterNames","stats","clock","preferredOnly","diagnostics","subAuto","subBold","autoplay","matchRate","cinemeta"};
  private static final boolean[] BOOL_DEFAULTS = {false,true,true,false,false,false,true,false,true,false,true};
  private static final String[] NUMBERS = {"subSize","subHeight","jump","nextNotice"};
  private static final int[][] RANGES = {{100,50,200},{5,0,40},{10,5,60},{35,5,90}};
  private static final String[] STRINGS = {"lang","theme","subPrimary","subSecondary","subText","subBg","subEdge","audioPrimary","audioSecondary","player","engineMode","torrentBufferMiB","torrentProfile","engine"};
  private static final String[] DEFAULTS = {"es","orbit","","","white","transparent","black","","","internal","embedded","auto","standard",PlaybackRoutes.LOCAL_SERVER};
  private static final String[][] OPTIONS = {
    {"es","pt","en"},{"orbit","violet","night"},
    {"","pt","en","es","fr","de","it","ja","ko"},{"","pt","en","es","fr","de","it","ja","ko"},
    {"white","black","yellow","cyan"},{"white","black","yellow","cyan","transparent"},{"white","black","yellow","cyan","transparent"},
    {"","pt","en","es","fr","de","it","ja","ko"},{"","pt","en","es","fr","de","it","ja","ko"},
    {"internal","vlc","chooser"},{"embedded","external"},{"auto","10","32","64"},{"standard","smooth","fast","ultra"},{}
  };
  static JSONObject read(Store store) throws JSONException {
    JSONObject result = new JSONObject();
    for (int i=0;i<FLAGS.length;i++) result.put(FLAGS[i],store.flag(FLAGS[i],BOOL_DEFAULTS[i]));
    for (int i=0;i<NUMBERS.length;i++) result.put(NUMBERS[i],store.number(NUMBERS[i],RANGES[i][0]));
    for (int i=0;i<STRINGS.length;i++) result.put(STRINGS[i],store.value(STRINGS[i],DEFAULTS[i]));
    return result.put("lastFailure",store.value("lastFailure",""));
  }
  static JSONObject write(Store store, JSONObject updates) throws Exception {
    for (int i=0;i<FLAGS.length;i++) if(updates.has(FLAGS[i])) {
      Object value=updates.get(FLAGS[i]); if(!(value instanceof Boolean))throw new IllegalArgumentException("Boolean required");
      store.set(FLAGS[i],(Boolean)value);
      if("diagnostics".equals(FLAGS[i]) && !((Boolean)value))store.set("lastFailure", "");
    }
    for (int i=0;i<NUMBERS.length;i++) if(updates.has(NUMBERS[i])) {
      int value=updates.getInt(NUMBERS[i]); if(value<RANGES[i][1]||value>RANGES[i][2])throw new IllegalArgumentException("Out of range");
      store.set(NUMBERS[i],value);
    }
    for (int i=0;i<STRINGS.length;i++) if(updates.has(STRINGS[i])) {
      String value=updates.getString(STRINGS[i]);
      if("engine".equals(STRINGS[i])) value=PlaybackRoutes.server(value);
      else if(!Arrays.asList(OPTIONS[i]).contains(value))throw new IllegalArgumentException("Invalid option");
      store.set(STRINGS[i],value);
    }
    if(!store.flag("diagnostics",false))store.set("lastFailure","");
    return read(store);
  }
}
