(function (root) {
  'use strict';

  var defaults = {
    lang: 'es',
    theme: 'orbit',
    blurEpisodes: false,
    posterNames: true,
    stats: true,
    clock: false,
    preferredOnly: false,
    diagnostics: false,
    subPrimary: '',
    subSecondary: '',
    subAuto: true,
    subSize: 100,
    subHeight: 5,
    subText: 'white',
    subBg: 'transparent',
    subEdge: 'black',
    subBold: false,
    audioPrimary: '',
    audioSecondary: '',
    jump: 10,
    autoplay: true,
    nextNotice: 35,
    player: 'internal',
    matchRate: false,
    engineMode: 'embedded',
    torrentBufferMiB: 'auto',
    torrentProfile: 'standard',
    engine: 'http://127.0.0.1:11470',
    cinemeta: true
  };
  var prefs = Object.assign({}, defaults),
    tab = 0,
    callback = function () {};
  try {
    prefs = Object.assign(prefs, JSON.parse(localStorage.getItem('spl_preferences') || '{}'));
  } catch (e) {}
  try {
    if (root.SPN && SPN.settings) prefs = Object.assign(prefs, JSON.parse(SPN.settings()));
  } catch (e) {}
  function get(k, d) {
    return prefs[k] == null ? d : prefs[k];
  }
  function esc(s) {
    return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) {
      return {
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
      }[c];
    });
  }
  var languages = [['', 'Ninguno'], ['pt', 'Português'], ['en', 'English'], ['es', 'Español'], ['fr', 'Français'], ['de', 'Deutsch'], ['it', 'Italiano'], ['ja', '日本語'], ['ko', '한국어']];
  var colors = [['white', 'Blanco'], ['black', 'Negro'], ['yellow', 'Amarillo'], ['cyan', 'Cian'], ['transparent', 'Transparente']];
  var tabs = ['General', 'Subtítulos', 'Audio', 'Reproducción', 'Servidor', 'Acerca de'];
  var groups = [[['lang', 'Idioma', [['pt', 'Português (Brasil)'], ['en', 'English'], ['es', 'Español']]], ['theme', 'Tema', [['orbit', 'Glass Aurora'], ['violet', 'Violeta'], ['night', 'Noche']]], ['blurEpisodes', 'Difuminar episodios pendientes'], ['posterNames', 'Mostrar nombres en el catálogo'], ['stats', 'Mostrar estadísticas al cargar'], ['clock', 'Mostrar hora en el reproductor'], ['preferredOnly', 'Limitar subtítulos a los idiomas preferidos'], ['diagnostics', 'Guardar informes de fallos localmente']], [['subPrimary', 'Idioma preferido', languages], ['subSecondary', 'Idioma secundario', languages], ['subAuto', 'Selección automática de subtítulos'], ['subSize', 'Tamaño de subtítulos', [50, 200, 10, '%']], ['subHeight', 'Altura desde abajo', [0, 40, 5, '%']], ['subText', 'Color del texto', colors.slice(0, 4)], ['subBg', 'Color del fondo', colors], ['subEdge', 'Color del contorno', colors], ['subBold', 'Negrita']], [['audioPrimary', 'Idioma preferido', languages], ['audioSecondary', 'Idioma secundario', languages]], [['jump', 'Retroceso y avance', [5, 60, 5, ' s']], ['autoplay', 'Reproducir automáticamente el siguiente episodio'], ['nextNotice', 'Aviso del próximo episodio', [5, 90, 5, ' s']], ['player', 'Reproductor predeterminado', [['internal', 'ExoPlayer'], ['vlc', 'VLC'], ['chooser', 'Externo']]], ['matchRate', 'Ajustar frecuencia a los FPS']], [['cinemeta', 'Fichas y búsqueda de Cinemeta'], ['engineMode', 'Modo de torrent', [['embedded', 'Integrado'], ['external', 'Servidor externo']]], ['torrentBufferMiB', 'Búfer inicial en disco', [['auto', 'Automático'], ['10', '10 MiB'], ['32', '32 MiB'], ['64', '64 MiB']]], ['torrentProfile', 'Perfil de espera de torrent', [['standard', 'Estándar · 60 s'], ['smooth', 'Suave · 90 s'], ['fast', 'Rápido · 40 s'], ['ultra', 'Ultrarrápido · 25 s']]]], []];
  function write(key, value) {
    var changes = {};
    changes[key] = value;
    if (root.SPN && SPN.saveSettings) {
      var result = JSON.parse(SPN.saveSettings(JSON.stringify(changes)));
      if (result.error) throw new Error(result.error);
      prefs = Object.assign(prefs, result);
    } else prefs[key] = value;
    try {
      localStorage.setItem('spl_preferences', JSON.stringify(prefs));
    } catch (e) {}
    callback(prefs);
    scheduleTranslation();
  }
  function render() {
    var host = document.getElementById('orbitaSettings');
    if (!host) return;
    var webos = !!root.SmartWebOS;
    var html = '<h2>Configuración de Ónix</h2><div class="settings-tabs">' + tabs.map(function (t, i) {
      return '<button class="f pill' + (tab === i ? ' selected' : '') + '" data-pref-tab="' + i + '">' + esc(t) + '</button>';
    }).join('') + '</div><div class="preference-rows">';
    groups[tab].forEach(function (row) {
      var key = row[0],
        spec = row[2],
        value = get(key, defaults[key]),
        control = '';
      var unsupported = webos && ['player', 'matchRate', 'engineMode', 'torrentBufferMiB', 'torrentProfile', 'stats', 'diagnostics'].indexOf(key) >= 0;
      if (unsupported) {
        control = '<span class="setting-note">' + (key === 'player' ? 'Reproductor de LG' : key === 'engineMode' ? 'Motor HTTP externo' : 'Gestionado por Android / motor externo') + '</span>';
      } else if (!spec) {
        control = '<button class="f pill pref-toggle" data-pref-key="' + key + '">' + (value ? 'Activado' : 'Desactivado') + '</button>';
      } else if (typeof spec[0] === 'number') {
        control = '<button class="f pill" data-pref-step="' + key + '" data-delta="-' + spec[2] + '">−</button><b>' + esc(value) + spec[3] + '</b><button class="f pill" data-pref-step="' + key + '" data-delta="' + spec[2] + '">＋</button>';
      } else {
        var option = spec.filter(function (o) {
          return o[0] === value;
        })[0] || spec[0];
        control = '<button class="f pill" data-pref-key="' + key + '">' + esc(option[1]) + ' ›</button>';
      }
      html += '<div class="pref-row"><span>' + esc(row[1]) + '</span><div class="pref-control">' + control + '</div></div>';
    });
    if (tab === 0) html += '<button class="f pill" data-pref-action="clear">Borrar historial y progreso</button>';
    if (tab === 1) html += '<p class="setting-note">Se aplica a subtítulos de texto compatibles con el reproductor. En LG, las opciones disponibles dependen del firmware y de las pistas del archivo.</p>';
    if (tab === 2) html += '<p class="setting-note">Se usa el primer idioma preferido disponible en cada archivo.</p>';
    if (tab === 3) html += '<p class="setting-note">Los códecs y passthrough dependen del dispositivo. Para forzar decodificación o configurar passthrough en Android, elige VLC y ajusta esas opciones dentro de VLC. El siguiente episodio automático depende del reproductor seleccionado.</p>';
    if (tab === 4) {
      html += '<div class="edit-actions"><button class="f pill" data-pref-action="profiles">Cambiar perfil</button><button class="f pill" data-pref-action="addons">Administrar complementos</button></div>';
      if (webos || get('engineMode') === 'external') html += '<label>URL del motor externo<input id="prefEngine" class="f" autocomplete="off" value="' + esc(webos ? JSON.parse(localStorage.getItem('spl_webosEngine') || '""') : get('engine')) + '" placeholder="https://fonte.example.invalid"></label><button class="f pill" data-pref-action="engine">Guardar servidor</button><button class="f pill" data-pref-action="check">Comprobar conexión</button><p class="setting-note">127.0.0.1 apunta a este dispositivo. El servidor externo decide la ejecución en segundo plano y sus conexiones P2P.</p>';
      html += '<p class="setting-note">Un búfer mayor ofrece más margen al vídeo y demora más en arrancar. El modo integrado ajusta el búfer al almacenamiento disponible.</p>';
    }
    if (tab === 5) html += '<h3>Ónix Play · 1.8.0 Cinema Premium</h3><p class="setting-note">Perfiles y ajustes guardados en este dispositivo. Android: Media3/ExoPlayer y motor torrent integrado. LG: reproductor webOS y motor HTTP externo para torrents.</p><button class="f pill" data-pref-action="diagnostic">Ver último diagnóstico</button>';
    host.innerHTML = html + '</div>';
  }
  document.addEventListener('click', function (event) {
    var b = event.target.closest && event.target.closest('.f');
    if (!b) return;
    if (b.dataset.prefTab !== undefined) {
      tab = Number(b.dataset.prefTab);
      render();
      document.querySelector('[data-pref-tab="' + tab + '"]').focus();
      return;
    }
    var key = b.dataset.prefKey || b.dataset.prefStep;
    if (key) {
      var row;
      groups.forEach(function (g) {
        g.forEach(function (r) {
          if (r[0] === key) row = r;
        });
      });
      if (!row) return;
      var spec = row[2],
        value = get(key, defaults[key]);
      if (!spec) value = !value;else if (typeof spec[0] === 'number') value = Math.max(spec[0], Math.min(spec[1], Number(value) + Number(b.dataset.delta)));else {
        var i = spec.findIndex(function (o) {
          return o[0] === value;
        });
        value = spec[(i + 1) % spec.length][0];
      }
      try {
        write(key, value);
        render();
        var replacement = document.querySelector('[data-pref-key="' + key + '"]') || document.querySelector('[data-pref-step="' + key + '"][data-delta="' + b.dataset.delta + '"]');
        if (replacement) replacement.focus();
      } catch (error) {
        root.__smartError && root.__smartError(error.message);
      }
      return;
    }
    if (b.dataset.prefAction) root.__smartSettingsAction && root.__smartSettingsAction(b.dataset.prefAction);
  });
  var translationTimer, observer;
  function translated(text) {
    var lang = get('lang', 'es'),
      dictionary = root.SmartTranslations || {};
    if (lang === 'es') return text;
    var item = dictionary[text];
    if (item) return item[lang === 'pt' ? 0 : 1];
    var match = /^(Todos los canales|Temporada)(.*)$/.exec(text);
    if (match && dictionary[match[1]]) return dictionary[match[1]][lang === 'pt' ? 0 : 1] + match[2];
    return text;
  }
  function translateDOM() {
    if (observer) observer.disconnect();
    var walker = document.createTreeWalker(document.body, 4, null, false),
      node;
    while (node = walker.nextNode()) {
      var parent = node.parentElement;
      if (!parent || parent.closest('script,style,.nm,.tt,#dTitle,#dPlot,#sourceTitle,#osdTitle,.addon-entry strong,.provider-card strong')) continue;
      if (node.__smartOriginal === undefined) node.__smartOriginal = node.nodeValue;
      var original = node.__smartOriginal,
        trimmed = original.trim();
      if (trimmed) node.nodeValue = original.replace(trimmed, translated(trimmed));
    }
    if (observer) observer.observe(document.body, {
      childList: true,
      subtree: true,
      characterData: true
    });
  }
  function scheduleTranslation() {
    clearTimeout(translationTimer);
    translationTimer = setTimeout(translateDOM, 25);
  }
  if (root.MutationObserver) {
    observer = new MutationObserver(scheduleTranslation);
    observer.observe(document.body, {
      childList: true,
      subtree: true,
      characterData: true
    });
  }
  root.SmartSettings = {
    text: translated,
    get: get,
    set: write,
    render: render,
    onChange: function (fn) {
      callback = fn;
    },
    snapshot: function () {
      return Object.assign({}, prefs);
    }
  };
  scheduleTranslation();
})(window);