package tv.orbita.app;

import android.app.AlertDialog;
import android.content.Intent;
import android.provider.Settings;
import android.view.View;
import android.widget.*;

final class TvSettings {
  private final MainActivity activity;
  private final Store store;
  private final LinearLayout body;
  private final Runnable redraw;
  private LinearLayout content;
  private int selected;

  TvSettings(MainActivity activity, Store store, LinearLayout body, Runnable redraw) {
    this.activity = activity;
    this.store = store;
    this.body = body;
    this.redraw = redraw;
  }

  private String t(String es, String pt, String en) {
    return Ui.tr(activity, es, pt, en);
  }

  void show(int tab) {
    body.addView(Ui.title(activity, t("Configuración", "Configurações", "Settings"), 27));
    Ui.space(body, 16);
    LinearLayout bar = Ui.row(activity);
    String[] titles = {
      t("General", "Geral", "General"), t("Subtítulos", "Legendas", "Subtitles"),
      t("Audio", "Áudio", "Audio"), t("Reproducción", "Reprodução", "Playback"),
      t("Servidor", "Servidor", "Server"), t("Acerca de", "Sobre", "About")
    };
    for (int i = 0; i < titles.length; i++) {
      int index = i;
      TextView item = Ui.button(activity, titles[i], () -> {
        activity.settingsTab = index;
        select(index, bar);
      });
      item.setTextSize(13);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
      lp.rightMargin = Ui.d(activity, 6);
      bar.addView(item, lp);
    }
    HorizontalScrollView scroll = new HorizontalScrollView(activity);
    scroll.setHorizontalScrollBarEnabled(false);
    scroll.addView(bar);
    body.addView(scroll);
    Ui.space(body, 18);
    content = Ui.column(activity);
    content.setPadding(Ui.d(activity, 16), 0, Ui.d(activity, 16), Ui.d(activity, 12));
    content.setBackground(Ui.bg(Ui.PANEL, 0));
    body.addView(content);
    select(tab, bar);
  }

  private void select(int tab, LinearLayout bar) {
    selected = tab;
    for (int i = 0; i < bar.getChildCount(); i++)
      Ui.active((TextView) bar.getChildAt(i), i == selected);
    content.removeAllViews();
    switch (selected) {
      case 0: general(); break;
      case 1: subtitles(); break;
      case 2: audio(); break;
      case 3: playback(); break;
      case 4: server(); break;
      case 5: about(); break;
      default: break;
    }
  }

  private LinearLayout row(String label) {
    LinearLayout line = Ui.row(activity);
    line.setMinimumHeight(Ui.d(activity, 54));
    TextView title = Ui.title(activity, label, 15);
    LinearLayout.LayoutParams titleSize = new LinearLayout.LayoutParams(0, -2, 1);
    titleSize.rightMargin = Ui.d(activity, 20);
    line.addView(title, titleSize);
    content.addView(line, new LinearLayout.LayoutParams(-1, -2));
    return line;
  }

  private void section(String label) {
    Ui.space(content, 17);
    content.addView(Ui.text(activity, label, 13, Ui.ACCENT));
    Ui.space(content, 4);
  }

  private void note(String text) {
    TextView explanation = Ui.text(activity, text, 13, Ui.MUTED);
    explanation.setPadding(0, Ui.d(activity, 7), 0, Ui.d(activity, 11));
    content.addView(explanation);
  }

  private void confirm(String title, Runnable action) {
    new AlertDialog.Builder(activity).setTitle(title)
        .setNegativeButton(I18n.get(activity, "Cancelar"), null)
        .setPositiveButton(I18n.get(activity, "Entendido"), (dialog, index) -> action.run()).show();
  }

  private void toggle(String label, String key, boolean fallback) {
    toggle(label, key, fallback, () -> {});
  }

