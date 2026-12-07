package tv.orbita.app;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import org.json.*;

/** Interfaz nativa para mando a distancia, independiente de la aplicación de referencia. */
public class MainActivity extends Activity {
  private Store store;
  private LinearLayout root, body, nav;
  private ScrollView scroll;
  private ImageView featuredImage;
  private TextView featuredTitle, featuredInfo, featuredAction, detailAction, firstSeasonTab;
  private JSONObject featured;
  private int generation = 0;
  private String page = "Inicio";
  private JSONObject detail;
  int settingsTab;
  private String detailOrigin = "Inicio";
  private String exploreType;
  private String searchQuery;
  private String lastCard = "";
  private String nextVideo = "", nextTitle = "", binge = "";
  private JSONObject nextMeta;
  private int streamRequest;
  private Runnable lastSelection, saimoFallback;
  private final SaimoCatalog saimo = new SaimoCatalog((url, limit) -> new String(
      Api.bytes(url, limit, Collections.singletonMap("User-Agent", "Mozilla/5.0")), java.nio.charset.StandardCharsets.UTF_8));
  private String saimoType = "movie", saimoLetter = "A", saimoQuery = "", liveGroup = "", liveQuery = "";
  private boolean showRadios;
  private int saimoPage, livePage;
  private static final String LIVE_TAB = "TV en vivo";
  private static final String SAIMO_TAB = "Saimo";
  private static final int LIST_PAGE_SIZE = 25;

  private String tr(String es, String pt, String en) {
    return Ui.tr(this, es, pt, en);
  }
  private static final String CINEMETA = "https://fonte.example.invalid/manifest.json";
  private final android.util.LruCache<String, JSONObject> metadata = new android.util.LruCache<>(24);
  private final Map<String, JSONObject> manifests = new java.util.concurrent.ConcurrentHashMap<>();
  private final String[] tabs = {"Inicio", LIVE_TAB, SAIMO_TAB, "Explorar",
      "Biblioteca", "Complementos", "Calendario", "Ajustes"};