  private void toggle(String label, String key, boolean fallback, Runnable onChange) {
    LinearLayout line = row(label);
    Switch control = new Switch(activity);
    control.setContentDescription(label);
    control.setTextColor(Ui.TEXT);
    control.setMinHeight(Ui.d(activity, 44));
    control.setMinWidth(Ui.d(activity, 90));
    control.setFocusable(true);
    control.setBackground(Ui.focus());
    control.setChecked(store.flag(key, fallback));
    control.setOnCheckedChangeListener((view, checked) -> {
      store.set(key, checked);
      onChange.run();
    });
    line.addView(control);
  }

  private void choose(String label, String key, String fallback, String[] values, String[] names,
      boolean rebuild) {
    LinearLayout line = row(label);
    int current = Math.max(0, java.util.Arrays.asList(values).indexOf(store.value(key, fallback)));
    TextView button = Ui.button(activity, names[current], () -> {});
    button.setContentDescription(label + " · " + names[current]);
    button.setOnClickListener(view -> new AlertDialog.Builder(activity).setTitle(label)
        .setSingleChoiceItems(names,
            Math.max(0, java.util.Arrays.asList(values).indexOf(store.value(key, fallback))),
            (dialog, index) -> {
              store.set(key, values[index]);
              dialog.dismiss();
              if (rebuild) redraw.run();
              else {
                button.setText(names[index]);
                button.setContentDescription(label + " · " + names[index]);
              }
            })
        .setNegativeButton(I18n.get(activity, "Cancelar"), null).show());
    line.addView(button);
  }

  private void step(String label, String key, int fallback, int min, int max, int step, String unit) {
    LinearLayout line = row(label);
    TextView value = Ui.title(activity, store.number(key, fallback) + unit, 15);
    value.setGravity(android.view.Gravity.CENTER);
    Runnable decrease = () -> adjust(value, key, fallback, min, max, -step, unit);
    Runnable increase = () -> adjust(value, key, fallback, min, max, step, unit);
    TextView minus = Ui.button(activity, "−", decrease);
    TextView plus = Ui.button(activity, "+", increase);
    minus.setContentDescription(t("Reducir ", "Diminuir ", "Decrease ") + label);
    plus.setContentDescription(t("Aumentar ", "Aumentar ", "Increase ") + label);
    line.addView(minus);
    line.addView(value, new LinearLayout.LayoutParams(Ui.d(activity, 66), -2));
    line.addView(plus);
  }

  private void adjust(TextView label, String key, int fallback, int min, int max, int step, String unit) {
    int value = Math.min(max, Math.max(min, store.number(key, fallback) + step));
    store.set(key, value);
    label.setText(value + unit);
  }

  private void general() {
    section(t("Interfaz", "Interface", "Interface"));
    choose(t("Idioma", "Idioma", "Language"), "lang", I18n.language(activity),
        new String[] {"pt", "en", "es"}, new String[] {"Português (Brasil)", "English", "Español"}, true);
    choose(t("Tema", "Tema", "Theme"), "theme", "orbit", new String[] {"orbit", "violet", "night"},
        new String[] {t("Órbita", "Órbita", "Orbit"), t("Violeta", "Violeta", "Violet"), t("Noche", "Noite", "Night")}, true);
    toggle(t("Difuminar imágenes de episodios pendientes", "Desfocar imagens de episódios não assistidos",
        "Blur artwork for unwatched episodes"), "blurEpisodes", false);
    toggle(t("Mostrar nombres en el catálogo", "Mostrar nomes no catálogo", "Show catalog titles"), "posterNames", true);
    toggle(t("Mostrar estadísticas al cargar", "Mostrar estatísticas ao carregar", "Show loading statistics"), "stats", true);
    toggle(t("Mostrar hora en el reproductor", "Mostrar relógio no player", "Show clock in player"), "clock", false);
    toggle(t("Limitar subtítulos a los idiomas preferidos", "Limitar legendas aos idiomas preferidos",
        "Limit subtitles to preferred languages"), "preferredOnly", false);
    section(t("Dispositivo", "Dispositivo", "Device"));
    toggle(t("Guardar informes de fallos localmente", "Guardar relatórios de falhas no aparelho",
        "Save failure reports on this device"), "diagnostics", false,
        () -> { if (!store.flag("diagnostics", false)) store.set("lastFailure", ""); });
    content.addView(Ui.button(activity, "Borrar historial y progreso",
        () -> confirm(I18n.get(activity, "Borrar historial"), () -> {
          store.clearHistory();
          Ui.toast(activity, "Historial eliminado");
        })));
    Ui.space(content, 10);
  }

  private void language(String label, String key, String fallback) {
    choose(label, key, fallback, new String[] {"", "pt", "en", "es", "fr", "de", "it", "ja", "ko"},
        new String[] {t("Ninguno", "Nenhum", "None"), "Português", "English", "Español", "Français", "Deutsch", "Italiano", "日本語", "한국어"}, false);
  }

  private void subtitles() {
    section(t("Idiomas", "Idiomas", "Languages"));
    language(t("Idioma preferido", "Idioma preferido", "Preferred language"), "subPrimary", "");
    language(t("Idioma secundario", "Idioma secundário", "Secondary language"), "subSecondary", "");
    toggle(t("Selección automática de subtítulos", "Seleção automática de legendas", "Automatically select subtitles"), "subAuto", true);
    section(t("Apariencia", "Aparência", "Appearance"));
    step(t("Tamaño", "Tamanho", "Size"), "subSize", 100, 50, 200, 10, "%");
    step(t("Altura desde abajo", "Altura a partir da base", "Height above bottom"), "subHeight", 5, 0, 40, 5, "%");
    colors(t("Color del texto", "Cor do texto", "Text color"), "subText", "white", false);
    colors(t("Color del fondo", "Cor do fundo", "Background color"), "subBg", "transparent", true);
    colors(t("Color del contorno", "Cor do contorno", "Outline color"), "subEdge", "black", true);
    toggle(t("Negrita", "Negrito", "Bold"), "subBold", false);
    note(t("Se aplica a subtítulos de texto compatibles con el reproductor integrado.",
        "Aplica-se a legendas de texto compatíveis com o player integrado.",
        "Applies to supported text subtitles in the built-in player."));
  }

  private void colors(String label, String key, String fallback, boolean transparency) {
    String[] keys = {"white", "black", "yellow", "cyan", "transparent"};
    String[] values = {t("Blanco", "Branco", "White"), t("Negro", "Preto", "Black"),
      t("Amarillo", "Amarelo", "Yellow"), t("Cian", "Ciano", "Cyan"), t("Transparente", "Transparente", "Transparent")};
    choose(label, key, fallback, java.util.Arrays.copyOf(keys, transparency ? 5 : 4),
        java.util.Arrays.copyOf(values, transparency ? 5 : 4), false);
  }

  private void audio() {
    section(t("Idiomas", "Idiomas", "Languages"));
    language(t("Idioma preferido", "Idioma preferido", "Preferred language"), "audioPrimary", "");
    language(t("Idioma secundario", "Idioma secundário", "Secondary language"), "audioSecondary", "");
    note(t("El reproductor integrado usa la primera preferencia disponible en cada archivo.",
        "O player integrado usa a primeira preferência disponível em cada arquivo.",
        "The built-in player uses the first preferred language available in each file."));
  }