  private int d(float x) {
    return Ui.d(this, x);
  }

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    store = new Store(this);
    Ui.theme(store);
    Ui.fullscreen(this);
    if (b != null) {
      try {
        String s = b.getString("detail");
        if (s != null) detail = new JSONObject(s);
        detailOrigin = b.getString("origin", "Inicio");
        page = b.getString("page", "Inicio");
        settingsTab = b.getInt("settingsTab", 0);
        exploreType = b.getString("exploreType");
        searchQuery = b.getString("searchQuery");
        saimoType = b.getString("saimoType", "movie");
        saimoLetter = b.getString("saimoLetter", "A");
        saimoQuery = b.getString("saimoQuery", "");
        saimoPage = b.getInt("saimoPage", 0);
        nextVideo = b.getString("nextVideo", "");
        nextTitle = b.getString("nextTitle", "");
        binge = b.getString("binge", "");
        String next = b.getString("nextMeta");
        if (next != null) nextMeta = new JSONObject(next);
      } catch (Exception ignored) {
      }
    }
    if (detail != null) showDetail(detail);
    else if ("Explorar".equals(page) && searchQuery != null) search(searchQuery);
    else if ("Explorar".equals(page) && exploreType != null) filtered(exploreType);
    else show(page);
  }

  @Override
  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    if (detail != null) b.putString("detail", compact(detail).toString());
    b.putString("page", page);
    b.putString("origin", detailOrigin);
    b.putInt("settingsTab", settingsTab);
    b.putString("exploreType", exploreType);
    b.putString("searchQuery", searchQuery);
    b.putString("saimoType", saimoType);
    b.putString("saimoLetter", saimoLetter);
    b.putString("saimoQuery", saimoQuery);
    b.putInt("saimoPage", saimoPage);
    b.putString("nextVideo", nextVideo);
    b.putString("nextTitle", nextTitle);
    b.putString("binge", binge);
    if (nextMeta != null) b.putString("nextMeta", compact(nextMeta).toString());
  }

  @Override
  public void onWindowFocusChanged(boolean f) {
    super.onWindowFocusChanged(f);
    if (f) Ui.fullscreen(this);
  }

  private void shell(String selected) {
    generation++;
    page = selected;
    featured = null;
    featuredImage = null;
    root = Ui.row(this);
    root.setGravity(Gravity.TOP);
    root.setBackgroundColor(Ui.BG);
    setContentView(root);

    int railWidth = getResources().getConfiguration().screenWidthDp >= 760 ? 174 : 143;
    LinearLayout rail = Ui.column(this);
    rail.setPadding(d(12), d(18), d(11), d(14));
    rail.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
        new int[] {0xff241b2b, 0xff15101c, Ui.BG}));
    ScrollView navigation = new ScrollView(this);
    navigation.setFillViewport(true);
    navigation.setVerticalScrollBarEnabled(false);
    navigation.addView(rail);
    root.addView(navigation, new LinearLayout.LayoutParams(d(railWidth), -1));

    LinearLayout mark = Ui.row(this);
    Ui.Brand brand = new Ui.Brand(this);
    mark.addView(brand, new LinearLayout.LayoutParams(d(33), d(33)));
    Ui.space(mark, 8);
    LinearLayout wordmark = Ui.column(this);
    TextView name = Ui.title(this, "ÓRBITA", 18);
    name.setLetterSpacing(.14f);
    wordmark.addView(name);
    TextView pro = Ui.text(this, "TV PRO", 9, Ui.ACCENT);
    pro.setLetterSpacing(.22f);
    wordmark.addView(pro);
    mark.addView(wordmark);
    rail.addView(mark, new LinearLayout.LayoutParams(-1, d(42)));
    Ui.space(rail, 23);
    rail.addView(railButton("Buscar", 6, false, this::searchDialog));
    Ui.space(rail, 12);

    nav = Ui.column(this);
    String visibleTab = "Detalle".equals(selected) ? detailOrigin : selected;
    int[] icons = {0, 7, 1, 1, 2, 4, 3, 5};
    for (int i = 0; i < tabs.length; i++) {
      String tab = tabs[i];
      int icon = icons[i];
      TextView button = railButton(tab, icon, tab.equals(visibleTab), () -> {
        searchQuery = null;
        exploreType = null;
        lastCard = "";
        show(tab);
      });
      LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(-1, d(42));
      line.bottomMargin = d(4);
      button.setTag(tab);
      nav.addView(button, line);
    }
    rail.addView(nav);
    View stretch = new View(this);
    rail.addView(stretch, new LinearLayout.LayoutParams(1, 0, 1));
    TextView profile = Ui.text(this, activeProfileName(), 11, Ui.MUTED);
    profile.setMaxLines(2);
    profile.setPadding(d(8), d(15), d(7), 0);
    rail.addView(profile);

    View divider = new View(this);
    divider.setBackgroundColor(0xff35293a);
    root.addView(divider, new LinearLayout.LayoutParams(d(1), -1));
    scroll = new ScrollView(this);
    scroll.setClipToPadding(false);
    scroll.setFillViewport(true);
    scroll.setVerticalScrollBarEnabled(false);
    body = Ui.column(this);
    body.setPadding(d(20), d(18), d(21), d(30));
    scroll.addView(body, new ScrollView.LayoutParams(-1, -2));
    root.addView(scroll, new LinearLayout.LayoutParams(0, -1, 1));
  }

  private TextView railButton(String label, int icon, boolean selected, Runnable action) {
    TextView button = Ui.button(this, label, action);
    button.setMinimumHeight(d(42));
    button.setTextSize(13);
    button.setSingleLine();
    button.setPadding(d(9), d(4), d(5), d(4));
    button.setCompoundDrawablePadding(d(8));
    Ui.active(button, selected);
    applyRailIcon(button, icon, selected, false);
    button.setOnFocusChangeListener((view, focus) -> applyRailIcon(button, icon, selected, focus));
    return button;
  }

  private void applyRailIcon(TextView button, int icon, boolean selected, boolean focused) {
    int tint = focused ? Ui.BG : selected ? Ui.ACCENT : Ui.MUTED;
    button.setTextColor(focused ? Ui.BG : selected ? Ui.ACCENT : Ui.TEXT);
    button.setCompoundDrawables(new CinemaArtwork.Glyph(this, icon, tint), null, null, null);
  }

  private void show(String name) {
    detail = null;
    shell(name);
    switch (name) {
      case "Inicio":
        home();
        break;
      case "Explorar":
        explore();
        break;
      case LIVE_TAB:
        liveTv();
        break;
      case SAIMO_TAB:
        saimoVod();
        break;
      case "Biblioteca":
        library();
        break;
      case "Calendario":
        calendar();
        break;
      case "Complementos":
        addons();
        break;
      default:
        new TvSettings(this, store, body, () -> { Ui.theme(store); show("Ajustes"); }).show(settingsTab);
    }
    View selected = nav.findViewWithTag(name);
    (selected == null ? nav.getChildAt(0) : selected).requestFocus();
  }

  private void liveTv() {
    heading(LIVE_TAB, "Saimo");
    LinearLayout actions = Ui.row(this);
    addListAction(actions, tr("Canales", "Canais", "Channels"), () -> switchLive(false));
    addListAction(actions, tr("Radios", "Rádios", "Radio"), () -> switchLive(true));
    addListAction(actions, "Buscar", () -> enterSaimoText("Buscar", liveQuery, value -> {
      liveQuery = value;
      livePage = 0;
      show(LIVE_TAB);
    }));
    addListAction(actions, tr("Lista IPTV", "Lista IPTV", "IPTV playlist"), this::editLiveList);
    addListAction(actions, tr("Actualizar", "Atualizar", "Refresh"), () -> { saimo.refresh(); show(LIVE_TAB); });
    scrollRow(body, actions);
    Ui.space(body, 14);
    TextView status = Ui.text(this, tr("Cargando canales…", "Carregando canais…", "Loading channels…"), 14, Ui.MUTED);
    body.addView(status);
    int token = generation;
    String custom = store.value("saimoLiveList", "");
    boolean radio = showRadios;
    Api.async(() -> saimo.live(custom, radio), (all, error) -> {
      if (!current(token)) return;
      if (error != null) {
        status.setText(tr("La lista está temporalmente indisponible.", "A lista está temporariamente indisponível.",
            "The list is temporarily unavailable."));
        return;
      }
      body.removeView(status);
      renderLiveChannels(all);
    });
  }

  private void switchLive(boolean radio) {
    showRadios = radio;
    liveGroup = liveQuery = "";
    livePage = 0;
    show(LIVE_TAB);
  }

  private void editLiveList() {
    enterSaimoText(tr("Enlace de la lista IPTV", "Link da lista IPTV", "IPTV playlist URL"),
        store.value("saimoLiveList", ""), value -> {
          if (!value.isEmpty() && !PlaybackRoutes.isWeb(value)) {
            Ui.dialog(this, LIVE_TAB, tr("Introduce un enlace HTTP o HTTPS.", "Digite um link HTTP ou HTTPS.",
                "Enter an HTTP or HTTPS URL."));
            return;
          }
          store.set("saimoLiveList", value);
          switchLive(false);
        });
  }

  private void renderLiveChannels(List<JSONObject> channels) {
    SortedSet<String> categories = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    for (JSONObject channel : channels) categories.add(channel.optString("group"));
    LinearLayout filters = Ui.row(this);
    addListAction(filters, "Todos", () -> selectLiveGroup(""));
    for (String category : categories)
      if (!category.isEmpty()) addListAction(filters, category, () -> selectLiveGroup(category));
    if (categories.size() > 1) scrollRow(body, filters);
    List<JSONObject> filtered = new ArrayList<>();
    String query = SaimoCatalog.searchKey(liveQuery);
    for (JSONObject channel : channels) {
      if ((liveGroup.isEmpty() || liveGroup.equals(channel.optString("group")))
          && SaimoCatalog.searchKey(channel.optString("name")).contains(query)) filtered.add(channel);
    }
    if (filtered.isEmpty()) {
      notice(body, LIVE_TAB, tr("No hay resultados.", "Nenhum resultado.", "No results."));
      return;
    }
    LinearLayout list = Ui.column(this);
    body.addView(list);
    int from = startPage(livePage, filtered.size());
    for (int i = from; i < Math.min(from + LIST_PAGE_SIZE, filtered.size()); i++) {
      JSONObject channel = filtered.get(i);
      LinearLayout item = Ui.row(this);
      item.setGravity(Gravity.CENTER_VERTICAL);
      item.setPadding(d(12), d(6), d(10), d(6));
      item.setBackground(Ui.focus());
      item.setFocusable(true);
      item.setClickable(true);
      item.setContentDescription(channel.optString("name"));
      item.setOnClickListener(view -> playLive(channel));
      ImageView logo = new ImageView(this);
      logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
      item.addView(logo, new LinearLayout.LayoutParams(d(66), d(43)));
      Api.image(channel.optString("logo"), logo);
      Ui.space(item, 13);
      LinearLayout copy = Ui.column(this);
      copy.addView(cinemaTitle(channel.optString("name"), 17, 1));
      copy.addView(Ui.text(this, channel.optString("group"), 12, Ui.MUTED));
      item.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
      item.addView(Ui.text(this, "▶", 16, Ui.ACCENT));
      LinearLayout entry = Ui.row(this);
      entry.setGravity(Gravity.CENTER_VERTICAL);
      entry.addView(item, new LinearLayout.LayoutParams(0, -2, 1));
      if (!showRadios) {
        Ui.space(entry, 7);
        entry.addView(Ui.button(this, tr("Guía", "Guia", "Guide"), () -> showSaimoGuide(channel)));
      }
      LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
      size.bottomMargin = d(5);
      list.addView(entry, size);
    }
    pagination(from, filtered.size(), delta -> {
      livePage = from / LIST_PAGE_SIZE + delta;
      show(LIVE_TAB);
      focusListOnLoad = true;
    });
    if (focusListOnLoad && list.getChildCount() > 0)
      ((LinearLayout) list.getChildAt(0)).getChildAt(0).requestFocus();
    focusListOnLoad = false;
  }

  private boolean focusListOnLoad;

  private void selectLiveGroup(String category) {
    liveGroup = category;
    livePage = 0;
    show(LIVE_TAB);
    focusListOnLoad = true;
  }

  private void playLive(JSONObject channel) {
    String id = channel.optString("id"), title = channel.optString("name");
    List<JSONObject> options = saimoSources(channel, id);
    if (!options.isEmpty()) playSelection(channel, id, title, options, options.get(0));
  }

  private void showSaimoGuide(JSONObject channel) {
    String title = channel.optString("name");
    AlertDialog dialog = new AlertDialog.Builder(this).setTitle(title)
        .setMessage(tr("Cargando programación…", "Carregando programação…", "Loading schedule…"))
        .setNegativeButton(I18n.get(this, "Cancelar"), null)
        .setPositiveButton(tr("Abrir guía web", "Abrir guia na web", "Open web guide"), null)
        .show();
    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setVisibility(View.GONE);
    Api.async(() -> saimo.guide(title), (guide, failure) -> {
      if (!dialog.isShowing() || isFinishing() || isDestroyed()) return;
      StringBuilder text = new StringBuilder();
      if (guide != null) {
        java.text.DateFormat clock = android.text.format.DateFormat.getTimeFormat(this);
        long now = System.currentTimeMillis();
        for (SaimoGuide.Programme item : guide.programmes.subList(0, Math.min(6, guide.programmes.size()))) {
          if (text.length() > 0) text.append('\n');
          text.append(item.start <= now && now < item.end ? tr("Ahora", "Agora", "Now") : clock.format(new Date(item.start)));
          text.append("  ·  ").append(item.title);
        }
        if (!guide.website.isEmpty()) {
          TextView button = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
          button.setVisibility(View.VISIBLE);
          button.setOnClickListener(view -> { dialog.dismiss(); openWeb(guide.website, title); });
        }
      }
      dialog.setMessage(text.length() == 0
          ? tr("Programación no disponible.", "Programação indisponível.", "Schedule unavailable.") : text);
    });
  }

  private void saimoVod() {
    heading(SAIMO_TAB, tr("Películas y series", "Filmes e séries", "Movies and series"));
    LinearLayout actions = Ui.row(this);
    addListAction(actions, "Películas", () -> selectSaimoType("movie"));
    addListAction(actions, "Series", () -> selectSaimoType("series"));
    addListAction(actions, "Anime", () -> selectSaimoType("anime"));
    addListAction(actions, "Doramas", () -> selectSaimoType("dorama"));
    addListAction(actions, "Buscar", () -> enterSaimoText("Buscar", saimoQuery, value -> {
      saimoQuery = value;
      saimoPage = 0;
      show(SAIMO_TAB);
    }));
    scrollRow(body, actions);
    Ui.space(body, 10);
    LinearLayout letters = Ui.row(this);
    for (char letter : "ABCDEFGHIJKLMNOPQRSTUVWXYZ#".toCharArray()) {
      String key = String.valueOf(letter);
      TextView button = addListAction(letters, key, () -> {
        saimoQuery = "";
        saimoLetter = key;
        saimoPage = 0;
        show(SAIMO_TAB);
        focusListOnLoad = true;
      });
      Ui.active(button, saimoQuery.isEmpty() && key.equals(saimoLetter));
    }
    scrollRow(body, letters);
    Ui.space(body, 12);
    String type = saimoType, letter = saimoLetter, query = saimoQuery;
    if (!query.isEmpty()) body.addView(Ui.title(this, query, 16));
    if (query.isEmpty() && "movie".equals(type) && "A".equals(letter) && saimoPage == 0) {
      LinearLayout featuredSaimo = Ui.column(this);
      body.addView(featuredSaimo);
      int token = generation;
      Api.async(saimo::highlights, (items, error) -> {
        if (current(token) && error == null && !items.isEmpty()) {
          featuredSaimo.addView(cinemaTitle(tr("Destacados", "Destaques", "Featured"), 20, 1));
          saimoCards(featuredSaimo, items);
          Ui.space(featuredSaimo, 16);
        }
      });
    }
    TextView status = Ui.text(this, "Cargando información del proveedor…", 14, Ui.MUTED);
    body.addView(status);
    int token = generation, pageNumber = saimoPage;
    Api.async(() -> query.isEmpty() ? saimo.browse(type, letter) : saimo.search(query, null), (all, error) -> {
      if (!current(token)) return;
      if (error != null) {
        status.setText(tr("El catálogo está temporalmente indisponible.", "O catálogo está temporariamente indisponível.",
            "The catalog is temporarily unavailable."));
        return;
      }
      body.removeView(status);
      int from = startPage(pageNumber, all.size());
      List<JSONObject> subset = new ArrayList<>(all.subList(from, Math.min(all.size(), from + LIST_PAGE_SIZE)));
      if (subset.isEmpty()) {
        notice(body, SAIMO_TAB, tr("No hay resultados.", "Nenhum resultado.", "No results."));
        return;
      }
      // Render text first, then attach artwork without moving TV focus.
      LinearLayout cards = saimoCards(body, subset);
      if (focusListOnLoad && cards.getChildCount() > 0) cards.getChildAt(0).requestFocus();
      focusListOnLoad = false;
      pagination(from, all.size(), delta -> {
        saimoPage = from / LIST_PAGE_SIZE + delta;
        show(SAIMO_TAB);
        focusListOnLoad = true;
      });
      loadSaimoArtwork(subset, cards, token);
    });
  }

  private void selectSaimoType(String type) {
    saimoType = type;
    saimoLetter = "A";
    saimoQuery = "";
    saimoPage = 0;
    show(SAIMO_TAB);
    focusListOnLoad = true;
  }

  private void loadSaimoArtwork(List<JSONObject> items, LinearLayout cards, int token) {
    List<JSONObject> copy = new ArrayList<>();
    try {
      for (JSONObject item : items) copy.add(new JSONObject(item.toString()));
    } catch (JSONException ignored) { return; }
    Api.async(() -> { saimo.populateArtwork(copy); return copy; }, (result, error) -> {
      if (!current(token) || error != null) return;
      for (int i = 0; i < result.size(); i++) {
        JSONObject enhanced = result.get(i);
        JSONObject item = items.get(i);
        try {
          if (enhanced.has("poster")) item.put("poster", enhanced.getString("poster"));
          if (enhanced.has("genres")) item.put("genres", enhanced.getJSONArray("genres"));
        } catch (JSONException ignored) { }
        LinearLayout card = (LinearLayout) cards.getChildAt(i);
        Api.image(item.optString("poster"), (ImageView) card.getChildAt(0));
      }
    });
  }

  private LinearLayout saimoCards(LinearLayout target, List<JSONObject> items) {
    LinearLayout row = Ui.row(this);
    row.setPadding(d(4), d(5), d(5), d(5));
    for (JSONObject item : items) addCard(row, item);
    scrollRow(target, row);
    return row;
  }

  private TextView addListAction(LinearLayout row, String name, Runnable action) {
    TextView button = Ui.button(this, name, action);
    row.addView(button);
    Ui.space(row, 7);
    return button;
  }

  private void scrollRow(LinearLayout parent, LinearLayout row) {
    HorizontalScrollView scroller = new HorizontalScrollView(this);
    scroller.setHorizontalScrollBarEnabled(false);
    scroller.addView(row);
    parent.addView(scroller);
  }

  private int startPage(int number, int size) {
    return Math.min(Math.max(number, 0), Math.max(0, (size - 1) / LIST_PAGE_SIZE)) * LIST_PAGE_SIZE;
  }

  private void pagination(int from, int size, java.util.function.IntConsumer change) {
    if (size <= LIST_PAGE_SIZE) return;
    Ui.space(body, 10);
    LinearLayout controls = Ui.row(this);
    if (from > 0) addListAction(controls, tr("‹ Anterior", "‹ Anterior", "‹ Previous"), () -> change.accept(-1));
    controls.addView(Ui.text(this, (from + 1) + "–" + Math.min(from + LIST_PAGE_SIZE, size) + " / " + size, 13, Ui.MUTED));
    Ui.space(controls, 10);
    if (from + LIST_PAGE_SIZE < size)
      addListAction(controls, tr("Siguiente ›", "Próxima ›", "Next ›"), () -> change.accept(1));
    body.addView(controls);
  }

  private void enterSaimoText(String title, String current, java.util.function.Consumer<String> submit) {
    EditText input = new EditText(this);
    input.setSingleLine(true);
    input.setText(current);
    input.selectAll();
    AlertDialog dialog = new AlertDialog.Builder(this).setTitle(I18n.get(this, title)).setView(input)
        .setNegativeButton(I18n.get(this, "Cancelar"), null)
        .setPositiveButton(tr("Aplicar", "Aplicar", "Apply"), (d, index) -> submit.accept(input.getText().toString().trim()))
        .create();
    dialog.show();
    input.requestFocus();
  }

  private List<JSONObject> saimoSources(JSONObject meta, String id) {
    JSONArray packed = meta.optJSONArray("streams");
    JSONArray videos = meta.optJSONArray("videos");
    for (int i = 0; videos != null && i < videos.length(); i++) {
      JSONObject episode = videos.optJSONObject(i);
      if (episode != null && id.equals(episode.optString("id"))) {
        packed = episode.optJSONArray("streams");
        break;
      }
    }
    List<JSONObject> available = new ArrayList<>();
    appendSources(available, packed, SaimoCatalog.PROFILE);
    return available;
  }

  private boolean isSaimo(JSONObject item) { return SaimoCatalog.PROFILE.equals(item.optString("_addon")); }

  private void heading(String title, String subtitle) {
    body.addView(cinemaTitle(title, 31, 2));
    if (!subtitle.isEmpty()) {
      Ui.space(body, 7);
      body.addView(Ui.text(this, subtitle, 13, Ui.MUTED));
    }
    Ui.space(body, 18);
  }

  private void home() {
    FrameLayout hero = cinematicPanel(276);
    featuredImage = (ImageView) hero.getChildAt(0);
    LinearLayout copy = Ui.column(this);
    copy.setPadding(d(23), d(16), d(15), d(20));
    int width = Math.max(275, Math.min(460, (getResources().getConfiguration().screenWidthDp - 190) * 3 / 5));
    hero.addView(copy, new FrameLayout.LayoutParams(d(width), -2, Gravity.BOTTOM | Gravity.LEFT));
    featuredInfo = Ui.text(this, "", 13, Ui.ACCENT);
    copy.addView(featuredInfo);
    Ui.space(copy, 5);
    featuredTitle = cinemaTitle("Órbita TV Pro", 38, 2);
    copy.addView(featuredTitle);
    Ui.space(copy, 14);
    LinearLayout actions = Ui.row(this);
    featuredAction = Ui.button(this, "Explorar catálogo  ›", () -> {
      if (featured != null) showDetail(featured);
      else show("Explorar");
    });
    Ui.primary(featuredAction);
    actions.addView(featuredAction);
    Ui.space(actions, 7);
    TextView library = Ui.button(this, "Mi biblioteca", () -> show("Biblioteca"));
    library.setTextSize(12);
    actions.addView(library);
    copy.addView(actions);
    body.addView(hero);
    Ui.space(body, 21);
    JSONArray history = store.array("history");
    if (history.length() > 0) localRow("Continuar viendo", history);
    loadCatalogs(false, null);
  }

  private void feature(JSONObject item) {
    if (featuredImage == null || featured != null || !"Inicio".equals(page)) return;
    featured = item;
    String type = typeLabel(item.optString("type"));
    String year = item.optString("releaseInfo", item.optString("year"));
    featuredTitle.setText(item.optString("name", I18n.get(this, "Sin título")));
    featuredInfo.setText(year.isEmpty() ? type : type + "   ·   " + year);
    featuredAction.setText(tr("Ver detalles", "Ver detalhes", "View details"));
    Api.image(artwork(item), featuredImage);
  }

  private String artwork(JSONObject item) {
    String background = PlaybackRoutes.text(item, "background");
    return background.isEmpty() ? item.optString("poster") : background;
  }

  private TextView cinemaTitle(String title, int size, int lines) {
    TextView text = Ui.title(this, title, size);
    text.setTypeface(android.graphics.Typeface.create("sans-serif-black", 0));
    text.setMaxLines(lines);
    text.setEllipsize(android.text.TextUtils.TruncateAt.END);
    return text;
  }

  private FrameLayout cinematicPanel(int height) {
    FrameLayout panel = new FrameLayout(this);
    panel.setLayoutParams(new LinearLayout.LayoutParams(-1, d(height)));
    panel.setBackground(Ui.rounded(this, Ui.PANEL, 0, 14));
    panel.setClipToOutline(true);
    ImageView image = new ImageView(this);
    image.setBackground(new CinemaArtwork.Orbit(Ui.ACCENT));
    image.setScaleType(ImageView.ScaleType.CENTER_CROP);
    FrameLayout.LayoutParams imageSpace = new FrameLayout.LayoutParams(-1, -1);
    panel.addView(image, imageSpace);
    View shade = new View(this);
    shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
        new int[] {0xff110e18, 0xee110e18, 0x55110e18, 0x10110e18}));
    panel.addView(shade, new FrameLayout.LayoutParams(-1, -1));
    View bottom = new View(this);
    bottom.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
        new int[] {0xde110e18, 0x00110e18}));
    panel.addView(bottom, new FrameLayout.LayoutParams(-1, d(155), Gravity.BOTTOM));
    return panel;
  }

  private void explore() {
    heading(
        "Descubre tu próxima historia",
        "Catálogos publicados por tus complementos. La oferta depende de cada proveedor.");
    LinearLayout filters = Ui.row(this);
    filters.addView(Ui.button(this, "Todos", () -> filtered(null)));
    Ui.space(filters, 8);
    filters.addView(Ui.button(this, "Películas", () -> filtered("movie")));
    Ui.space(filters, 8);
    filters.addView(Ui.button(this, "Series", () -> filtered("series")));
    Ui.space(filters, 8);
    filters.addView(Ui.button(this, "Anime", () -> filtered("anime")));
    body.addView(filters);
    Ui.space(body, 20);
    loadCatalogs(true, null);
  }

  private void filtered(String type) {
    exploreType = type;
    searchQuery = null;
    detail = null;
    shell("Explorar");
    heading(
        type == null
            ? "Todos los catálogos"
            : type.equals("movie") ? "Películas" : type.equals("series") ? "Series" : "Anime",
        "Selecciona una carátula con el mando para ver sus detalles.");
    loadCatalogs(true, type);
  }

  private void loadCatalogs(boolean all, String type) {
    int token = generation;
    JSONArray urls = catalogProfiles();
    if (urls.length() == 0) {
      notice(body, "Sin complementos", "Añade un complemento HTTPS para comenzar.");
      return;
    }
    for (int a = 0; a < urls.length(); a++) {
      String url = urls.optString(a);
      LinearLayout provider = Ui.column(this);
      TextView status = Ui.text(this, "Conectando con el proveedor…", 13, Ui.MUTED);
      provider.addView(status);
      body.addView(provider);
      Api.async(
          () -> cachedManifest(url),
          (manifest, error) -> {
            if (!current(token)) return;
            provider.removeAllViews();
            if (error != null) {
              notice(provider, "No se pudo cargar el complemento", error(error));
              provider.addView(Ui.button(this, "Reintentar", () -> show(page)));
              return;
            }
            manifests.put(url, manifest);
            JSONArray catalogs = manifest.optJSONArray("catalogs");
            int count = 0;
            if (catalogs != null)
              for (int i = 0; i < catalogs.length() && (all || count < 4); i++) {
                JSONObject catalog = catalogs.optJSONObject(i);
                if (catalog == null) continue;
                if (type != null && !type.equals(catalog.optString("type"))) continue;
                if (requiredExtras(catalog)) continue;
                catalogRow(provider, url, manifest, catalog, null);
                count++;
              }
            if (count == 0)
              notice(
                  provider,
                  manifest.optString("name"),
                  "No publica catálogos de este tipo sin filtros obligatorios.");
          });
    }
  }

  private boolean requiredExtras(JSONObject cat) {
    JSONArray extras = cat.optJSONArray("extra");
    if (extras == null) return false;
    for (int i = 0; i < extras.length(); i++) {
      JSONObject e = extras.optJSONObject(i);
      if (e != null && e.optBoolean("isRequired", false)) return true;
    }
    return false;
  }

  private boolean hasExtra(JSONObject cat, String name) {
    JSONArray a = cat.optJSONArray("extra");
    if (a == null) return false;
    for (int i = 0; i < a.length(); i++)
      if (a.optJSONObject(i) != null && name.equals(a.optJSONObject(i).optString("name")))
        return true;
    return false;
  }

  private void catalogRow(
      LinearLayout parent, String url, JSONObject manifest, JSONObject cat, String query) {
    LinearLayout section = Ui.column(this);
    section.setPadding(0, d(2), 0, d(19));
    TextView name = cinemaTitle(cat.optString("name", cat.optString("id")), 21, 1);
    section.addView(name);
    TextView source =
        Ui.text(this, manifest.optString("name") + "  /  " + typeLabel(cat.optString("type")), 11, Ui.MUTED);
    section.addView(source);
    Ui.space(section, 9);
    TextView loading = Ui.text(this, "Cargando títulos…", 13, Ui.MUTED);
    section.addView(loading);
    parent.addView(section);
    HorizontalScrollView hsv = new HorizontalScrollView(this);
    hsv.setHorizontalScrollBarEnabled(false);
    hsv.setClipToPadding(false);
    LinearLayout cards = Ui.row(this);
    cards.setPadding(d(5), d(7), d(9), d(8));
    hsv.addView(cards, new HorizontalScrollView.LayoutParams(-2, -2));
    section.addView(hsv);
    int token = generation;
    fetchPage(url, manifest, cat, query, 0, cards, loading, token);
  }

  private void fetchPage(
      String url,
      JSONObject manifest,
      JSONObject cat,
      String query,
      int skip,
      LinearLayout cards,
      TextView status,
      int token) {
    String extra =
        (query == null ? "" : "search=" + Api.enc(query))
            + (skip > 0 ? ((query == null ? "" : "&") + "skip=" + skip) : "");
    Api.async(
        () -> Api.get(Api.path(url, "catalog", cat.optString("type"), cat.optString("id"), extra)),
        (j, e) -> {
          if (!current(token)) return;
          if (e != null) {
            status.setVisibility(View.VISIBLE);
            status.setText(error(e));
            TextView retry = Ui.button(this, "Reintentar", () -> {});
            retry.setOnClickListener(view -> {
              cards.removeView(view);
              fetchPage(url, manifest, cat, query, skip, cards, status, token);
            });
            cards.addView(retry);
            return;
          }
          JSONArray metas = j.optJSONArray("metas");
          int n = metas == null ? 0 : metas.length();
          status.setVisibility(n == 0 && skip == 0 ? View.VISIBLE : View.GONE);
          status.setText(I18n.get(this, "El proveedor no devolvió títulos para esta selección."));
          for (int i = 0; i < n; i++) {
            JSONObject m = metas.optJSONObject(i);
            if (m == null || m.optString("id").isEmpty()) continue;
            try {
              if (m.optString("type").isEmpty()) m.put("type", cat.optString("type"));
              m.put("_addon", url);
            } catch (Exception ignored) {
            }
            feature(m);
            addCard(cards, m);
          }
          if (n > 0 && hasExtra(cat, "skip")) {
            TextView more = Ui.button(this, "Cargar más  ›", () -> {});
            more.setOnClickListener(
                v -> {
                  cards.removeView(more);
                  fetchPage(url, manifest, cat, query, skip + n, cards, status, token);
                });
            cards.addView(more, new LinearLayout.LayoutParams(d(130), d(180)));
          }
        });
  }

  private void addCard(LinearLayout row, JSONObject meta) {
    LinearLayout card = Ui.column(this);
    card.setPadding(d(4), d(4), d(4), d(7));
    card.setOnFocusChangeListener((view, focus) -> {
      view.animate().scaleX(focus ? 1.04f : 1f).scaleY(focus ? 1.04f : 1f).setDuration(145).start();
      view.setElevation(focus ? d(5) : 0);
    });
    card.setFocusable(true);
    card.setClickable(true);
    card.setBackground(Ui.focus());
    card.setContentDescription(meta.optString("name", I18n.get(this, "Sin título")));
    card.setOnClickListener(v -> showDetail(meta));
    ImageView poster = new ImageView(this);
    poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
    poster.setBackground(Ui.rounded(this, Ui.PANEL, 0, 8));
    poster.setClipToOutline(true);
    card.addView(poster, new LinearLayout.LayoutParams(-1, d(166)));
    Api.image(meta.optString("poster"), poster);
    Ui.space(card, 7);
    TextView title = Ui.title(this, meta.optString("name", "Sin título"), 13);
    title.setMaxLines(1);
    title.setEllipsize(android.text.TextUtils.TruncateAt.END);
    if (store.flag("posterNames", true)) card.addView(title);
    String small = meta.optString("releaseInfo", meta.optString("year", typeLabel(meta.optString("type"))));
    card.addView(Ui.text(this, small, 11, Ui.MUTED));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(d(124), d(218));
    lp.rightMargin = d(12);
    row.addView(card, lp);
    if (lastCard.equals(meta.optString("id"))) {
      lastCard = "";
      card.requestFocus();
    }
  }

  private void localRow(String name, JSONArray a) {
    body.addView(cinemaTitle(name, 21, 1));
    Ui.space(body, 11);
    HorizontalScrollView hsv = new HorizontalScrollView(this);
    hsv.setHorizontalScrollBarEnabled(false);
    LinearLayout row = Ui.row(this);
    row.setPadding(d(3), d(4), d(6), d(6));
    hsv.addView(row);
    for (int i = 0; i < a.length(); i++)
      if (a.optJSONObject(i) != null) addCard(row, a.optJSONObject(i));
    body.addView(hsv);
    Ui.space(body, 21);
  }

  private void notice(LinearLayout target, String title, String description) {
    LinearLayout box = Ui.column(this);
    box.setPadding(d(18), d(16), d(18), d(16));
    box.setBackground(Ui.bg(Ui.PANEL, 0));
    box.addView(Ui.title(this, title, 17));
    Ui.space(box, 8);
    box.addView(Ui.text(this, description, 13, Ui.MUTED));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.bottomMargin = d(15);
    target.addView(box, lp);
  }

  private void library() {
    heading("Tu biblioteca", "Favoritos e historial guardados solo en este dispositivo.");
    JSONArray f = store.array("favorites"), h = store.array("history");
    if (f.length() == 0 && h.length() == 0)
      notice(
          body,
          "Haz espacio para tus favoritas",
          "Abre un título y selecciona Guardar en biblioteca. Los títulos reproducidos aparecerán en el historial.");
    if (f.length() > 0) localRow("Guardados para después", f);
    if (h.length() > 0) localRow("Historial de reproducción", h);
  }

  void openAddons() {
    show("Complementos");
  }

  private void addons() {
    heading("Complementos", tr("Combina fuentes o elige un perfil de proveedor.",
        "Combine fontes ou escolha um perfil de provedor.",
        "Combine sources or choose a provider profile."));
    body.addView(Ui.button(this, profileModeLabel(), () -> chooseProfile(this::openAddons)));
    Ui.space(body, 8);
    body.addView(Ui.button(this, "+ Añadir complemento HTTPS", this::addAddon));
    Ui.space(body, 8);
    body.addView(Ui.button(this, tr("Activar todos", "Ativar todos", "Enable all"), () -> {
      store.enableAllAddons();
      store.selectProfile("");
      store.set("cinemeta", true);
      openAddons();
    }));
    Ui.space(body, 16);
    JSONArray urls = store.array("addons");
    for (AddonDirectory.Provider provider : AddonDirectory.Provider.values()) {
      if (store.providerUrl(provider, urls).isEmpty()) {
        String configure = tr("Configurar", "Configurar", "Configure");
        body.addView(Ui.button(this, provider.label + " · " + configure, () -> providerSetup(provider, "")));
        Ui.space(body, 8);
      }
    }
    LinearLayout metadataCard = Ui.column(this);
    metadataCard.setPadding(d(17), d(14), d(17), d(14));
    metadataCard.setBackground(Ui.bg(Ui.PANEL, 0));
    metadataCard.addView(Ui.title(this, "Cinemeta", 18));
    metadataCard.addView(Ui.text(this, tr("Catálogo, fichas y episodios",
        "Catálogo, metadados e episódios", "Catalog, metadata and episodes"), 12, Ui.MUTED));
    Ui.space(metadataCard, 8);
    metadataCard.addView(addonToggle("Cinemeta", store.flag("cinemeta", true),
        value -> store.set("cinemeta", value)));
    body.addView(metadataCard);
    Ui.space(body, 12);

    int token = generation;
    for (int i = 0; i < urls.length(); i++) {
      String url = urls.optString(i);
      LinearLayout box = Ui.column(this);
      box.setPadding(d(17), d(14), d(17), d(14));
      box.setBackground(Ui.bg(Ui.PANEL, 0));
      TextView title = Ui.title(this, profileName(url), 18);
      box.addView(title);
      String host = android.net.Uri.parse(url).getHost();
      if (host != null) box.addView(Ui.text(this, host, 12, Ui.MUTED));
      TextView status = Ui.text(this, I18n.get(this, "Comprobando…"), 12, Ui.MUTED);
      box.addView(status);
      Ui.space(box, 10);
      LinearLayout actions = Ui.row(this);
      TextView enabled = addonToggle(profileName(url), store.addonEnabled(url),
          value -> {
            boolean active = url.equals(store.selectedProfile());
            store.setAddonEnabled(url, value);
            if (active && !value) openAddons();
          });
      actions.addView(enabled);
      if (!AddonDirectory.supplemental(url)) {
        Ui.space(actions, 8);
        actions.addView(Ui.button(this, url.equals(store.selectedProfile())
            ? tr("✓ Perfil activo", "✓ Perfil ativo", "✓ Active profile")
            : tr("Usar este perfil", "Usar este perfil", "Use this profile"), () -> {
          store.setAddonEnabled(url, true);
          store.selectProfile(url);
          openAddons();
        }));
      }
      Ui.space(actions, 8);
      actions.addView(Ui.button(this, "Comprobar conexión", () -> checkAddon(url)));
      Ui.space(actions, 8);
      actions.addView(Ui.button(this, tr("Editar URL", "Editar URL", "Edit URL"),
          () -> addAddon(url, "")));
      AddonDirectory.Provider provider = store.providerFor(url);
      if (provider != null) {
        Ui.space(actions, 8);
        actions.addView(Ui.button(this, tr("Configurar", "Configurar", "Configure"),
            () -> providerSetup(provider, url)));
      } else if (AddonDirectory.isFenix(url)) {
        Ui.space(actions, 8);
        actions.addView(Ui.button(this, tr("Configurar", "Configurar", "Configure"),
            () -> openWeb(AddonDirectory.FENIX_CONFIG, "FenixFlix")));
      }
      Ui.space(actions, 8);
      actions.addView(Ui.button(this, "Quitar", () -> confirmRemoveAddon(url)));
      HorizontalScrollView profileActions = new HorizontalScrollView(this);
      profileActions.setHorizontalScrollBarEnabled(false);
      profileActions.addView(actions);
      box.addView(profileActions);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.bottomMargin = d(12);
      body.addView(box, lp);
      Api.async(() -> Api.manifest(url), (m, e) -> {
        if (!current(token)) return;
        if (e != null) status.setText(I18n.get(this, "Sin conexión") + " · " + error(e));
        else {
          manifests.put(url, m);
          title.setText(profileName(url));
          enabled.setContentDescription(profileName(url) + " · " + enabled.getText());
          status.setText(provider != null && !provider.ready(url, m)
              ? tr("Configuración pendiente", "Configuração pendente", "Setup required")
              : I18n.get(this, "Conexión correcta") + "  ·  " + m.optString("version"));
        }
      });
    }
    for (String known : AddonDirectory.BUILT_INS) {
      if (!Store.contains(urls, known))
        body.addView(Ui.button(this, "+ " + profileName(known), () -> addAddon("", known)));
    }
    configuredAddon("Stream Cinema", AddonDirectory.STREAM_CINEMA_CONFIG);
    configuredAddon("Trakt TV · " + tr("Listas", "Listas", "Lists"), AddonDirectory.TRAKT_CONFIG);
    configuredAddon("OTTCatalog", "");
    body.addView(Ui.button(this, tr("Archivos locales · Abrir vídeo", "Arquivos locais · Abrir vídeo",
        "Local Files · Open video"), this::pickLocalVideo));
    Ui.space(body, 12);
    if (!Store.contains(urls, Api.DEFAULT_MANIFEST) || !Store.contains(urls, Api.TORRENTIO_MANIFEST)) {
      body.addView(Ui.button(this, "Restaurar perfiles de fábrica", () -> {
        JSONArray profiles = store.array("addons");
        for (String url : new String[] {Api.DEFAULT_MANIFEST, Api.TORRENTIO_MANIFEST})
          if (!Store.contains(profiles, url)) {
            profiles.put(url);
            store.setAddonEnabled(url, true);
          }
        store.save("addons", profiles);
        openAddons();
      }));
    }
  }

  private void providerSetup(AddonDirectory.Provider provider, String replacing) {
    String instructions = provider == AddonDirectory.Provider.AIOSTREAMS
        ? tr("Elige tus fuentes, guarda tu configuración y copia Direct Manifest URL.",
            "Escolha suas fontes, salve sua configuração e copie Direct Manifest URL.",
            "Choose your sources, save your configuration and copy Direct Manifest URL.")
        : tr("El perfil público de Midnight admite P2P sin cuenta. Puedes configurar tus filtros.",
            "O perfil público Midnight aceita P2P sem conta. Você pode configurar seus filtros.",
            "The Midnight public profile supports P2P without an account. You can configure your filters.");
    String configuration = provider.configuration;
    String message = instructions + "\n\n" + configuration + "\n\n"
        + tr("Abre esta página también desde el celular. Copia el enlace del manifiesto y pégalo aquí.",
            "Você também pode abrir esta página no celular. Copie o link do manifesto e cole aqui.",
            "You can also open this page on your phone. Copy the manifest link and paste it here.");
    new AlertDialog.Builder(this)
        .setTitle(provider.label)
        .setMessage(message)
        .setNegativeButton(I18n.get(this, "Cancelar"), null)
        .setNeutralButton(tr("Abrir página", "Abrir página", "Open page"),
            (dialog, index) -> openWeb(configuration, provider.label))
        .setPositiveButton(tr("Pegar manifiesto", "Colar manifesto", "Paste manifest"),
            (dialog, index) -> addAddon(replacing, "", provider))
        .show();
  }

  private void configuredAddon(String name, String address) {
    body.addView(Ui.title(this, name, 16));
    LinearLayout actions = Ui.row(this);
    if (!address.isEmpty()) {
      actions.addView(Ui.button(this, tr("Configurar", "Configurar", "Configure"),
          () -> openWeb(address, name)));
      Ui.space(actions, 8);
    }
    actions.addView(Ui.button(this, tr("Importar enlace HTTPS", "Importar link HTTPS",
        "Import HTTPS link"), this::addAddon));
    body.addView(actions);
    Ui.space(body, 12);
  }

  private void openWeb(String url, String title) {
    PlaybackRoutes.external(this, url, title, "", true);
  }

  private void pickLocalVideo() {
    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.setType("video/*");
    try {
      startActivityForResult(intent, 25);
    } catch (ActivityNotFoundException e) {
      Ui.toast(this, tr("El dispositivo no tiene selector de archivos.",
          "O dispositivo não tem seletor de arquivos.", "The device has no file picker."));
    }
  }

  String profileModeLabel() {
    String selected = store.selectedProfile();
    return selected.isEmpty() ? tr("Combinar complementos activos", "Combinar add-ons ativos",
        "Combine enabled add-ons") : profileName(selected);
  }

  void chooseProfile(Runnable refresh) {
    List<String> urls = new ArrayList<>(), labels = new ArrayList<>();
    urls.add("");
    labels.add(tr("Combinar complementos activos", "Combinar add-ons ativos", "Combine enabled add-ons"));
    JSONArray installed = store.array("addons");
    for (int i = 0; i < installed.length(); i++) {
      String url = installed.optString(i);
      if (url.isEmpty() || AddonDirectory.supplemental(url)) continue;
      urls.add(url);
      labels.add(profileName(url));
    }
    int configured = urls.size();
    List<AddonDirectory.Provider> pending = new ArrayList<>();
    for (AddonDirectory.Provider provider : AddonDirectory.Provider.values()) {
      if (store.providerUrl(provider, installed).isEmpty()) {
        pending.add(provider);
        labels.add(provider.label + " · " + tr("Configurar", "Configurar", "Configure"));
      }
    }
    new AlertDialog.Builder(this)
        .setTitle(tr("Perfil activo", "Perfil ativo", "Active profile"))
        .setSingleChoiceItems(labels.toArray(new String[0]), urls.indexOf(store.selectedProfile()),
            (dialog, index) -> {
              if (index >= configured) {
                dialog.dismiss();
                providerSetup(pending.get(index - configured), "");
                return;
              }
              String url = urls.get(index);
              if (!url.isEmpty()) store.setAddonEnabled(url, true);
              store.selectProfile(url);
              dialog.dismiss();
              refresh.run();
            })
        .setNegativeButton(I18n.get(this, "Cancelar"), null)
        .show();
  }

  private interface AddonToggle {
    void setEnabled(boolean enabled);
  }

  private TextView addonToggle(String label, boolean active, AddonToggle update) {
    TextView button = Ui.button(this, addonState(active), () -> {});
    button.setSelected(active);
    button.setContentDescription(label + " · " + button.getText());
    button.setOnClickListener(view -> {
      boolean next = !button.isSelected();
      update.setEnabled(next);
      button.setSelected(next);
      button.setText(addonState(next));
      button.setContentDescription(label + " · " + button.getText());
    });
    return button;
  }

  private String addonState(boolean active) {
    return active ? tr("✓ Activo", "✓ Ativo", "✓ Enabled")
        : tr("Desactivado", "Desativado", "Disabled");
  }

  private void confirmRemoveAddon(String url) {
    new AlertDialog.Builder(this)
        .setTitle(I18n.get(this, "Quitar complemento"))
        .setMessage(I18n.get(this, "Se eliminará su configuración de este dispositivo."))
        .setNegativeButton(I18n.get(this, "Cancelar"), null)
        .setPositiveButton(I18n.get(this, "Quitar"), (v, w) -> {
          JSONArray old = store.array("addons"), next = new JSONArray();
          for (int i = 0; i < old.length(); i++)
            if (!url.equals(old.optString(i))) next.put(old.optString(i));
          store.save("addons", next);
          store.setAddonEnabled(url, true);
          if (url.equals(store.value("profile", ""))) store.selectProfile("");
          manifests.remove(url);
          openAddons();
        }).show();
  }

  String profileName(String url) {
    if (SaimoCatalog.PROFILE.equals(url)) return "Saimo";
    if (AddonDirectory.isFenix(url)) return "FenixFlix";
    AddonDirectory.Provider provider = store.providerFor(url);
    if (provider != null) return provider.label;
    if (AddonDirectory.YOUTUBE.equals(url)) return "YouTube";
    if (AddonDirectory.WATCHHUB.equals(url)) return "WatchHub";
    if (AddonDirectory.SUBTITLES.equals(url)) return "OpenSubtitles v3";
    if (Api.TORRENTIO_MANIFEST.equals(url)) return "Torrentio";
    JSONObject manifest = manifests.get(url);
    String host = android.net.Uri.parse(url).getHost();
    return manifest == null ? (host == null ? url : host) : manifest.optString("name", url);
  }

  private String activeProfileName() {
    String selected = store.selectedProfile();
    if (!selected.isEmpty()) return profileName(selected);
    JSONArray active = store.activeProfiles();
    int count = 0;
    for (int i = 0; i < active.length(); i++)
      if (AddonDirectory.hasStreams(active.optString(i))) count++;
    return count == 0 ? tr("Sin fuentes activas", "Sem fontes ativas", "No active sources")
        : count + " " + tr("fuentes activas", "fontes ativas", "active sources");
  }

  private JSONArray catalogProfiles() {
    JSONArray profiles = new JSONArray(), active = store.activeProfiles();
    for (int i = 0; i < active.length(); i++)
      if (AddonDirectory.hasCatalog(active.optString(i))) profiles.put(active.optString(i));
    if (store.flag("cinemeta", true) && !Store.contains(profiles, CINEMETA)) profiles.put(CINEMETA);
    return profiles;
  }

  private boolean current(int token) {
    return token == generation && !isFinishing() && !isDestroyed();
  }

  private String error(Exception e) {
    if ("addon-configuration-required".equals(e.getMessage()))
      return tr("Configuración pendiente", "Configuração pendente", "Setup required");
    return I18n.get(this, Api.error(e));
  }

  private void checkAddon(String url) {
    Ui.toast(this, "Comprobando…");
    int token = generation;
    Api.async(
        () -> Api.manifest(url),
        (m, e) -> {
          if (!current(token)) return;
          if (e != null) Ui.dialog(this, "Sin conexión", error(e));
          else {
            manifests.put(url, m);
            JSONObject hints = m.optJSONObject("behaviorHints");
            AddonDirectory.Provider provider = store.providerFor(url);
            if ((hints != null && hints.optBoolean("configurationRequired"))
                || (provider != null && !provider.ready(url, m))) {
              Ui.dialog(this, m.optString("name"), tr("El servidor respondió. El complemento requiere configuración.",
                  "O servidor respondeu. O add-on precisa ser configurado.",
                  "The server responded. The add-on requires configuration."));
            } else {
              Ui.dialog(this, "Conexión correcta", m.optString("name") + "\n" + m.optString("description"));
            }
          }
        });
  }

  private void addAddon() {
    addAddon("", "");
  }

  private void addAddon(String replacing, String suggested) {
    addAddon(replacing, suggested, store.providerFor(replacing));
  }

  private void addAddon(String replacing, String suggested, AddonDirectory.Provider provider) {
    EditText input = new EditText(this);
    input.setSingleLine(true);
    input.setTextSize(16);
    input.setHint("https://fonte.example.invalid/manifest.json");
    input.setText(replacing.isEmpty() ? suggested : replacing);
    input.setSelectAllOnFocus(true);
    input.setInputType(
        android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
    AlertDialog dlg =
        new AlertDialog.Builder(this)
            .setTitle(provider != null ? provider.label
                : replacing.isEmpty() ? I18n.get(this, "Añadir complemento") : tr("Editar URL", "Editar URL", "Edit URL"))
            .setView(input)
            .setNegativeButton(I18n.get(this, "Cancelar"), null)
            .setPositiveButton(I18n.get(this, "Validar y añadir"), null)
            .create();
    dlg.setOnShowListener(
        v ->
            dlg.getButton(-1)
                .setOnClickListener(
                    w -> {
                      try {
                        String url = Api.normalize(input.getText().toString());
                        dlg.getButton(-1).setEnabled(false);
                        Api.async(
                            () -> Api.manifest(url),
                            (m, e) -> {
                              if (!dlg.isShowing() || isFinishing() || isDestroyed()) return;
                              if (e != null) {
                                dlg.getButton(-1).setEnabled(true);
                                input.setError(error(e));
                                return;
                              }
                              AddonDirectory.Provider family = provider != null ? provider : store.providerFor(url);
                              if (family != null && !family.identifies(m)) {
                                dlg.getButton(-1).setEnabled(true);
                                input.setError(tr("Este enlace pertenece a otro complemento.",
                                    "Este link pertence a outro complemento.", "This link belongs to a different add-on."));
                                return;
                              }
                              if (family != null && !family.ready(url, m)) {
                                dlg.getButton(-1).setEnabled(true);
                                input.setError(tr("Pega el manifiesto configurado de ", "Cole o manifesto configurado de ",
                                    "Paste the configured manifest for ") + family.label + ".");
                                return;
                              }
                              JSONArray a = store.array("addons");
                              for (int i = 0; i < a.length(); i++)
                                if (url.equals(a.optString(i))) {
                                  dlg.dismiss();
                                  Ui.toast(this, "El complemento ya está instalado.");
                                  return;
                                }
                              boolean wasSelected = replacing.equals(store.selectedProfile()) && !replacing.isEmpty();
                              boolean wasEnabled = replacing.isEmpty() || store.addonEnabled(replacing);
                              JSONArray next = new JSONArray();
                              boolean replaced = false;
                              for (int i = 0; i < a.length(); i++) {
                                String old = a.optString(i);
                                if (old.equals(replacing)) {
                                  next.put(url);
                                  replaced = true;
                                } else next.put(old);
                              }
                              if (!replaced) next.put(url);
                              store.save("addons", next);
                              store.setAddonEnabled(url, wasEnabled);
                              if (wasSelected) store.selectProfile(url);
                              if (!replacing.isEmpty()) {
                                store.setAddonEnabled(replacing, true);
                                manifests.remove(replacing);
                              }
                              if (family != null) store.rememberProvider(family, url);
                              manifests.put(url, m);
                              dlg.dismiss();
                              show("Complementos");
                            });
                      } catch (Exception e) {
                        input.setError(I18n.get(this, "Introduce una dirección HTTPS de complemento válida."));
                      }
                    }));
    dlg.show();
    input.requestFocus();
  }

  private void searchDialog() {
    EditText q = new EditText(this);
    q.setSingleLine(true);
    q.setHint(I18n.get(this, "Título de película o serie"));
    q.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
    AlertDialog dialog =
        new AlertDialog.Builder(this)
            .setTitle(I18n.get(this, "Buscar en tus complementos"))
            .setView(q)
            .setNegativeButton(I18n.get(this, "Cancelar"), null)
            .setPositiveButton(I18n.get(this, "Buscar"), (v, w) -> search(q.getText().toString()))
            .create();
    q.setOnEditorActionListener(
        (v, a, event) -> {
          if (a == EditorInfo.IME_ACTION_SEARCH) {
            dialog.dismiss();
            search(q.getText().toString());
            return true;
          }
          return false;
        });
    dialog.show();
    q.requestFocus();
  }

  private void search(String text) {
    String query = text.trim();
    if (query.isEmpty()) return;
    detail = null;
    searchQuery = query;
    shell("Explorar");
    heading(
        I18n.get(this, "Resultados para “") + query + "”",
        "Busca en tus catálogos y en tu biblioteca.");
    JSONArray matches = new JSONArray();
    Set<String> seen = new HashSet<>();
    for (String key : new String[] {"favorites", "history"}) {
      JSONArray a = store.array(key);
      for (int i = 0; i < a.length(); i++) {
        JSONObject m = a.optJSONObject(i);
        if (m != null
            && m.optString("name").toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))
            && seen.add(m.optString("id"))) matches.put(m);
      }
    }
    if (matches.length() > 0) localRow("En tu biblioteca", matches);
    int token = generation;
    LinearLayout saimoResults = Ui.column(this);
    body.addView(saimoResults);
    Api.async(() -> saimo.search(query, null), (results, failure) -> {
      if (!current(token) || failure != null || results.isEmpty()) return;
      saimoResults.addView(cinemaTitle("Saimo", 20, 1));
      List<JSONObject> first = new ArrayList<>(results.subList(0, Math.min(20, results.size())));
      loadSaimoArtwork(first, saimoCards(saimoResults, first), token);
    });
    JSONArray urls = catalogProfiles();
    for (int i = 0; i < urls.length(); i++) {
      String url = urls.optString(i);
      LinearLayout result = Ui.column(this);
      body.addView(result);
      Api.async(
          () -> Api.manifest(url),
          (m, e) -> {
            if (!current(token)) return;
            if (e != null) {
              notice(result, "Búsqueda no disponible", error(e));
              return;
            }
            manifests.put(url, m);
            JSONArray cats = m.optJSONArray("catalogs");
            int n = 0;
            if (cats != null)
              for (int k = 0; k < cats.length(); k++) {
                JSONObject c = cats.optJSONObject(k);
                if (c != null && hasExtra(c, "search")) {
                  catalogRow(result, url, m, c, query);
                  n++;
                }
              }
            if (n == 0)
              notice(
                  result,
                  m.optString("name"),
                  "Este perfil no ofrece búsqueda remota.");
          });
    }
  }

  private List<String> orderedSources(JSONObject meta) {
    List<String> out = new ArrayList<>();
    String preferred = meta.optString("_addon");
    JSONArray a = store.activeProfiles();
    if (Store.contains(a, preferred)) out.add(preferred);
    for (int i = 0; i < a.length(); i++) {
      String u = a.optString(i);
      if (!out.contains(u)) out.add(u);
    }
    return out;
  }

  private JSONObject resolveMeta(JSONObject original) throws Exception {
    if (isSaimo(original)) return saimo.resolve(original);
    JSONObject combined = new JSONObject(original.toString());
    String type = original.optString("type", "movie"), id = original.optString("id");
    String origin = original.optString("_addon");
    boolean series = EpisodeData.isSeries(type);
    List<String> candidates = orderedSources(original);
    for (Iterator<String> it = candidates.iterator(); it.hasNext();)
      if (!AddonDirectory.hasCatalog(it.next())) it.remove();
    if (!origin.isEmpty()) {
      if (AddonDirectory.hasCatalog(origin)) {
        candidates.remove(origin);
        candidates.add(0, origin);
      }
    }
    if (store.flag("cinemeta", true) && !candidates.contains(CINEMETA)) {
      if (id.startsWith("tt") && origin.isEmpty()) candidates.add(0, CINEMETA);
      else candidates.add(CINEMETA);
    }
    for (String url : candidates) {
      try {
        JSONObject manifest = cachedManifest(url);
        String lookup = id;
        if (!Api.supports(manifest, "meta", type, lookup)) lookup = EpisodeData.imdb(combined);
        if (lookup.isEmpty() || !Api.supports(manifest, "meta", type, lookup)) continue;
        String path = Api.path(url, "meta", type, lookup, null);
        JSONObject full = metadata.get(path);
        if (full == null) {
          full = Api.fastGet(path).optJSONObject("meta");
          if (full == null) continue;
          if (!series || EpisodeData.videos(full).length() > 0) metadata.put(path, full);
        }
        EpisodeData.merge(combined, full, url.equals(origin) || origin.isEmpty());
        if (!series || combined.optJSONArray("videos") != null && combined.optJSONArray("videos").length() > 0) break;
      } catch (Exception ignored) {
        // A partial title remains usable while the other providers are checked.
      }
    }
    JSONArray normalized = EpisodeData.videos(combined);
    if (normalized.length() > 0) combined.put("videos", normalized);
    return combined;
  }

  private JSONObject cachedManifest(String url) throws Exception {
    JSONObject manifest = manifests.get(url);
    if (manifest == null) {
      manifest = Api.fastManifest(url);
      manifests.put(url, manifest);
    }
    return manifest;
  }

  private void showDetail(JSONObject initial) {
    if (!"Detalle".equals(page)) detailOrigin = page;
    detail = initial;
    lastCard = initial.optString("id");
    shell("Detalle");
    renderDetail(initial);
    if (detailAction != null) detailAction.requestFocus();
    TextView loading = Ui.text(this, "Cargando información del proveedor…", 13, Ui.MUTED);
    body.addView(loading, 0);
    int token = generation;
    Api.async(
        () -> resolveMeta(initial),
        (meta, error) -> {
          if (!current(token)) return;
          JSONObject resolved = meta == null ? initial : meta;
          detail = resolved;
          boolean hadContentFocus = body.hasFocus();
          int position = scroll.getScrollY();
          body.removeAllViews();
          renderDetail(resolved);
          if (error != null && isSaimo(resolved)) notice(body, "Saimo",
              tr("No se pudo cargar este título.", "Não foi possível carregar este título.", "Could not load this title."));
          if (hadContentFocus && detailAction != null) detailAction.requestFocus();
          scroll.post(() -> { if (current(token)) scroll.scrollTo(0, position); });
        });
  }

  private String typeLabel(String type) {
    if ("movie".equals(type)) return I18n.get(this, "Películas");
    if ("series".equals(type)) return I18n.get(this, "Series");
    if ("anime".equals(type)) return I18n.get(this, "Anime");
    if ("dorama".equals(type)) return "Doramas";
    return type;
  }

  private String genreText(JSONArray genres) {
    StringBuilder s = new StringBuilder();
    for (int i = 0; i < genres.length(); i++) {
      if (i > 0) s.append(" · ");
      s.append(genres.optString(i));
    }
    return s.toString();
  }

  private void renderDetail(JSONObject meta) {
    String id = meta.optString("id"),
        name = meta.optString("name", "Sin título"),
        type = meta.optString("type", "movie");
    FrameLayout hero = cinematicPanel(270);
    ImageView background = (ImageView) hero.getChildAt(0);
    Api.image(artwork(meta), background);
    LinearLayout top = Ui.row(this);
    top.setGravity(Gravity.BOTTOM);
    top.setPadding(d(20), d(14), d(16), d(17));
    hero.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    ImageView poster = new ImageView(this);
    poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
    poster.setBackground(Ui.rounded(this, Ui.PANEL, 0, 8));
    poster.setClipToOutline(true);
    top.addView(poster, new LinearLayout.LayoutParams(d(99), d(149)));
    Api.image(meta.optString("poster"), poster);
    Ui.space(top, 17);
    LinearLayout information = Ui.column(this);
    top.addView(information, new LinearLayout.LayoutParams(0, -2, 1));
    information.addView(
        Ui.text(
            this,
            typeLabel(type).toUpperCase(I18n.locale(this))
                + "  ·  "
                + meta.optString("releaseInfo", meta.optString("year", "")),
            12,
            Ui.ACCENT));
    Ui.space(information, 8);
    information.addView(cinemaTitle(name, 33, 2));
    Ui.space(information, 9);
    String rating = meta.optString("imdbRating"), runtime = meta.optString("runtime");
    JSONArray genres = meta.optJSONArray("genres");
    String info =
        (rating.isEmpty() ? "" : I18n.get(this, "Valoración ") + rating + "  ·  ")
            + (runtime.isEmpty() ? "" : runtime + "  ")
            + (genres == null ? "" : genreText(genres));
    information.addView(Ui.text(this, info, 12, Ui.MUTED));
    Ui.space(information, 12);
    TextView desc =
        Ui.text(
            this,
            meta.optString("description", "Este proveedor no ha publicado una sinopsis."),
            14,
            Ui.TEXT);
    desc.setMaxLines(3);
    desc.setEllipsize(android.text.TextUtils.TruncateAt.END);
    information.addView(desc);
    Ui.space(information, 16);
    LinearLayout actions = Ui.row(this);
    JSONArray videos = meta.optJSONArray("videos");
    boolean episodes = false;
    if ("channel".equals(type)) {
      episodes = videos != null && videos.length() > 0;
    } else if (EpisodeData.isSeries(type) || "dorama".equals(type)) {
      try { videos = EpisodeData.videos(meta); } catch (JSONException ignored) { }
      episodes = videos != null && videos.length() > 0;
    }
    firstSeasonTab = null;
    if (episodes) {
      TextView jump = Ui.button(this, tr("Ver episodios", "Ver episódios", "View episodes"),
          () -> { if (firstSeasonTab != null) firstSeasonTab.requestFocus(); });
      Ui.primary(jump);
      actions.addView(jump);
      Ui.space(actions, 9);
    } else {
      boolean waitsForEpisodes = isSaimo(meta) && (EpisodeData.isSeries(type) || "dorama".equals(type));
      TextView play = Ui.button(this, waitsForEpisodes
          ? tr("Cargar episodios", "Carregar episódios", "Load episodes") : "▶ Ver fuentes",
          () -> { if (waitsForEpisodes) showDetail(meta); else streams(meta, id, name); });
      Ui.primary(play);
      actions.addView(play);
      Ui.space(actions, 9);
    }
    TextView favorite =
        Ui.button(
            this,
            store.has("favorites", id) ? "✓ En biblioteca" : "+ Guardar en biblioteca",
            () -> {});
    favorite.setOnClickListener(
        v -> {
          store.toggle(isSaimo(meta) ? compact(meta) : meta);
          favorite.setText(I18n.get(this,
              store.has("favorites", id) ? "✓ En biblioteca" : "+ Guardar en biblioteca"));
        });
    actions.addView(favorite);
    information.addView(actions);
    body.addView(hero);
    detailAction = (TextView) actions.getChildAt(0);
    Ui.space(body, 17);
    if (episodes) {
      body.addView(cinemaTitle("Episodios", 26, 1));
      Ui.space(body, 12);
      TreeMap<Integer, List<JSONObject>> seasons = new TreeMap<>();
      for (int i = 0; i < videos.length(); i++) {
        JSONObject v = videos.optJSONObject(i);
        if (v != null) {
          int s = v.optInt("season", 1);
          if (!seasons.containsKey(s)) seasons.put(s, new ArrayList<>());
          seasons.get(s).add(v);
        }
      }
      LinearLayout selector = Ui.row(this);
      HorizontalScrollView hs = new HorizontalScrollView(this);
      hs.addView(selector);
      body.addView(hs);
      LinearLayout episodeList = Ui.column(this);
      Ui.space(body, 14);
      body.addView(episodeList);
      for (Map.Entry<Integer, List<JSONObject>> season : seasons.entrySet()) {
        TextView seasonButton = Ui.button(this, "channel".equals(type) ? "YouTube" :
            season.getKey() == 0 ? "Especiales" : I18n.get(this, "Temporada ") + season.getKey(), () -> {});
        seasonButton.setOnClickListener(view -> {
          for (int i = 0; i < selector.getChildCount(); i++) {
            View child = selector.getChildAt(i);
            if (child instanceof TextView) Ui.active((TextView) child, child == view);
          }
          renderEpisodes(episodeList, meta, season.getValue());
        });
        selector.addView(seasonButton);
        Ui.space(selector, 8);
      }
      if (!seasons.isEmpty()) {
        int initialSeason = seasons.containsKey(1) ? 1 : seasons.firstKey();
        int selectedIndex = new ArrayList<>(seasons.keySet()).indexOf(initialSeason);
        firstSeasonTab = (TextView) selector.getChildAt(selectedIndex * 2);
        Ui.active(firstSeasonTab, true);
        renderEpisodes(episodeList, meta, seasons.get(initialSeason));
      }
    } else if (EpisodeData.isSeries(type) || "dorama".equals(type)) {
      notice(body, "El proveedor no devolvió episodios",
          "Puedes consultar las fuentes disponibles para este título.");
      body.addView(Ui.button(this, tr("Volver a buscar episodios", "Buscar episódios novamente",
          "Find episodes again"), () -> showDetail(meta)));
    }
  }

  private void renderEpisodes(LinearLayout target, JSONObject meta, List<JSONObject> episodes) {
    target.removeAllViews();
    Collections.sort(episodes, (a, b) -> Integer.compare(a.optInt("episode"), b.optInt("episode")));
    for (JSONObject ep : episodes) {
      String id = ep.optString("id");
      if (id.isEmpty()) continue;
      int episode = ep.optInt("episode", 0);
      String number = episode > 0 ? String.format(I18n.locale(this), "%02d", episode) : "–";
      String title = ep.optString("title", ep.optString("name", I18n.get(this, "Episodio")));
      Runnable open = () -> streams(meta, id, meta.optString("name") + " — " + title);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.bottomMargin = d(9);
      LinearLayout item = Ui.row(this);
      item.setFocusable(true);
      item.setClickable(true);
      item.setBackground(Ui.focus());
      item.setPadding(d(7), d(7), d(12), d(7));
      item.setContentDescription(tr("Episodio ", "Episódio ", "Episode ") + number + " · " + title);
      item.setOnClickListener(view -> open.run());
      FrameLayout tile = new FrameLayout(this);
      tile.setBackground(Ui.rounded(this, Ui.BG, 0, 8));
      tile.setClipToOutline(true);
      item.addView(tile, new LinearLayout.LayoutParams(d(107), d(60)));
      String thumbnail = PlaybackRoutes.text(ep, "thumbnail");
      if (!thumbnail.isEmpty()) {
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        tile.addView(image, new FrameLayout.LayoutParams(-1, -1));
        boolean hide = store.flag("blurEpisodes", false) && !store.flag("watched:" + id, false);
        if (!hide || Build.VERSION.SDK_INT >= 31) {
          Api.image(thumbnail, image);
          if (hide) image.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(d(15), d(15),
              android.graphics.Shader.TileMode.CLAMP));
        }
      }
      TextView index = Ui.text(this, number, 12, Ui.ACCENT);
      index.setPadding(d(7), d(3), d(7), d(3));
      index.setBackground(Ui.rounded(this, 0xed191320, 0, 5));
      FrameLayout.LayoutParams indexSpace = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.LEFT);
      indexSpace.setMargins(d(5), 0, 0, d(5));
      tile.addView(index, indexSpace);
      Ui.space(item, 13);
      LinearLayout information = Ui.column(this);
      information.addView(cinemaTitle(title, 16, 1));
      if (!PlaybackRoutes.text(ep, "overview").isEmpty()) {
        TextView desc = Ui.text(this, ep.optString("overview"), 12, Ui.MUTED);
        desc.setMaxLines(2);
        desc.setEllipsize(android.text.TextUtils.TruncateAt.END);
        information.addView(desc);
      }
      item.addView(information, new LinearLayout.LayoutParams(0, -2, 1));
      target.addView(item, lp);
    }
  }

  private void streams(JSONObject meta, String videoId, String title) {
    streams(meta, videoId, title, "");
  }

  private void streams(JSONObject meta, String videoId, String title, String preferredGroup) {
    if (isSaimo(meta)) {
      List<JSONObject> sources = saimoSources(meta, videoId);
      if (sources.isEmpty() && !meta.has("streams") && !meta.has("videos")) {
        int token = generation;
        Ui.toast(this, "Cargando información del proveedor…");
        Api.async(() -> saimo.resolve(meta), (resolved, failure) -> {
          if (!current(token)) return;
          if (failure != null) Ui.dialog(this, "Sin fuentes disponibles", error(failure));
          else chooseSource(resolved, videoId, title, preferredGroup, saimoSources(resolved, videoId), Collections.emptyList());
        });
      } else chooseSource(meta, videoId, title, preferredGroup, sources, Collections.emptyList());
      return;
    }
    if ("channel".equals(meta.optString("type"))) {
      String youtube = AddonDirectory.youtubeUrl(videoId);
      if (!youtube.isEmpty()) {
        openWeb(youtube, title);
        return;
      }
    }
    List<String> providers = orderedSources(meta);
    for (Iterator<String> it = providers.iterator(); it.hasNext();)
      if (!AddonDirectory.hasStreams(it.next())) it.remove();
    List<JSONObject> localSources = inlineSources(meta, videoId);
    if (providers.isEmpty() && localSources.isEmpty()) {
      Ui.dialog(this, "Sin complementos", "Añade un complemento HTTPS para comenzar.");
      return;
    }
    if (providers.isEmpty()) {
      chooseSource(meta, videoId, title, preferredGroup, localSources, Collections.emptyList());
      return;
    }
    int token = generation, request = ++streamRequest;
    Dialog lookup = new Dialog(this, android.R.style.Theme_Material_NoActionBar_Fullscreen);
    PlaybackLoading loading = new PlaybackLoading(this, title, artwork(meta), meta.optString("logo"), profileModeLabel());
    loading.update(tr("Consultando servidores…", "Consultando servidores…", "Checking providers…"),
        "0 / " + providers.size());
    loading.addCancel(lookup::cancel);
    lookup.setContentView(loading);
    lookup.setOnCancelListener(dialog -> { if (request == streamRequest) streamRequest++; });
    lookup.show();
    Window lookupWindow = lookup.getWindow();
    if (lookupWindow != null) {
      lookupWindow.setLayout(-1, -1);
      lookupWindow.getDecorView().setSystemUiVisibility(getWindow().getDecorView().getSystemUiVisibility());
    }
    loading.focusCancel();
    List<List<JSONObject>> byProvider = new ArrayList<>(Collections.nCopies(providers.size(), null));
    int[] pending = {providers.size()};
    List<String> errors = new ArrayList<>();
    Handler handler = new Handler(Looper.getMainLooper());
    boolean[] completed = {false}, scheduled = {false};
    SourcePicker[] picker = {null};
    Runnable finish = () -> {
      if (completed[0] || !current(token) || request != streamRequest) return;
      completed[0] = true;
      lookup.dismiss();
      if (picker[0] != null) {
        picker[0].update(collectSources(localSources, byProvider));
        picker[0].finished();
        return;
      }
      for (int i = 0; i < providers.size(); i++) {
        if (byProvider.get(i) == null) errors.add(profileName(providers.get(i)) + " · "
            + tr("Tiempo de espera agotado", "Tempo de espera esgotado", "Request timed out"));
      }
      chooseSource(meta, videoId, title, preferredGroup, collectSources(localSources, byProvider), errors);
    };
    Runnable showAvailable = () -> {
      if (completed[0] || !current(token) || request != streamRequest) return;
      lookup.dismiss();
      if (picker[0] == null) picker[0] = new SourcePicker(meta, videoId, title);
      picker[0].update(collectSources(localSources, byProvider));
    };
    handler.postDelayed(finish, 12500);
    if (!localSources.isEmpty() && preferredGroup.isEmpty()) {
      handler.postDelayed(showAvailable, 800);
      scheduled[0] = true;
    }
    for (int i = 0; i < providers.size(); i++) {
      int index = i;
      String url = providers.get(i);
      Api.asyncSource(() -> fetchStreams(meta, videoId, url), (sources, failure) -> {
        if (completed[0] || !current(token) || request != streamRequest) return;
        if (failure != null) errors.add(profileName(url) + " · " + error(failure));
        byProvider.set(index, sources == null ? Collections.emptyList() : sources);
        pending[0]--;
        loading.update(tr("Consultando servidores…", "Consultando servidores…", "Checking providers…"),
            (providers.size() - pending[0]) + " / " + providers.size());
        if (pending[0] == 0) {
          handler.removeCallbacks(showAvailable);
          handler.removeCallbacks(finish);
          finish.run();
        } else if (picker[0] != null) {
          showAvailable.run();
        } else if (!scheduled[0] && preferredGroup.isEmpty() && sources != null && !sources.isEmpty()) {
          scheduled[0] = true;
          handler.postDelayed(showAvailable, 800);
        }
      });
    }
  }

  private List<JSONObject> collectSources(List<JSONObject> local, List<List<JSONObject>> groups) {
    List<JSONObject> results = new ArrayList<>(local);
    for (List<JSONObject> group : groups) if (group != null) results.addAll(group);
    return results;
  }

  private List<JSONObject> inlineSources(JSONObject meta, String videoId) {
    List<JSONObject> result = new ArrayList<>();
    String origin = meta.optString("_addon");
    if (!Store.contains(store.activeProfiles(), origin)) return result;
    JSONArray videos = meta.optJSONArray("videos");
    JSONArray streams = videoId.equals(meta.optString("id")) ? meta.optJSONArray("streams") : null;
    for (int i = 0; videos != null && i < videos.length(); i++) {
      JSONObject episode = videos.optJSONObject(i);
      if (episode != null && videoId.equals(episode.optString("id"))) {
        if (episode.optJSONArray("streams") != null) streams = episode.optJSONArray("streams");
        break;
      }
    }
    appendSources(result, streams, origin);
    return result;
  }

  private void chooseSource(JSONObject meta, String videoId, String title, String preferredGroup,
      List<JSONObject> candidates, List<String> errors) {
    List<JSONObject> sources = PlaybackRoutes.combineSources(candidates);
    if (sources.isEmpty()) {
      Ui.dialog(this, "Sin fuentes disponibles", errors.isEmpty()
          ? (isSaimo(meta) ? "Saimo" : profileModeLabel()) + "\n"
              + I18n.get(this, "El proveedor no devolvió enlaces para este título.")
          : android.text.TextUtils.join("\n", errors));
      return;
    }
    Collections.sort(sources, PlaybackRoutes::compareSources);
    if (!preferredGroup.isEmpty()) {
      for (JSONObject source : sources) {
        if (preferredGroup.equals(bingeKey(source))) {
          playSelection(meta, videoId, title, sources, source);
          return;
        }
      }
    }
    SourcePicker picker = new SourcePicker(meta, videoId, title);
    picker.update(sources);
    picker.finished();
  }

  private final class SourcePicker {
    final Dialog dialog = new Dialog(MainActivity.this);
    final LinearLayout choices = Ui.column(MainActivity.this);
    final ScrollView sourceScroll = new ScrollView(MainActivity.this);
    final TextView status = Ui.text(MainActivity.this,
        tr("Consultando más fuentes…", "Buscando mais fontes…", "Checking for more sources…"), 12, Ui.MUTED);
    final Map<String, TextView> rows = new LinkedHashMap<>();
    final List<JSONObject> options = new ArrayList<>();
    final JSONObject meta;
    final String id, title;

    SourcePicker(JSONObject meta, String id, String title) {
      this.meta = meta;
      this.id = id;
      this.title = title;
      LinearLayout content = Ui.column(MainActivity.this);
      content.setBackground(Ui.rounded(MainActivity.this, Ui.PANEL, 0, 15));
      content.setPadding(d(18), d(16), d(18), d(12));
      content.addView(Ui.text(MainActivity.this, "Elige una fuente", 13, Ui.ACCENT));
      content.addView(cinemaTitle(title, 24, 2));
      content.addView(status);
      Ui.space(content, 10);
      sourceScroll.setVerticalScrollBarEnabled(false);
      sourceScroll.addView(choices);
      content.addView(sourceScroll, new LinearLayout.LayoutParams(-1, -2));
      Ui.space(content, 7);
      TextView close = Ui.button(MainActivity.this, "Cancelar", dialog::dismiss);
      content.addView(close, new LinearLayout.LayoutParams(-2, d(44)));
      dialog.setContentView(content);
      dialog.show();
      Window window = dialog.getWindow();
      if (window != null) {
        window.setBackgroundDrawableResource(android.R.color.transparent);
        int width = getResources().getDisplayMetrics().widthPixels;
        window.setLayout(Math.min(d(620), width - d(48)), -2);
      }
    }

    void update(List<JSONObject> results) {
      List<JSONObject> merged = PlaybackRoutes.combineSources(results);
      Collections.sort(merged, PlaybackRoutes::compareSources);
      options.clear();
      options.addAll(merged);
      if (!dialog.isShowing()) return;
      boolean firstUpdate = rows.isEmpty();
      for (JSONObject source : options) {
        int kind = PlaybackRoutes.kind(source);
        String protocol = kind == PlaybackRoutes.DIRECT ? tr("Directo", "Direto", "Direct")
            : kind == PlaybackRoutes.TORRENT ? "Torrent" : I18n.get(MainActivity.this, "Externo");
        String name = source.optString("name", "").replace('\n', ' ').trim();
        String description = source.optString("title", source.optString("description", ""));
        String summary = (name + "  " + description).trim().replaceAll("\\s+", " ");
        if (summary.isEmpty()) summary = I18n.get(MainActivity.this, "Reproducir");
        JSONArray contributors = source.optJSONArray("_contributors");
        String providers = profileName(source.optString("_profile"));
        if (contributors != null && contributors.length() > 0) providers += " +" + contributors.length();
        String key = PlaybackRoutes.combinationKey(source);
        TextView entry = rows.get(key);
        if (entry == null) {
          entry = Ui.button(MainActivity.this, "", () -> {});
          rows.put(key, entry);
          entry.setBackground(Ui.buttonStyle(MainActivity.this, false, false));
          entry.setMaxLines(3);
          entry.setEllipsize(android.text.TextUtils.TruncateAt.END);
          LinearLayout.LayoutParams row = new LinearLayout.LayoutParams(-1, -2);
          row.bottomMargin = d(4);
          choices.addView(entry, row);
        }
        entry.setText(providers + "  ·  " + protocol + "\n" + summary);
        entry.setOnClickListener(view -> {
          dialog.dismiss();
          playSelection(meta, id, title, options, source);
        });
      }
      int height = Math.min(rows.size() * 70,
          Math.max(108, getResources().getConfiguration().screenHeightDp - 185));
      android.view.ViewGroup.LayoutParams size = sourceScroll.getLayoutParams();
      size.height = d(height);
      sourceScroll.setLayoutParams(size);
      if (firstUpdate && !rows.isEmpty()) rows.values().iterator().next().requestFocus();
    }

    void finished() {
      status.setVisibility(View.GONE);
    }
  }

  private void playSelection(JSONObject meta, String videoId, String title, List<JSONObject> options,
      JSONObject selected) {
    lastSelection = () -> chooseSource(meta, videoId, title, "", options, Collections.emptyList());
    if (isSaimo(meta)) {
      List<JSONObject> attempts = new ArrayList<>();
      attempts.add(selected);
      String group = bingeKey(selected);
      for (JSONObject source : options)
        if (source != selected && group.equals(bingeKey(source))) attempts.add(source);
      playSaimoAttempt(meta, videoId, title, attempts, 0);
    } else {
      saimoFallback = null;
      launch(meta, videoId, title, selected);
    }
  }

  private void playSaimoAttempt(JSONObject meta, String videoId, String title,
      List<JSONObject> options, int index) {
    saimoFallback = index + 1 < options.size()
        ? () -> playSaimoAttempt(meta, videoId, title, options, index + 1) : null;
    launch(meta, videoId, title, options.get(index));
  }

  private List<JSONObject> fetchStreams(JSONObject meta, String videoId, String profile) throws Exception {
    List<JSONObject> result = new ArrayList<>();
    JSONObject manifest = manifests.get(profile);
    if (manifest == null) {
      manifest = Api.fastManifest(profile);
      manifests.put(profile, manifest);
    }
    AddonDirectory.Provider provider = store.providerFor(profile);
    if (provider != null && !provider.ready(profile, manifest)) {
      throw new java.io.IOException("addon-configuration-required");
    }
    String type = meta.optString("type", "movie");
    String alias = EpisodeData.imdbVideo(meta, videoId);
    Exception originalFailure = null;
    if (Api.supports(manifest, "stream", type, videoId)) {
      try {
        appendSources(result, Api.fastGet(Api.path(profile, "stream", type, videoId, null)).optJSONArray("streams"), profile);
      } catch (Exception failure) {
        originalFailure = failure;
      }
    }
    if (result.isEmpty() && !alias.isEmpty() && !alias.equals(videoId)
        && Api.supports(manifest, "stream", type, alias)) {
      appendSources(result, Api.fastGet(Api.path(profile, "stream", type, alias, null)).optJSONArray("streams"), profile);
    } else if (result.isEmpty() && originalFailure != null) {
      throw originalFailure;
    }
    return result;
  }

  private void appendSources(List<JSONObject> target, JSONArray streams, String profile) {
    for (int i = 0; streams != null && i < Math.min(100, streams.length()); i++) {
      JSONObject source = streams.optJSONObject(i);
      if (source == null) continue;
      try {
        JSONObject tagged = new JSONObject(source.toString()).put("_profile", profile);
        if (PlaybackRoutes.kind(tagged) != PlaybackRoutes.UNSUPPORTED) target.add(tagged);
      } catch (JSONException ignored) { }
    }
  }

  private String bingeKey(JSONObject stream) {
    JSONObject hints = stream.optJSONObject("behaviorHints");
    String group = hints == null ? "" : hints.optString("bingeGroup");
    return group.isEmpty() ? "" : stream.optString("_profile") + "|" + group;
  }

  private void launch(JSONObject meta, String videoId, String title, JSONObject stream) {
    int route = PlaybackRoutes.kind(stream);
    if (route == PlaybackRoutes.EXTERNAL) {
      PlaybackRoutes.external(this, PlaybackRoutes.externalUrl(stream), title, store.playerMode(), true);
      return;
    }
    if (route == PlaybackRoutes.TORRENT) {
      if ("embedded".equals(store.engineMode())) {
        openVideo(meta, videoId, title, stream, null, true);
        return;
      }
      String endpoint = store.value("engine", PlaybackRoutes.LOCAL_SERVER);
      String url = PlaybackRoutes.torrent(endpoint, stream);
      if (!PlaybackRoutes.isWeb(url)) {
        Ui.dialog(this, "Fuente no compatible", "El complemento no proporcionó una URL reproducible.");
        return;
      }
      if ("internal".equals(store.playerMode())) {
        openExternalTorrent(meta, videoId, title, stream, url);
        return;
      }
      int token = generation, request = ++streamRequest;
      Ui.toast(this, "Comprobando…");
      Api.async(() -> Api.health(endpoint + "/settings"), (response, failure) -> {
        if (!current(token) || request != streamRequest) return;
        if (failure != null) {
          new AlertDialog.Builder(this).setTitle(I18n.get(this, "Motor de torrent no disponible"))
              .setMessage(I18n.get(this, "Comprueba la URL en Ajustes › Servidor."))
              .setPositiveButton(tr("Cambiar fuente", "Trocar fonte", "Change source"),
                  (dialog, which) -> { if (lastSelection != null) lastSelection.run(); })
              .setNegativeButton(I18n.get(this, "Cancelar"), null).show();
          return;
        }
        openExternalTorrent(meta, videoId, title, stream, url);
      });
      return;
    }
    if (route == PlaybackRoutes.DIRECT)
      openVideo(meta, videoId, title, stream, PlaybackRoutes.text(stream, "url"), false);
  }

  private void openExternalTorrent(JSONObject meta, String videoId, String title, JSONObject stream, String url) {
    try {
      JSONObject source = new JSONObject(stream.toString());
      source.remove("behaviorHints");
      openVideo(meta, videoId, title, source, url, true);
    } catch (JSONException ignored) { }
  }

  private void openVideo(JSONObject meta, String videoId, String title, JSONObject playback,
      String url, boolean torrent) {
    String playerMode = store.playerMode();
    if (!isSaimo(meta) && url != null && !"internal".equals(playerMode) && PlaybackRoutes.requestHeaders(playback).length() == 0) {
      PlaybackRoutes.external(this, url, title, playerMode, false);
      return;
    }
    if (!isSaimo(meta) && url != null && !"internal".equals(playerMode))
      Ui.toast(this, tr("Esta fuente requiere el reproductor integrado.",
          "Esta fonte usa o player integrado.", "This source uses the built-in player."));
    JSONObject next = nextEpisode(meta, videoId);
    nextVideo = next == null ? "" : next.optString("id");
    nextTitle = next == null ? "" : next.optString("title", next.optString("name", I18n.get(this, "Episodio")));
    nextMeta = meta;
    binge = bingeKey(playback);
    Intent intent = new Intent(this, PlayerActivity.class);
    intent.putExtra("url", url);
    intent.putExtra("title", title);
    intent.putExtra("art", artwork(meta));
    intent.putExtra("logo", PlaybackRoutes.text(meta, "logo"));
    intent.putExtra("provider", profileName(playback.optString("_profile")));
    intent.putExtra("videoId", videoId);
    intent.putExtra("stream", playback.toString());
    intent.putExtra("torrent", torrent);
    intent.putExtra("embeddedTorrent", torrent && url == null);
    intent.putExtra("next", nextTitle);
    boolean linear = "live".equals(meta.optString("type")) || "radio".equals(meta.optString("type"));
    if (!linear) intent.putExtra("history", compact(meta).toString());
    intent.putExtra("linear", linear);
    intent.putExtra("tryBackup", isSaimo(meta) && saimoFallback != null);
    intent.putExtra("subtitleType", meta.optString("type", "movie"));
    intent.putExtra("subtitleId", EpisodeData.imdbVideo(meta, videoId));
    startActivityForResult(intent, 24);
  }

  private JSONObject nextEpisode(JSONObject meta, String videoId) {
    JSONArray list = meta.optJSONArray("videos");
    if (list == null) return null;
    List<JSONObject> episodes = new ArrayList<>();
    for (int i = 0; i < list.length(); i++) {
      JSONObject episode = list.optJSONObject(i);
      if (episode != null && !episode.optString("id").isEmpty()) episodes.add(episode);
    }
    Collections.sort(episodes, (a, b) -> {
      int season = Integer.compare(a.optInt("season", 1), b.optInt("season", 1));
      return season == 0 ? Integer.compare(a.optInt("episode"), b.optInt("episode")) : season;
    });
    for (int i = 0; i + 1 < episodes.size(); i++) {
      if (videoId.equals(episodes.get(i).optString("id"))) {
        JSONObject next = episodes.get(i + 1);
        long date = releaseTime(next.optString("released"));
        return date > System.currentTimeMillis() ? null : next;
      }
    }
    return null;
  }

  @Override
  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (request == 25 && result == RESULT_OK && data != null && data.getData() != null) {
      Intent video = new Intent(this, PlayerActivity.class);
      video.putExtra("url", data.getData().toString());
      video.putExtra("videoId", data.getData().toString());
      video.putExtra("title", tr("Vídeo local", "Vídeo local", "Local video"));
      video.setData(data.getData());
      video.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      startActivity(video);
      return;
    }
    if (request != 24) return;
    if (result == PlayerActivity.TRY_BACKUP && saimoFallback != null) {
      saimoFallback.run();
      return;
    }
    if (result == PlayerActivity.CHANGE_SOURCE && lastSelection != null) lastSelection.run();
    if (result == RESULT_OK && nextMeta != null && !nextVideo.isEmpty()) resumeNext();
  }

  private void resumeNext() {
    JSONObject remembered = nextMeta;
    String videoId = nextVideo, title = nextMeta.optString("name") + " — " + nextTitle, group = binge;
    if (remembered.optJSONArray("videos") != null) {
      streams(remembered, videoId, title, group);
      return;
    }
    int token = generation;
    Api.async(() -> resolveMeta(remembered), (resolved, error) -> {
      if (current(token)) streams(resolved == null ? remembered : resolved, videoId, title, group);
    });
  }

  private JSONObject compact(JSONObject meta) {
    JSONObject copy = new JSONObject();
    try {
      for (String key : new String[] {"id", "type", "name", "poster", "background", "logo", "year", "releaseInfo", "_addon", "imdb_id", "imdbId", "imdbID", "imdb", "_saimoName", "_saimoLetter", "_saimoChunk"})
        if (meta.has(key)) copy.put(key, meta.get(key));
    } catch (JSONException ignored) { }
    return copy;
  }

  private long releaseTime(String value) {
    if (value.length() < 10) return 0;
    java.text.SimpleDateFormat format = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
    format.setLenient(false);
    try {
      return format.parse(value.substring(0, 10)).getTime();
    } catch (java.text.ParseException error) {
      return 0;
    }
  }

  private void calendar() {
    heading("Calendario", "Próximos episodios de tus series guardadas.");
    JSONArray saved = store.array("favorites");
    List<JSONObject> episodes = new ArrayList<>();
    long today = System.currentTimeMillis() - 86400000L;
    for (int i = 0; i < saved.length(); i++) {
      JSONObject meta = saved.optJSONObject(i);
      if (meta == null) continue;
      JSONArray videos = meta.optJSONArray("videos");
      if (videos == null) continue;
      for (int j = 0; j < videos.length(); j++) {
        JSONObject video = videos.optJSONObject(j);
        if (video != null && releaseTime(video.optString("released")) >= today) {
          try { episodes.add(new JSONObject().put("video", video).put("meta", meta)); }
          catch (JSONException ignored) { }
        }
      }
    }
    Collections.sort(episodes, (a, b) -> Long.compare(
        releaseTime(a.optJSONObject("video").optString("released")),
        releaseTime(b.optJSONObject("video").optString("released"))));
    if (episodes.isEmpty()) {
      notice(body, "Sin próximos estrenos", "Guarda series con fechas de próximos episodios en tu biblioteca.");
    }
    java.text.DateFormat dates = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, I18n.locale(this));
    for (int i = 0; i < Math.min(40, episodes.size()); i++) {
      JSONObject entry = episodes.get(i), video = entry.optJSONObject("video"), meta = entry.optJSONObject("meta");
      String date = dates.format(new Date(releaseTime(video.optString("released"))));
      body.addView(Ui.button(this, date + "  ·  " + meta.optString("name") + "  ·  "
          + video.optString("title", video.optString("name")), () -> showDetail(meta)));
      Ui.space(body, 8);
    }
  }

  private void backFromDetail() {
    if ("Explorar".equals(detailOrigin) && searchQuery != null) search(searchQuery);
    else if ("Explorar".equals(detailOrigin) && exploreType != null) filtered(exploreType);
    else show(detailOrigin);
  }

  void confirmExit() {
    new AlertDialog.Builder(this).setTitle(I18n.get(this, "Salir de Órbita TV"))
        .setNegativeButton(I18n.get(this, "Cancelar"), null)
        .setPositiveButton(I18n.get(this, "Salir"), (dialog, which) -> finish()).show();
  }

  @Override
  public void onBackPressed() {
    if ("Detalle".equals(page)) backFromDetail();
    else if (!"Inicio".equals(page)) show("Inicio");
    else confirmExit();
  }
}