  private void playback() {
    section(t("Controles", "Controles", "Controls"));
    step(t("Retroceso y avance", "Retrocesso e avanço", "Skip backward and forward"), "jump", 10, 5, 60, 5, " s");
    toggle(t("Reproducir automáticamente el siguiente episodio", "Reproduzir automaticamente o próximo episódio",
        "Autoplay the next episode"), "autoplay", true);
    step(t("Aviso del próximo episodio", "Aviso do próximo episódio", "Next episode notice"),
        "nextNotice", 35, 5, 90, 5, " s");
    section(t("Avanzado", "Avançado", "Advanced"));
    choose(t("Reproductor predeterminado", "Player padrão", "Default player"), "player", store.playerMode(),
        new String[] {"internal", "vlc", "chooser"},
        new String[] {"ExoPlayer", "VLC", t("Externo", "Externo", "External")}, false);
    toggle(t("Ajustar frecuencia a los FPS", "Ajustar frequência aos FPS", "Match display refresh rate"),
        "matchRate", false);
    note(t("Android 11 o superior, si se detectan los FPS. El televisor decide si cambia de modo.",
        "Android 11 ou superior, se os FPS forem detectados. A TV decide a troca de modo.",
        "Android 11 or later when the frame rate is detected. The TV decides whether to switch modes."));
    content.addView(Ui.button(activity,
        t("Decodificación por hardware y passthrough", "Decodificação por hardware e passthrough",
            "Hardware decoding and passthrough"),
        () -> Ui.dialog(activity, t("Configuración del reproductor", "Configuração do player", "Player settings"),
            t("ExoPlayer usa los códecs que ofrece Android. Para forzar la decodificación o gestionar passthrough, selecciona VLC y ajusta esas opciones dentro de VLC.",
              "O ExoPlayer usa os codecs disponíveis no Android. Para forçar a decodificação ou configurar passthrough, selecione VLC e ajuste essas opções no próprio VLC.",
              "ExoPlayer uses the decoders available on Android. To force a decoder or configure passthrough, select VLC and configure those options in VLC."))));
    note(t("Con VLC, las preferencias de pistas, apariencia y siguiente episodio dependen de VLC.",
        "Com VLC, preferências de faixas, aparência e próximo episódio dependem do VLC.",
        "Track preferences, appearance, and next-episode behavior depend on VLC when using it."));
  }

  private void server() {
    section(t("Perfiles de proveedores", "Perfis de provedores", "Provider profiles"));
    LinearLayout profile = row(t("Perfil activo", "Perfil ativo", "Active profile"));
    profile.addView(Ui.button(activity, activity.profileModeLabel(), () -> activity.chooseProfile(redraw)));
    content.addView(Ui.button(activity, t("Administrar complementos", "Gerenciar add-ons", "Manage add-ons"),
        activity::openAddons));
    section(t("Motor de torrent", "Motor de torrent", "Torrent engine"));
    choose(t("Modo de torrent", "Modo de torrent", "Torrent mode"), "engineMode", store.defaultEngineMode(),
        new String[] {"embedded", "external"},
        new String[] {t("Integrado", "Integrado", "Built-in"), t("Servidor externo", "Servidor externo", "External server")},
        true);
    if ("external".equals(store.engineMode())) externalServer();
    else {
      choose(t("Búfer inicial en disco", "Buffer inicial em disco", "Initial disk buffer"),
          "torrentBufferMiB", "auto", new String[] {"auto", "10", "32", "64"},
          new String[] {t("Automático", "Automático", "Automatic"), "10 MiB", "32 MiB", "64 MiB"}, false);
      note(t("Un búfer mayor da más margen al vídeo y demora más en arrancar. Se ajusta al espacio disponible.",
          "Um buffer maior dá mais margem ao vídeo e demora mais para iniciar. Ele se ajusta ao espaço disponível.",
          "A larger buffer gives the video more headroom and takes longer to start. It adjusts to free disk space."));
    }
    choose(t("Perfil de espera de torrent", "Perfil de espera de torrent", "Torrent startup profile"),
        "torrentProfile", "standard", new String[] {"standard", "smooth", "fast", "ultra"},
        new String[] {t("Estándar · 60 s", "Padrão · 60 s", "Standard · 60 s"), t("Suave · 90 s", "Suave · 90 s", "Smooth · 90 s"),
          t("Rápido · 40 s", "Rápido · 40 s", "Fast · 40 s"), t("Ultrarrápido · 25 s", "Ultrarrápido · 25 s", "Ultra fast · 25 s")}, false);
  }

  private void externalServer() {
    LinearLayout address = row(t("URL del servidor", "URL do servidor", "Server URL"));
    TextView url = Ui.button(activity, store.value("engine", PlaybackRoutes.LOCAL_SERVER), () -> {});
    url.setMaxWidth(Ui.d(activity, 210));
    url.setSingleLine();
    url.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
    url.setOnClickListener(view -> editServer(url));
    address.addView(url);
    TextView status = Ui.text(activity, t("Estado sin comprobar", "Status não verificado", "Status not checked"),
        13, Ui.MUTED);
    content.addView(status);
    content.addView(Ui.button(activity, "Comprobar conexión", () -> {
      String endpoint = store.value("engine", PlaybackRoutes.LOCAL_SERVER);
      status.setText(I18n.get(activity, "Comprobando…"));
      Api.async(() -> Api.health(endpoint + "/settings"), (response, error) -> {
        if (!endpoint.equals(store.value("engine", PlaybackRoutes.LOCAL_SERVER))) return;
        status.setText(error == null
            ? t("Servidor conectado", "Servidor conectado", "Server connected")
            : t("Servidor no disponible", "Servidor indisponível", "Server unavailable"));
      });
    }));
    note(t("El motor externo decide si sigue en segundo plano y gestiona sus conexiones P2P. 127.0.0.1 apunta a esta TV.",
        "O motor externo define a execução em segundo plano e gerencia suas conexões P2P. 127.0.0.1 aponta para esta TV.",
        "The external engine controls background operation and its P2P connections. 127.0.0.1 points to this TV."));
  }

  private void editServer(TextView button) {
    EditText field = new EditText(activity);
    field.setSingleLine();
    field.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
    field.setText(store.value("engine", PlaybackRoutes.LOCAL_SERVER));
    AlertDialog dialog = new AlertDialog.Builder(activity)
        .setTitle(t("URL del motor de torrent", "URL do motor de torrent", "Torrent engine URL"))
        .setView(field).setNegativeButton(I18n.get(activity, "Cancelar"), null)
        .setPositiveButton(t("Guardar", "Salvar", "Save"), null).create();
    dialog.setOnShowListener(ignored -> dialog.getButton(-1).setOnClickListener(view -> {
      try {
        String url = PlaybackRoutes.server(field.getText().toString());
        store.set("engine", url);
        button.setText(url);
        dialog.dismiss();
      } catch (Exception e) {
        field.setError(t("Introduce una URL HTTP o HTTPS", "Digite uma URL HTTP ou HTTPS", "Enter an HTTP or HTTPS URL"));
      }
    }));
    dialog.show();
    field.requestFocus();
  }

  private void about() {
    section("Órbita TV Pro · 2.7.0");
    note(t("Aplicación nativa para Google TV y Android TV. Los perfiles, la biblioteca y los ajustes se guardan en la TV.",
        "Aplicativo nativo para Google TV e Android TV. Perfis, biblioteca e ajustes ficam na TV.",
        "Native app for Google TV and Android TV. Profiles, library, and settings stay on the TV."));
    content.addView(Ui.button(activity, t("Ver último diagnóstico", "Ver último diagnóstico", "View latest diagnostics"),
        () -> {
          String failure = store.value("lastFailure", "");
          Ui.dialog(activity, t("Diagnóstico local", "Diagnóstico local", "Local diagnostics"),
              failure.isEmpty() ? t("Sin fallos guardados", "Nenhuma falha salva", "No saved failures") : failure);
        }));
    Ui.space(content, 9);
    content.addView(Ui.button(activity, "Salir", () -> activity.confirmExit()));
    Ui.space(content, 10);
  }
}
