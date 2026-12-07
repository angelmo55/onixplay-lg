function asyncGeneratorStep(n, t, e, r, o, a, c) { try { var i = n[a](c), u = i.value; } catch (n) { return void e(n); } i.done ? t(u) : Promise.resolve(u).then(r, o); }
function _asyncToGenerator(n) { return function () { var t = this, e = arguments; return new Promise(function (r, o) { var a = n.apply(t, e); function _next(n) { asyncGeneratorStep(a, r, o, _next, _throw, "next", n); } function _throw(n) { asyncGeneratorStep(a, r, o, _next, _throw, "throw", n); } _next(void 0); }); }; }
(function () {
  'use strict';
  var $ = function (s) {
    return document.querySelector(s);
  };
  var $$ = function (s, r) {
    return Array.prototype.slice.call((r || document).querySelectorAll(s));
  };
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
  function tr(s) {
    return window.SmartSettings ? SmartSettings.text(s) : s;
  }
  function enc(s) {
    return encodeURIComponent(s);
  }
  function cssUrl(u) {
    return u ? "url('" + String(u).replace(/'/g, '%27').replace(/"/g, '%22').replace(/[()\s]/g, function (c) {
      return '%' + c.charCodeAt(0).toString(16);
    }) + "')" : 'none';
  }
  function pad(n) {
    return n < 10 ? '0' + n : '' + n;
  }
  function fmtTime(s) {
    if (!isFinite(s) || s < 0) s = 0;
    s = Math.floor(s);
    var h = Math.floor(s / 3600),
      m = Math.floor(s % 3600 / 60),
      x = s % 60;
    return (h ? h + ':' + pad(m) : m) + ':' + pad(x);
  }
  function scopedKey(k) {
    var c = S && S.cfg;
    return /^(favs|recent|pos:)/.test(k) && c ? "profile:" + (c.profileId || c.server || c.m3u || "default") + ":" + k : k;
  }
  var store = {
    get: function (k, d) {
      try {
        var v = localStorage.getItem('spl_' + scopedKey(k));
        return v == null ? d : JSON.parse(v);
      } catch (e) {
        return d;
      }
    },
    set: function (k, v) {
      try {
        localStorage.setItem('spl_' + scopedKey(k), JSON.stringify(v));
      } catch (e) {}
    },
    del: function (k) {
      try {
        localStorage.removeItem('spl_' + scopedKey(k));
      } catch (e) {}
    }
  };
  var T = {
    badLogin: 'Usuario o contraseña incorrectos, o la cuenta no está activa.',
    noNet: 'No se pudo conectar con el servidor. Revisa la dirección y la conexión del TV.',
    needData: 'Rellena todos los campos.',
    empty: 'No hay elementos en esta categoría.',
    emptyFav: 'Aún no tienes favoritos.\nEn un canal, pulsa el botón amarillo del control.',
    playErr: 'No se pudo reproducir este contenido.',
    favAdd: '★ Añadido a favoritos',
    favDel: 'Quitado de favoritos'
  };
  var S = {
    screen: null,
    stack: [],
    focusMemo: {},
    P: null,
    cfg: null,
    b: null,
    d: null,
    play: null,
    full: false,
    cache: {},
    osdTimer: 0,
    toastTimer: 0
  };
  var NATIVE = !!window.SPN;
  var WEBOS = !!window.SmartWebOS;
  function makeNativeVideo() {
    var L = {},
      st = {
        src: '',
        t: 0,
        d: NaN,
        paused: true
      };
    var el = $('#vid');
    if (el) el.style.display = 'none';
    function fire(ev) {
      (L[ev] || []).slice().forEach(function (f) {
        try {
          f({
            type: ev
          });
        } catch (e) {}
      });
    }
    var v = {
      addEventListener: function (ev, fn) {
        (L[ev] = L[ev] || []).push(fn);
      },
      play: function () {
        st.paused = false;
        SPN.play();
        return Promise.resolve();
      },
      pause: function () {
        st.paused = true;
        SPN.pause();
      },
      load: function () {},
      removeAttribute: function (n) {
        if (n === 'src') {
          st.src = '';
          st.t = 0;
          st.d = NaN;
          SPN.stop();
        }
      },
      getAttribute: function (n) {
        return n === 'src' && st.src ? st.src : null;
      },
      classList: {
        add: function (c) {
          if (c === 'show') SPN.setVisible(true);
        },
        remove: function (c) {
          if (c === 'show') SPN.setVisible(false);
        }
      }
    };
    Object.defineProperty(v, 'src', {
      get: function () {
        return st.src;
      },
      set: function (u) {
        st.src = String(u);
        st.t = 0;
        st.d = NaN;
        st.paused = false;
        SPN.load(String(u));
      }
    });
    Object.defineProperty(v, 'currentTime', {
      get: function () {
        return st.t;
      },
      set: function (x) {
        st.t = x;
        SPN.seekTo(Math.max(0, Math.floor(x * 1000)));
      }
    });
    Object.defineProperty(v, 'duration', {
      get: function () {
        return st.d;
      }
    });
    Object.defineProperty(v, 'paused', {
      get: function () {
        return st.paused;
      }
    });
    window.__spn = function (ev) {
      if (ev === 'error' && !st.src) return;
      fire(ev);
    };
    window.__spnT = function (t, d, p) {
      st.t = t;
      st.d = d < 0 ? NaN : d;
      st.paused = !!p;
      fire('timeupdate');
    };
    return v;
  }
  var vid = NATIVE ? makeNativeVideo() : $('#vid');
  function getText(url, ms) {
    if (WEBOS && /^https?:\/\//i.test(url)) return window.SmartWebOS.fetch(url, ms || 30000);
    return new Promise(function (res, rej) {
      var x = new XMLHttpRequest();
      x.open('GET', NATIVE && /^https?:\/\//i.test(url) ? '/__proxy?u=' + encodeURIComponent(url) : url);
      x.timeout = ms || 60000;
      x.onload = function () {
        x.status >= 200 && x.status < 300 ? res(x.responseText) : rej(new Error('HTTP ' + x.status));
      };
      x.onerror = x.ontimeout = function () {
        rej(new Error('net'));
      };
      x.send();
    });
  }
  function getJSON(url) {
    return getText(url).then(function (t) {
      try {
        return JSON.parse(t);
      } catch (e) {
        throw new Error('json');
      }
    });
  }
  function normBase(s) {
    s = String(s || '').trim();
    if (!/^https?:\/\//i.test(s)) s = 'http://' + s;
    return s.replace(/\/(player_api|get)\.php.*$/i, '').replace(/\/+$/, '');
  }
  function toNum(v) {
    var n = parseFloat(v);
    return isFinite(n) && n > 0 ? n : 0;
  }
  function arr(v) {
    return Array.isArray(v) ? v : v && typeof v === 'object' ? Object.keys(v).map(function (k) {
      return v[k];
    }) : [];
  }
  function makeXtream(base, u, p, info) {
    var q = base + '/player_api.php?username=' + enc(u) + '&password=' + enc(p);
    function api(a, extra) {
      return getJSON(q + '&action=' + a + (extra || ''));
    }
    var KIND = {
      live: 'live',
      movies: 'vod',
      series: 'series'
    };
    function liveUrl(id) {
      return base + '/live/' + enc(u) + '/' + enc(p) + '/' + id + '.' + store.get('liveFmt', 'm3u8');
    }
    return {
      kind: 'x',
      info: info,
      base: base,
      user: u,
      liveUrl: liveUrl,
      cats: function (t) {
        return api('get_' + KIND[t] + '_categories').then(function (r) {
          return arr(r).map(function (c) {
            return {
              id: String(c.category_id),
              name: c.category_name || '—'
            };
          });
        });
      },
      items: function (t, cat) {
        var a = t === 'series' ? 'get_series' : 'get_' + KIND[t] + '_streams';
        return api(a, '&category_id=' + enc(cat)).then(function (r) {
          return arr(r).map(function (x) {
            if (t === 'live') return {
              key: 'x' + x.stream_id,
              xid: x.stream_id,
              name: x.name,
              icon: x.stream_icon,
              type: 'live',
              url: liveUrl(x.stream_id)
            };
            if (t === 'movies') {
              var ext = x.container_extension || 'mp4';
              return {
                key: 'x' + x.stream_id,
                xid: x.stream_id,
                name: x.name,
                icon: x.stream_icon,
                type: 'movies',
                rating: toNum(x.rating),
                url: base + '/movie/' + enc(u) + '/' + enc(p) + '/' + x.stream_id + '.' + ext
              };
            }
            return {
              key: 's' + x.series_id,
              sid: x.series_id,
              name: x.name,
              icon: x.cover,
              type: 'series',
              rating: toNum(x.rating),
              plot: x.plot,
              year: x.releaseDate || x.release_date
            };
          });
        });
      },
      vodInfo: function (item) {
        return api('get_vod_info', '&vod_id=' + item.xid).then(function (r) {
          return r && r.info || {};
        });
      },
      seriesInfo: function (item) {
        return api('get_series_info', '&series_id=' + item.sid).then(function (r) {
          var seasons = {},
            eps = r.episodes || {};
          Array.isArray(eps) ? eps.map(function (e, i) {
            return e;
          }) : Object.keys(eps).map(function (k) {
            return eps[k];
          });
          Object.keys(eps).forEach(function (k) {
            arr(eps[k]).forEach(function (e) {
              var sn = String(e.season || k);
              (seasons[sn] = seasons[sn] || []).push({
                key: 'e' + e.id,
                name: e.title || 'Episodio ' + e.episode_num,
                num: parseInt(e.episode_num, 10) || 0,
                dur: e.info && e.info.duration,
                type: 'movies',
                url: base + '/series/' + enc(u) + '/' + enc(p) + '/' + e.id + '.' + (e.container_extension || 'mp4')
              });
            });
          });
          Object.keys(seasons).forEach(function (k) {
            seasons[k].sort(function (a, b) {
              return a.num - b.num;
            });
          });
          return {
            info: r.info || {},
            seasons: seasons
          };
        });
      }
    };
  }
  function guessType(url) {
    if (/\/movie\//i.test(url)) return 'movies';
    if (/\/series\//i.test(url)) return 'series';
    if (/\.(mp4|mkv|avi|mov)(\?|$)/i.test(url)) return 'movies';
    return 'live';
  }
  function parseM3U(txt) {
    var out = [],
      cur = null;
    function attr(l, n) {
      var m = l.match(new RegExp(n + '="([^"]*)"', 'i'));
      return m ? m[1] : '';
    }
    txt.split(/\r?\n/).forEach(function (l) {
      l = l.trim();
      if (!l) return;
      if (l.indexOf('#EXTINF') === 0) {
        var m = l.match(/,([^,]*)$/);
        cur = {
          name: (m ? m[1] : '').trim(),
          icon: attr(l, 'tvg-logo'),
          group: attr(l, 'group-title') || 'Sin categoría'
        };
        if (!cur.name) cur.name = attr(l, 'tvg-name') || 'Canal';
      } else if (l.charAt(0) !== '#' && cur) {
        cur.url = l;
        cur.type = guessType(l);
        if (cur.type === 'live') {
          if (/\b(series|séries|anime|doramas?)\b/i.test(cur.group)) cur.type = 'series';else if (/\b(filmes|films?|movies?|películas|peliculas|vod|cinema|cine)\b/i.test(cur.group)) cur.type = 'movies';
        }
        cur.key = 'm' + out.length;
        out.push(cur);
        cur = null;
      }
    });
    return out;
  }
  function makeM3U(entries) {
    return {
      kind: 'm',
      info: {},
      all: entries,
      cats: function (t) {
        var seen = {},
          list = [];
        entries.forEach(function (e) {
          if (e.type === t && !seen[e.group]) {
            seen[e.group] = 1;
            list.push({
              id: e.group,
              name: e.group
            });
          }
        });
        return Promise.resolve(list);
      },
      items: function (t, cat) {
        return Promise.resolve(entries.filter(function (e) {
          return e.type === t && e.group === cat;
        }));
      },
      vodInfo: function () {
        return Promise.resolve({});
      }
    };
  }
  function show(id) {
    $$('.screen').forEach(function (s) {
      s.classList.toggle('on', s.id === id);
    });
    S.screen = id;
    if (id === 'browse' || id === 'detail') {
      var screen = $('#' + id),
        rail = screen.querySelector('.cinema-nav');
      if (!rail) {
        rail = $('#home .cinema-nav').cloneNode(true);
        $$('[id]', rail).forEach(function (x) {
          x.removeAttribute('id');
        });
        screen.insertBefore(rail, screen.firstChild);
      }
      var kind = id === 'browse' && S.b ? S.b.type : id === 'detail' && S.d ? S.d.kind === 'series' ? 'series' : 'movies' : '';
      $$('.side-item', rail).forEach(function (x) {
        x.classList.toggle('selected', x.dataset.go === kind);
      });
    }
  }
  function go(id, replace) {
    if (S.screen) {
      var cur = document.activeElement;
      if (cur && cur.classList && cur.classList.contains('f')) S.focusMemo[S.screen] = cur;
      if (!replace) S.stack.push(S.screen);
    }
    show(id);
  }
  function back() {
    if (S.stack.length) {
      leaveCleanup();
      var id = S.stack.pop();
      show(id);
      var m = S.focusMemo[id];
      if (m && document.body.contains(m)) setFocus(m);else focusFirst();
      if (id === 'browse' && S.play && S.play.kind === 'live') mini();
    } else exitApp();
  }
  function leaveCleanup() {
    if (S.screen === 'browse') {
      stopVideo();
    }
  }
  function exitApp() {
    if (WEBOS && window.SmartLG) {
      SmartLG.confirmExit();
      return;
    }
    if (NATIVE) {
      try {
        SPN.exit();
        return;
      } catch (e0) {}
    }
    try {
      if (window.PalmSystem && window.PalmSystem.platformBack) {
        window.PalmSystem.platformBack();
        return;
      }
    } catch (e) {}
    toast('Presiona Home para salir');
  }
  var PROFILES = {
    'Casa 1': {
      mode: 'x',
      server: 'https://fonte.example.invalid',
      user: '9331184',
      pass: '90680239'
    },
    'Casa 2': {
      mode: 'x',
      server: 'https://fonte.example.invalid',
      user: '9331184',
      pass: '90680239'
    },
    'Casa 3': {
      mode: 'm',
      m3u: 'https://fonte.example.invalid/iptv/index.m3u'
    }
  };
  function loadProfile(name) {
    var p = PROFILES[name];
    if (!p) return;
    setMode(p.mode);
    if (p.mode === 'x') {
      $('#inServer').value = p.server || '';
      $('#inUser').value = p.user || '';
      $('#inPass').value = p.pass || '';
    } else {
      $('#inM3u').value = p.m3u || '';
    }
    $$('#profilesBar .profile-btn').forEach(function (b) {
      b.classList.toggle('on', b.dataset.profile === name);
    });
  }
  function setFocus(el) {
    if (WEBOS && window.SmartLG) {
      SmartLG.focus(el);
      return;
    }
    if (!el) return;
    try {
      el.focus({
        preventScroll: true
      });
    } catch (e) {
      el.focus();
    }
    try {
      el.scrollIntoView({
        block: 'nearest',
        inline: 'nearest'
      });
    } catch (e2) {}
  }
  function focusables() {
    var sc = $('#' + S.screen);
    if (!sc) return [];
    return $$('.f', sc).filter(function (e) {
      return e.offsetParent !== null && !e.disabled;
    });
  }
  function focusFirst(sel) {
    var sc = $('#' + S.screen);
    var el = sel && sc.querySelector(sel) || focusables()[0];
    setFocus(el);
  }
  function move(dir) {
    var cur = document.activeElement,
      list = focusables();
    if (!cur || list.indexOf(cur) < 0) {
      setFocus(list[0]);
      return;
    }
    var r = cur.getBoundingClientRect(),
      cx = r.left + r.width / 2,
      cy = r.top + r.height / 2,
      best = null,
      bs = 1e12;
    list.forEach(function (el) {
      if (el === cur) return;
      var q = el.getBoundingClientRect(),
        ex = q.left + q.width / 2,
        ey = q.top + q.height / 2,
        gap,
        sec,
        cross;
      if (dir === 'left' || dir === 'right') {
        if (dir === 'left' ? ex >= cx - 2 : ex <= cx + 2) return;
        gap = dir === 'left' ? Math.max(0, r.left - q.right) : Math.max(0, q.left - r.right);
        var ov = Math.min(r.bottom, q.bottom) - Math.max(r.top, q.top);
        sec = ov > 0 ? 0 : Math.min(Math.abs(q.top - r.bottom), Math.abs(q.bottom - r.top));
        cross = Math.abs(ey - cy);
      } else {
        if (dir === 'up' ? ey >= cy - 2 : ey <= cy + 2) return;
        gap = dir === 'up' ? Math.max(0, r.top - q.bottom) : Math.max(0, q.top - r.bottom);
        var ox = Math.min(r.right, q.right) - Math.max(r.left, q.left);
        sec = ox > 0 ? 0 : Math.min(Math.abs(q.left - r.right), Math.abs(q.right - r.left));
        cross = Math.abs(ex - cx);
      }
      var s = gap + sec * 3 + cross * 0.35;
      if (s < bs) {
        bs = s;
        best = el;
      }
    });
    if (best) {
      var inCats = cur.parentNode && cur.parentNode.id === 'bCats';
      var bp = best.parentNode;
      if (bp && cur.parentNode !== bp && (bp.id === 'bCats' || bp.id === 'dSeasons')) best = bp.querySelector('.f.sel') || best;else if (S.screen === 'browse' && dir === 'right' && inCats) best = $('#bList .f.play') || $('#bList .f') || best;
      setFocus(best);
    }
  }
  function safePlay() {
    try {
      var p = vid.play();
      if (p && p.catch) p.catch(function () {});
    } catch (e) {}
  }
  function toast(msg, ms) {
    var t = $('#toast');
    t.textContent = msg;
    t.classList.remove('hidden');
    clearTimeout(S.toastTimer);
    S.toastTimer = setTimeout(function () {
      t.classList.add('hidden');
    }, ms || 3200);
  }
  function busy(on, txt) {
    $('#busy').classList.toggle('hidden', !on);
    if (txt) $('#busyTxt').textContent = txt;
    S.busy = !!on;
  }
  var mode = 'x';
  function setMode(m) {
    mode = m;
    $('#tabX').classList.toggle('on', m === 'x');
    $('#tabM').classList.toggle('on', m === 'm');
    $('#formX').classList.toggle('hidden', m !== 'x');
    $('#formM').classList.toggle('hidden', m !== 'm');
  }
  function connect(_x) {
    return _connect.apply(this, arguments);
  }
  function _connect() {
    _connect = _asyncToGenerator(function* (cfg) {
      var token = S.connectToken = (S.connectToken || 0) + 1,
        candidate;
      if (cfg.mode === 'addon') {
        var profile = allProfiles().find(function (p) {
          return p.id === cfg.profileId;
        });
        if (!profile) throw new Error('El perfil ya no está disponible.');
        candidate = yield SmartProviders.create(profile, getJSON, nativeRpc, window.SmartSettings);
      } else if (cfg.mode === 'x') {
        if (!cfg.server || !cfg.user || !cfg.pass) throw new Error(T.needData);
        var base = normBase(cfg.server);
        var info;
        try {
          info = yield getJSON(base + '/player_api.php?username=' + enc(cfg.user) + '&password=' + enc(cfg.pass));
        } catch (e) {
          throw new Error(e.message === 'HTTP 400' ? 'HTTP 400: el servidor rechazó la solicitud. Comprueba la URL, usuario y contraseña.' : T.noNet + ' (' + e.message + ')');
        }
        var ui = info && info.user_info;
        if (!ui || ui.auth === 0 || ui.auth === '0' || String(ui.status || 'Active').toLowerCase() === 'disabled') throw new Error(T.badLogin);
        candidate = makeXtream(base, cfg.user, cfg.pass, {
          user: ui,
          server: info.server_info || {}
        });
      } else {
        if (!cfg.m3u) throw new Error(T.needData);
        var txt;
        try {
          txt = yield getText(cfg.m3u.trim(), 120000);
        } catch (e) {
          throw new Error(T.noNet + ' (' + e.message + ')');
        }
        var list = parseM3U(txt);
        if (!list.length) throw new Error('La lista está vacía o no es un M3U válido.');
        candidate = makeM3U(list);
      }
      if (token !== S.connectToken) throw new Error('Conexión cancelada');
      S.P = candidate;
      S.cfg = cfg;
      S.cache = {};
      store.set('cfg', cfg);
    });
    return _connect.apply(this, arguments);
  }
  function doLogin() {
    return _doLogin.apply(this, arguments);
  }
  function _doLogin() {
    _doLogin = _asyncToGenerator(function* () {
      var cfg = mode === 'x' ? {
        mode: 'x',
        server: $('#inServer').value,
        user: $('#inUser').value.trim(),
        pass: $('#inPass').value.trim()
      } : {
        mode: 'm',
        m3u: $('#inM3u').value
      };
      $('#setupErr').textContent = '';
      busy(true, 'Conectando…');
      var name = $('#inProfileName').value.trim() || 'Mi lista IPTV';
      cfg.profileId = S.editPlaylistId || 'playlist-' + Date.now();
      try {
        yield connect(cfg);
        var lists = store.get('customPlaylists', []).filter(function (p) {
          return p.id !== cfg.profileId;
        });
        lists.push({
          id: cfg.profileId,
          name: name,
          kind: 'playlist',
          cfg: cfg,
          note: cfg.mode === 'x' ? 'Smarters / Xtream Codes' : 'Lista M3U'
        });
        store.set('customPlaylists', lists);
        S.editPlaylistId = null;
        busy(false);
        enterHome(true);
      } catch (e) {
        busy(false);
        $('#setupErr').textContent = e.message;
        setFocus($('#btnLogin'));
      }
    });
    return _doLogin.apply(this, arguments);
  }
  function showSetup(err, prefill) {
    S.stack = [];
    show('setup');
    S.screen = 'setup';
    var c = prefill || store.get('cfg', null) || PROFILES['Casa 1'];
    S.editPlaylistId = c.profileId || null;
    $('#inProfileName').value = c.name || '';
    setMode(c.mode === 'm' ? 'm' : 'x');
    $('#inServer').value = c.server || '';
    $('#inUser').value = c.user || '';
    $('#inPass').value = c.pass || '';
    $('#inM3u').value = c.m3u || '';
    var matched = 'Casa 1';
    Object.keys(PROFILES).forEach(function (k) {
      var p = PROFILES[k];
      if (p.mode === c.mode && (p.mode === 'm' ? p.m3u === c.m3u : p.server === c.server && p.user === c.user)) matched = k;
    });
    $$('#profilesBar .profile-btn').forEach(function (b) {
      b.classList.toggle('on', b.dataset.profile === matched);
    });
    $('#setupErr').textContent = err || '';
    setFocus($('#btnLogin'));
  }
  function enterHome(fresh) {
    S.stack = [];
    S.focusMemo = {};
    show('home');
    S.screen = 'home';
    var ui = S.P.info && S.P.info.user;
    $('#homeProfile').textContent = activeProfileName() + ' ▾';
    $('#acct').textContent = ui && ui.exp_date && +ui.exp_date ? 'Vence: ' + new Date(+ui.exp_date * 1000).toLocaleDateString() : '';
    $('#nLive').textContent = 'Canales en directo';
    $('#nMovies').textContent = 'Catálogo de cine';
    $('#nSeries').textContent = 'Temporadas y episodios';
    var owner = S.P,
      epoch = profileEpoch,
      token = S.homeToken = (S.homeToken || 0) + 1;
    clearInterval(S.heroTimer);
    S.heroItem = null;
    S.featured = [];
    S.heroPool = [];
    S.heroIndex = 0;
    ['continue', 'featured', 'series', 'live'].forEach(function (k) {
      $('#' + k + 'Rail').classList.add('hidden');
      $('#' + k + 'Posters').innerHTML = '';
    });
    $('#heroTitle').textContent = activeProfileName();
    $('#heroPlot').textContent = 'Preparando el catálogo de este perfil…';
    $('#heroArt').style.backgroundImage = 'none';
    $('#heroDots').innerHTML = '';
    $('#heroPlay').textContent = '▶ Explorar cine';
    $('#homeStatus').textContent = 'Cargando películas, series y canales…';
    function current() {
      return S.P === owner && epoch === profileEpoch && token === S.homeToken;
    }
    function shelf(key, entries) {
      if (!current() || !entries.length) return;
      var markup = entries.slice(0, 18).map(function (x) {
        var index = S.featured.push(x) - 1;
        var cover = key === 'continue' ? x.meta && x.meta.background || x.icon : x.icon;
        return '<button class="f home-poster" data-featured="' + index + '"><span class="cover" style="background-image:' + esc(cssUrl(cover)) + '"></span><span class="caption">' + esc(x.name) + '</span></button>';
      }).join('');
      $('#' + key + 'Posters').innerHTML = markup;
      $('#' + key + 'Rail').classList.remove('hidden');
    }
    var history = store.get('recent', []);
    if (Array.isArray(history)) shelf('continue', history);
    var errors = 0,
      done = 0;
    ['movies', 'series', 'live'].forEach(function () {
      var _ref = _asyncToGenerator(function* (kind) {
        try {
          var cats = yield owner.cats(kind);
          if (!current() || !cats || !cats.length) return;
          var entries = [];
          for (var n = 0; n < Math.min(3, cats.length) && entries.length < 12; n++) {
            try {
              var batch = yield owner.items(kind, cats[n].id);
              if (!current()) return;
              if (Array.isArray(batch)) entries = entries.concat(batch);
            } catch (ignore) {}
          }
          if (!current() || !entries.length) return;
          var byKey = new Set();
          entries = entries.filter(function (x) {
            if (!x || byKey.has(x.key)) return false;
            byKey.add(x.key);
            return true;
          });
          shelf(kind === 'movies' ? 'featured' : kind, entries);
          if (kind !== 'live') {
            var illustrated = entries.filter(function (x) {
              return x.icon || x.meta && x.meta.background;
            });
            S.heroPool = S.heroPool.concat((illustrated.length ? illustrated : entries).slice(0, 8));
            if (!S.heroItem) showHomeHero(0);
          }
        } catch (e) {
          errors++;
        } finally {
          if (current() && ++done === 3) {
            $('#homeStatus').textContent = S.featured.length ? '' : errors ? 'No se pudo cargar el catálogo. Comprueba el perfil y la conexión.' : 'Este perfil no publicó ningún título.';
            if (!S.heroItem) {
              $('#heroPlot').textContent = 'Selecciona una categoría para consultar el contenido de tu perfil.';
            }
            if (S.heroPool.length > 1) S.heroTimer = setInterval(function () {
              if (S.screen === 'home' && current()) showHomeHero(S.heroIndex + 1);
            }, 9000);
          }
        }
      });
      return function (_x2) {
        return _ref.apply(this, arguments);
      };
    }());
    setFocus($('#home .tab-chip.active'));
  }
  function openAccount(tab) {
    go('account');
    renderAccount(tab || 'overview');
  }
  function renderAccount(tab) {
    $$('#account .member-tabs .f').forEach(function (b) {
      b.classList.toggle('selected', b.dataset.accountTab === tab);
    });
    var html = '';
    if (tab === 'overview') html = '<div class="member-status"><div><p class="eyebrow">TU MEMBRESÍA</p><h2>Sin suscripción vinculada</h2><p>La facturación todavía no está conectada. Aquí podrás ver tu plan, fecha de renovación y estado de la cuenta.</p><button class="f btn primary" data-account-tab="plans">Explorar planes</button></div><div class="member-symbol">✦</div></div><div class="member-grid"><button class="f member-tile" data-account-tab="orders"><strong>Historial de pedidos</strong><span>Consulta tus comprobantes y renovaciones.</span></button><button class="f member-tile" data-account-tab="coupon"><strong>Cupones</strong><span>Aplica promociones disponibles.</span></button><button class="f member-tile" data-account-tab="devices"><strong>Mis dispositivos</strong><span>Gestiona las sesiones vinculadas.</span></button></div>';else if (tab === 'plans') html = '<h2>Elige tu plan</h2><p class="member-note">Vista preliminar · Los precios, condiciones y pagos se habilitarán cuando se conecte la cuenta comercial.</p><div class="member-grid">' + [['30 días', 'Mensual'], ['90 días', 'Trimestral'], ['365 días', 'Anual']].map(function (p) {
      return '<button class="f plan-card" data-plan="' + p[1] + '"><span class="eyebrow">' + p[1] + '</span><strong>' + p[0] + '</strong><small>Precio pendiente de definir</small><span class="plan-action">Consultar plan ›</span></button>';
    }).join('') + '</div><div class="member-payment"><strong>Métodos previstos</strong><span>PIX</span><span>Tarjeta</span><span>Google Play</span><p>Se mostrarán los medios de pago realmente habilitados para cada dispositivo.</p></div>';else if (tab === 'orders') html = '<div class="member-status"><div><h2>Historial de pedidos</h2><p>No hay una cuenta comercial vinculada. Cuando se habilite, verás las compras verificadas, fechas, importes y estados.</p></div></div>';else if (tab === 'coupon') html = '<div class="member-status"><div><h2>Canjear cupón</h2><p>Los códigos se validarán en el servidor comercial. No se han activado promociones.</p><button class="f btn" data-billing-pending="true">Consultar disponibilidad</button></div></div>';else html = '<div class="member-status"><div><h2>Dispositivos vinculados</h2><p>Este equipo usa un perfil local. El control remoto de sesiones estará disponible después de conectar la cuenta de usuario.</p></div></div>';
    $('#accountContent').innerHTML = html;
    setFocus($('#account .member-tabs .selected') || $('#accountBack'));
  }
  function showHomeHero(index) {
    if (!S.heroPool || !S.heroPool.length) return;
    S.heroIndex = index % S.heroPool.length;
    var item = S.heroPool[S.heroIndex];
    S.heroItem = item;
    $('#heroTitle').textContent = item.name;
    $('#heroPlot').textContent = item.plot || item.meta && item.meta.description || 'Destacado de ' + activeProfileName();
    $('#heroArt').style.backgroundImage = cssUrl(item.meta && item.meta.background || item.backdrop || item.icon);
    $('#heroPlay').textContent = '▶ Ver ahora';
    $('#heroDots').innerHTML = S.heroPool.slice(0, 8).map(function (_, n) {
      return '<i class="' + (n === S.heroIndex % 8 ? 'on' : '') + '"></i>';
    }).join('');
  }
  function openHomeItem(item) {
    if (!item) return;
    if (item._resume) playVod(item, [item], 0);else if (item.type === 'series') openSeries(item);else if (item.type === 'live') playLive(item, [item], 0);else openMovie(item);
  }
  function favs() {
    return store.get('favs', []);
  }
  function isFav(item) {
    return favs().some(function (f) {
      return f.key === item.key;
    });
  }
  function toggleFav(item) {
    var l = favs(),
      i = -1;
    l.forEach(function (f, n) {
      if (f.key === item.key) i = n;
    });
    if (i >= 0) {
      l.splice(i, 1);
      toast(T.favDel);
    } else {
      l.push({
        key: item.key,
        xid: item.xid,
        name: item.name,
        icon: item.icon,
        url: item.xid ? '' : item.url
      });
      toast(T.favAdd);
    }
    store.set('favs', l);
  }
  function favItems() {
    return favs().map(function (f) {
      return {
        key: f.key,
        xid: f.xid,
        name: f.name,
        icon: f.icon,
        type: 'live',
        url: f.xid && S.P.liveUrl ? S.P.liveUrl(f.xid) : f.url
      };
    }).filter(function (f) {
      return f.url;
    });
  }
  var CHUNK = 90;
  var TITLES = {
    live: 'TV en vivo',
    movies: 'Películas',
    series: 'Series'
  };
  function openBrowse(_x3, _x4) {
    return _openBrowse.apply(this, arguments);
  }
  function _openBrowse() {
    _openBrowse = _asyncToGenerator(function* (type, preCat) {
      S.b = {
        type: type,
        cats: [],
        catId: null,
        items: [],
        view: [],
        query: '',
        shown: 0
      };
      var context = S.b,
        owner = S.P;
      $('#bTitle').textContent = TITLES[type];
      $('#browse').classList.toggle('browse-wide', type !== 'live');
      $('#bSearch').value = '';
      $('#bList').innerHTML = '';
      $('#bCats').innerHTML = '';
      $('#bEmpty').classList.add('hidden');
      resetPreview();
      go('browse');
      busy(true, 'Cargando categorías…');
      try {
        var ck = 'c:' + type;
        var cats = S.cache[ck] || (yield owner.cats(type));
        if (S.b !== context || S.P !== owner || S.screen !== 'browse') return;
        S.cache[ck] = cats;
        if (type === 'live') cats = [{
          id: '__fav',
          name: '★ Favoritos'
        }].concat(cats);
        S.b.cats = cats;
        renderCats();
        busy(false);
        if (!cats.length) {
          showEmpty(T.empty);
          setFocus($('#bBack'));
          return;
        }
        var first = preCat && cats.some(function (c) {
          return c.id === preCat;
        }) ? preCat : type === 'live' && cats.length > 1 ? cats[1].id : cats[0].id;
        yield selectCat(first, true);
      } catch (e) {
        if (S.b !== context || S.P !== owner || S.screen !== 'browse') return;
        busy(false);
        toast(e.message || T.noNet);
        showEmpty(e.message || T.noNet);
        setFocus($('#bBack'));
      }
    });
    return _openBrowse.apply(this, arguments);
  }
  function renderCats() {
    $('#bCats').innerHTML = S.b.cats.map(function (c) {
      return '<button class="f' + (c.id === S.b.catId ? ' sel' : '') + '" data-id="' + esc(c.id) + '"><span>' + esc(c.name) + '</span></button>';
    }).join('');
  }
  function showEmpty(t) {
    $('#bEmpty').textContent = t;
    $('#bEmpty').classList.remove('hidden');
    $('#bList').innerHTML = '';
  }
  function selectCat(_x5, _x6) {
    return _selectCat.apply(this, arguments);
  }
  function _selectCat() {
    _selectCat = _asyncToGenerator(function* (id, focusCat) {
      var context = S.b,
        owner = S.P,
        request = S.catRequest = (S.catRequest || 0) + 1;
      S.b.catId = id;
      S.b.query = '';
      $('#bSearch').value = '';
      $$('#bCats .f').forEach(function (b) {
        b.classList.toggle('sel', b.dataset.id === id);
      });
      var items;
      if (id === '__fav') items = favItems();else {
        var k = 'i:' + S.b.type + ':' + id;
        if (S.cache[k]) items = S.cache[k];else {
          busy(true, 'Cargando…');
          try {
            items = yield owner.items(context.type, id);
            if (S.b !== context || S.P !== owner || request !== S.catRequest || S.screen !== 'browse') return;
            S.cache[k] = items;
          } catch (e) {
            if (S.b !== context || S.P !== owner || request !== S.catRequest || S.screen !== 'browse') return;
            busy(false);
            toast(e.message || T.noNet);
            return;
          }
          busy(false);
        }
      }
      S.b.items = items;
      S.b.baseItems = items;
      applyFilter();
      if (S.P.kind === 'saimo' && S.b.type !== 'live') {
        var browse = S.b,
          owner = S.P;
        nativeRpc('saimo.artwork', {
          items: items.slice(0, 90).map(function (x) {
            return x.meta;
          })
        }).then(function (metas) {
          if (S.b !== browse || S.P !== owner || S.b.catId !== id || S.screen !== 'browse') return;
          metas.forEach(function (m, i) {
            if (m.poster && browse.items[i]) {
              browse.items[i].icon = m.poster;
              browse.items[i].meta = m;
            }
          });
          $$('#bList .poster').forEach(function (p) {
            var x = browse.view[+p.dataset.i];
            if (x && x.icon) p.querySelector('.im').style.backgroundImage = cssUrl(x.icon);
          });
        }).catch(function () {});
      }
      if (!focusCat) setFocus($('#bList .f'));else {
        var s = $('#bCats .f.sel');
        if (s) setFocus(s);
      }
    });
    return _selectCat.apply(this, arguments);
  }
  function applyFilter() {
    var q = S.b.query.toLowerCase();
    S.b.view = q ? S.b.items.filter(function (x) {
      return (x.name || '').toLowerCase().indexOf(q) >= 0;
    }) : S.b.items;
    S.b.shown = 0;
    $('#bList').innerHTML = '';
    $('#bList').scrollTop = 0;
    $('#bEmpty').classList.add('hidden');
    if (!S.b.view.length) {
      showEmpty(S.b.catId === '__fav' ? T.emptyFav : T.empty);
      return;
    }
    if (S.b.type !== 'live') {
      var g = document.createElement('div');
      g.className = 'grid';
      g.id = 'bGrid';
      $('#bList').appendChild(g);
    }
    renderMore();
  }
  function renderMore() {
    var oldMore = $('#bMore');
    if (oldMore) oldMore.remove();
    var v = S.b.view,
      from = S.b.shown,
      to = Math.min(v.length, from + CHUNK),
      html = '';
    for (var i = from; i < to; i++) {
      var x = v[i];
      if (S.b.type === 'live') {
        html += '<button class="f row' + (S.play && S.play.item && S.play.item.key === x.key && S.play.kind === 'live' ? ' play' : '') + '" data-i="' + i + '" data-k="' + esc(x.key) + '">' + '<span class="lg" style="background-image:' + cssUrl(x.icon) + '"></span><span class="nm">' + esc(x.name) + (x.meta && Array.isArray(x.meta.streams) && !x.meta.streams.length ? '<small class="channel-note">Sin enlace publicado</small>' : '') + '</span>' + '<span class="st">' + (isFav(x) ? '★' : '') + '</span></button>';
      } else {
        html += '<button class="f poster" data-i="' + i + '"><span class="im" style="background-image:' + cssUrl(x.icon) + '"></span>' + (x.rating ? '<span class="rt">★ ' + x.rating.toFixed(1) + '</span>' : '') + '<span class="tt">' + esc(x.name) + '</span></button>';
      }
    }
    S.b.shown = to;
    (S.b.type === 'live' ? $('#bList') : $('#bGrid')).insertAdjacentHTML('beforeend', html);
    updateMoreButton();
  }
  function updateMoreButton() {
    var old = $('#bMore');
    if (old) old.remove();
    if (!S.b || S.b.query) return;
    if (S.b.shown < S.b.view.length || S.P.canMore && S.P.canMore(S.b.catId)) {
      $('#bList').insertAdjacentHTML('beforeend', '<button id="bMore" class="f btn catalog-more">' + S.b.items.length + ' títulos cargados · Cargar más</button>');
    }
  }
  function loadNextCatalogPage() {
    return _loadNextCatalogPage.apply(this, arguments);
  }
  function _loadNextCatalogPage() {
    _loadNextCatalogPage = _asyncToGenerator(function* () {
      var context = S.b,
        owner = S.P,
        category = context.catId;
      if (context.shown < context.view.length) {
        renderMore();
        return;
      }
      if (!owner.more || context.loadingMore) return;
      context.loadingMore = true;
      var button = $('#bMore');
      if (button) {
        button.textContent = 'Cargando más títulos…';
        button.disabled = true;
      }
      try {
        var additional = yield owner.more(context.type, category);
        if (S.b !== context || S.P !== owner || context.catId !== category || S.screen !== 'browse') return;
        var first = context.items.length;
        context.items = context.items.concat(additional);
        context.baseItems = context.items;
        context.view = context.items;
        S.cache['i:' + context.type + ':' + category] = context.items;
        renderMore();
        setFocus($('#bList [data-i="' + first + '"]') || $('#bList [data-i="' + Math.max(0, first - 1) + '"]') || $('#bBack'));
        if (!additional.length) toast('No hay más resultados en esta categoría.');
      } catch (error) {
        if (S.b === context && S.P === owner && context.catId === category) {
          toast(error.message || T.noNet);
          updateMoreButton();
        }
      } finally {
        context.loadingMore = false;
      }
    });
    return _loadNextCatalogPage.apply(this, arguments);
  }
  function resetPreview() {
    $('#pvTitle').textContent = '';
    $('#pvSub').textContent = '';
    $('#pvVideo').innerHTML = '<span>Selecciona un canal</span>';
  }
  function activateItem(i) {
    var x = S.b.view[i];
    if (!x) return;
    if (S.b.type === 'live') {
      if (S.play && S.play.kind === 'live' && S.play.item.key === x.key) {
        goFull();
        return;
      }
      playLive(x, S.b.view, i);
    } else if (x.type === 'series' && x.sid) openSeries(x);else openMovie(x);
  }
  function fillDetail(item, plot) {
    $('#dTitle').textContent = item.name;
    $('#dPoster').src = item.icon || '';
    $('#dBg').style.backgroundImage = cssUrl(item.icon);
    $('#dPlot').textContent = plot || item.plot || (item.provider === 'saimo' ? 'Buscando sinopsis…' : 'Sinopsis no disponible.');
    var meta = [];
    if (item.rating) meta.push('★ ' + item.rating.toFixed(1));
    $('#dMeta').innerHTML = meta.map(function (m) {
      return '<span>' + esc(m) + '</span>';
    }).join('');
  }
  function addMeta(list) {
    $('#dMeta').insertAdjacentHTML('beforeend', list.filter(Boolean).map(function (m) {
      return '<span>' + esc(m) + '</span>';
    }).join(''));
  }
  function openMovie(_x7) {
    return _openMovie.apply(this, arguments);
  }
  function _openMovie() {
    _openMovie = _asyncToGenerator(function* (item) {
      S.d = {
        item: item,
        kind: 'movie'
      };
      fillDetail(item);
      $('#dSeasons').innerHTML = '';
      $('#dEps').innerHTML = '';
      $('#dPlay').classList.remove('hidden');
      go('detail');
      setFocus($('#dPlay'));
      try {
        var inf = yield S.P.vodInfo(item);
        if (S.d && S.d.item === item) {
          fillDetail(item);
          if (inf.plot || inf.description) $('#dPlot').textContent = inf.plot || inf.description;
          addMeta([inf.releasedate && String(inf.releasedate).slice(0, 4), inf.duration, inf.genre]);
        }
      } catch (e) {}
    });
    return _openMovie.apply(this, arguments);
  }
  function openSeries(_x8) {
    return _openSeries.apply(this, arguments);
  }
  function _openSeries() {
    _openSeries = _asyncToGenerator(function* (item) {
      S.d = {
        item: item,
        kind: 'series',
        seasons: {},
        cur: null
      };
      fillDetail(item);
      $('#dPlay').classList.add('hidden');
      $('#dSeasons').innerHTML = '';
      $('#dEps').innerHTML = '';
      go('detail');
      busy(true, 'Cargando episodios…');
      if (S.P.kind === 'saimo') {
        var detailsOwner = S.P;
        detailsOwner.vodInfo(item).then(function (info) {
          if (S.d && S.d.item === item && S.P === detailsOwner && S.screen === 'detail') {
            $('#dPlot').textContent = info.plot || 'Sinopsis no disponible para este título.';
            if (item.icon) {
              $('#dPoster').src = item.icon;
              $('#dBg').style.backgroundImage = cssUrl(item.icon);
            }
          }
        }).catch(function () {
          if (S.d && S.d.item === item) $('#dPlot').textContent = 'Sinopsis no disponible para este título.';
        });
      }
      try {
        var r = yield S.P.seriesInfo(item);
        if (!S.d || S.d.item !== item || S.screen !== 'detail') return;
        busy(false);
        var inf = r.info || {};
        if (inf.plot) $('#dPlot').textContent = inf.plot;
        addMeta([inf.releaseDate && String(inf.releaseDate).slice(0, 4), inf.genre]);
        S.d.seasons = r.seasons;
        var keys = Object.keys(r.seasons).sort(function (a, b) {
          return a - b;
        });
        if (!keys.length) {
          $('#dEps').innerHTML = '<p style="color:var(--mut);font-size:26px">Sin episodios disponibles.</p>';
          setFocus($('#dBack'));
          return;
        }
        $('#dSeasons').innerHTML = keys.map(function (k) {
          return '<button class="f" data-s="' + esc(k) + '">Temporada ' + esc(k) + '</button>';
        }).join('');
        pickSeason(keys[0]);
        setFocus($('#dEps .f') || $('#dSeasons .f'));
      } catch (e) {
        busy(false);
        toast(T.noNet);
        setFocus($('#dBack'));
      }
    });
    return _openSeries.apply(this, arguments);
  }
  function pickSeason(k) {
    S.d.cur = k;
    $$('#dSeasons .f').forEach(function (b) {
      b.classList.toggle('sel', b.dataset.s === k);
    });
    $('#dEps').innerHTML = (S.d.seasons[k] || []).map(function (e, i) {
      return '<button class="f ep" data-e="' + i + '"><em>' + (e.num || i + 1) + '</em><span>' + esc(e.name) + '</span><i>' + esc(e.dur || '') + '</i></button>';
    }).join('');
  }
  function nativeRect(full) {
    var de = document.documentElement,
      iw = window.innerWidth || 1920;
    if (full) {
      if (!S.nfOn) {
        S.nfOn = true;
        S.preFocus = document.activeElement;
      }
      de.classList.add('nfull');
      SPN.setRect(0, 0, 1920, 1080, true, iw);
    } else {
      de.classList.remove('nfull');
      var was = S.nfOn;
      S.nfOn = false;
      var r = $('#pvVideo').getBoundingClientRect();
      SPN.setRect(r.left, r.top, r.width, r.height, false, iw);
      if (was && S.preFocus && document.body.contains(S.preFocus)) setFocus(S.preFocus);
    }
  }
  function setRect(full) {
    if (NATIVE) {
      nativeRect(full);
      return;
    }
    var s = vid.style;
    if (full) {
      s.left = '0';
      s.top = '0';
      s.width = '1920px';
      s.height = '1080px';
      return;
    }
    var r = $('#pvVideo').getBoundingClientRect();
    s.left = r.left + 'px';
    s.top = r.top + 'px';
    s.width = r.width + 'px';
    s.height = r.height + 'px';
  }
  function startVideo(url, startAt) {
    vid.pause();
    vid.removeAttribute('src');
    vid.load();
    vid.src = url;
    vid.classList.add('show');
    S.startAt = startAt || 0;
    var p = vid.play();
    if (p && p.catch) p.catch(function () {});
  }
  function stopVideo() {
    if (WEBOS) {
      S.mediaRequest = (S.mediaRequest || 0) + 1;
      if (window.SmartLG) SmartLG.cancelLoading();
    }
    if (WEBOS) window.SmartWebOS.stop();
    try {
      vid.pause();
      vid.removeAttribute('src');
      vid.load();
    } catch (e) {}
    vid.classList.remove('show');
    S.full = false;
    hideOsd();
    if (NATIVE) nativeRect(false);
    if (S.play && S.play.kind === 'live') {}
  }
  function mini() {
    S.full = false;
    hideOsd();
    setRect(false);
    if (S.play && S.play.kind === 'live' && vid.src) vid.classList.add('show');
  }
  function playLive(item, list, idx) {
    if (NATIVE || WEBOS && item.provider) {
      S.play = {
        kind: 'live',
        item: item,
        list: list,
        idx: idx
      };
      nativePlayback(item);
      return;
    }
    S.play = {
      kind: 'live',
      item: item,
      list: list,
      idx: idx
    };
    $('#pvVideo').innerHTML = '';
    if (!S.full) setRect(false);
    startVideo(item.url);
    $('#pvTitle').textContent = item.name;
    $('#pvSub').textContent = 'Reproduciendo… pulsa OK otra vez para pantalla completa';
    $$('#bList .row').forEach(function (r) {
      r.classList.toggle('play', r.dataset.k === item.key);
    });
  }
  function playVod(item, queue, idx) {
    if (NATIVE || WEBOS && item.provider) {
      S.play = {
        kind: 'vod',
        item: item,
        list: queue || [item],
        idx: idx || 0
      };
      nativePlayback(item);
      return;
    }
    S.play = {
      kind: 'vod',
      item: item,
      list: queue || [item],
      idx: idx || 0
    };
    S.advanceAuto = false;
    var pos = store.get('pos:' + item.url, 0);
    setRect(true);
    S.full = true;
    startVideo(item.url, pos > 30 ? pos : 0);
    showOsd();
  }
  function goFull() {
    if (!S.play) return;
    S.full = true;
    setRect(true);
    showOsd();
  }
  function zap(d) {
    var p = S.play;
    if (!p || p.kind !== 'live') return;
    var n = p.idx + d;
    if (n < 0 || n >= p.list.length) return;
    playLive(p.list[n], p.list, n);
    setRect(true);
    S.full = true;
    showOsd();
  }
  function showOsd(ms) {
    updateNextControl();
    if (!S.full || !S.play) return;
    var live = S.play.kind === 'live';
    $('#osdTitle').textContent = S.play.item.name;
    $('#osd').classList.remove('hidden');
    $('#osdHint').textContent = live ? '▲ ▼  Cambiar canal   ·   OK  Información   ·   Atrás  Volver a la lista' : '◀ ▶  ±10 s   ·   OK  Pausa / Reproducir   ·   Atrás  Salir';
    $('#osdBar').parentNode.style.visibility = live ? 'hidden' : 'visible';
    $('#osdCur').style.visibility = $('#osdDur').style.visibility = live ? 'hidden' : 'visible';
    updateOsd();
    if (WEBOS && window.SmartLG) SmartLG.refresh();
    clearTimeout(S.osdTimer);
    S.osdTimer = setTimeout(hideOsd, ms || 4500);
  }
  function hideOsd() {
    clearTimeout(S.osdTimer);
    $('#osd').classList.add('hidden');
  }
  function updateOsd() {
    $('#osdState').textContent = vid.paused ? '❚❚' : '▶';
    $('#osdCur').textContent = fmtTime(vid.currentTime);
    $('#osdDur').textContent = fmtTime(vid.duration);
    $('#osdBar').style.width = (vid.duration > 0 ? Math.min(100, vid.currentTime / vid.duration * 100) : 0) + '%';
    $('#osdClock').textContent = clockStr();
  }
  function exitFull() {
    if (!S.play) return;
    if (S.play.kind === 'live') {
      mini();
      var row = $('#bList .row.play') || $('#bList .f');
      setFocus(row);
    } else {
      savePos();
      stopVideo();
      S.play = null;
      if (S.screen === 'detail') {
        var m = S.focusMemo.detail;
      }
    }
  }
  var lastSave = 0;
  function savePos(force) {
    var p = S.play;
    if (!p || p.kind !== 'vod' || !vid.duration) return;
    var now = Date.now();
    if (!force && now - lastSave < 5000) return;
    lastSave = now;
    var rest = vid.duration - vid.currentTime;
    if (rest < 60) store.del('pos:' + p.item.url);else store.set('pos:' + p.item.url, Math.floor(vid.currentTime));
  }
  vid.addEventListener('loadedmetadata', function () {
    if (WEBOS) applyWebosTracks();
    if (S.startAt && vid.duration && S.startAt < vid.duration - 60) {
      try {
        vid.currentTime = S.startAt;
      } catch (e) {}
    }
    S.startAt = 0;
  });
  vid.addEventListener('timeupdate', function () {
    if (S.full) updateOsd();
    savePos(false);
  });
  vid.addEventListener('waiting', function () {
    if (S.play && !S.full && S.play.kind === 'live') $('#pvSub').textContent = 'Cargando…';
    $('#osdState').textContent = '⏳';
  });
  vid.addEventListener('playing', function () {
    if (S.play && !S.full && S.play.kind === 'live') $('#pvSub').textContent = 'En directo — pulsa OK para pantalla completa';
    updateOsd();
  });
  vid.addEventListener('pause', function () {
    if (S.full) updateOsd();
  });
  vid.addEventListener('error', function () {
    if (vid.getAttribute('src')) toast(T.playErr);
  });
  vid.addEventListener('ended', function () {
    var p = S.play;
    if (!p || p.kind !== 'vod') return;
    store.del('pos:' + p.item.url);
    if (nextQueueIndex() >= 0 && (!window.SmartSettings || SmartSettings.get('autoplay', true))) {
      playNextItem();
      toast('Siguiente episodio');
    } else {
      stopVideo();
      S.play = null;
    }
  });
  function openSettings() {
    var info = S.P.info || {},
      ui = info.user || {};
    $('#sServer').textContent = S.cfg.mode === 'addon' ? activeProfileName() : S.cfg.mode === 'x' ? S.cfg.server : S.cfg.m3u;
    $('#sUser').textContent = S.cfg.mode === 'x' ? S.cfg.user : '—';
    $('#sStatus').textContent = ui.status || (S.cfg.mode === 'addon' ? 'Proveedor de Órbita' : S.cfg.mode === 'x' ? '—' : 'Lista M3U');
    $('#sExp').textContent = ui.exp_date && +ui.exp_date ? new Date(+ui.exp_date * 1000).toLocaleDateString() : '—';
    $('#sConn').textContent = ui.max_connections || '—';
    $('#sFmt').textContent = store.get('liveFmt', 'm3u8');
    go('settings');
    if (window.SmartSettings) SmartSettings.render();
    setFocus($('#sBack'));
  }
  function clockStr() {
    var d = new Date();
    return pad(d.getHours()) + ':' + pad(d.getMinutes());
  }
  function tick() {
    $('#clock').textContent = clockStr();
  }
  setInterval(tick, 20000);
  tick();
  document.addEventListener('click', function (e) {
    var t = e.target.closest && e.target.closest('.f');
    if (!t) return;
    var id = t.id;
    if (id === 'osdNext') {
      playNextItem();
      return;
    }
    if (id === 'osdPrevious') {
      playPreviousItem();
      return;
    }
    if (id === 'refreshSources') {
      S.advanceAuto = false;
      nativePlayback(sourceItem);
      return;
    }
    if (id === 'bMore') {
      loadNextCatalogPage();
      return;
    }
    if (t.dataset.go) {
      var g = t.dataset.go;
      if (g === 'live' || g === 'movies' || g === 'series') openBrowse(g);else if (g === 'fav') openBrowse('live', '__fav');else if (g === 'settings') openSettings();else if (g === 'reload') {
        S.cache = {};
        busy(true, 'Actualizando…');
        connect(S.cfg).then(function () {
          busy(false);
          toast('Lista actualizada');
        }).catch(function (er) {
          busy(false);
          toast(er.message);
        });
      } else if (g === 'logout') {
        showProfiles();
      }
      return;
    }
    if (t.dataset.mode) {
      setMode(t.dataset.mode);
      return;
    }
    if (t.dataset.profile) {
      loadProfile(t.dataset.profile);
      return;
    }
    if (t.parentNode && t.parentNode.id === 'bCats') {
      selectCat(t.dataset.id, false);
      return;
    }
    if (t.dataset.i !== undefined && t.closest('#bList')) {
      activateItem(+t.dataset.i);
      return;
    }
    if (t.dataset.s !== undefined) {
      pickSeason(t.dataset.s);
      return;
    }
    if (t.dataset.e !== undefined) {
      var selected = S.d.seasons[S.d.cur][+t.dataset.e],
        eps = [];
      Object.keys(S.d.seasons).sort(function (a, b) {
        return a - b;
      }).forEach(function (k) {
        eps = eps.concat(S.d.seasons[k]);
      });
      playVod(selected, eps, eps.findIndex(function (e) {
        return e.key === selected.key;
      }));
      return;
    }
    if (id === 'btnLogin') doLogin();else if (id === 'bBack' || id === 'dBack' || id === 'sBack') back();else if (id === 'dPlay') playVod(S.d.item, [S.d.item], 0);else if (id === 'sFmt') {
      var f = store.get('liveFmt', 'm3u8') === 'm3u8' ? 'ts' : 'm3u8';
      store.set('liveFmt', f);
      S.cache = {};
      $('#sFmt').textContent = f;
      toast('Formato en vivo: ' + f);
    } else if (id === 'sClear') {
      store.del('favs');
      try {
        Object.keys(localStorage).forEach(function (k) {
          if (k.indexOf('spl_pos:') === 0) localStorage.removeItem(k);
        });
      } catch (e2) {}
      toast('Datos borrados');
    }
  });
  $('#bSearch').addEventListener('input', remoteSearch);
  $('#bList').addEventListener('focusin', function (e) {
    var t = e.target;
    if (t.dataset && t.dataset.i !== undefined && +t.dataset.i > S.b.shown - 24 && S.b.shown < S.b.view.length) renderMore();
  });
  $('#bList').addEventListener('focusin', function (e) {
    var t = e.target.closest && e.target.closest('.row');
    if (!t || S.b.type !== 'live') return;
    var x = S.b.view[+t.dataset.i];
    if (x && !(S.play && S.play.item.key === x.key)) {
      $('#pvTitle').textContent = x.name;
      $('#pvSub').textContent = 'Pulsa OK para ver';
    }
  });
  function isText(el) {
    return el && el.tagName === 'INPUT';
  }
  function onKeyDown(e) {
    if (WEBOS && window.SmartLG && SmartLG.key(e)) return;
    var k = e.keyCode,
      el = e.target;
    if (S.busy && (k === 461 || k === 27 || k === 8 && !isText(el))) {
      e.preventDefault();
      showProfiles('Operación cancelada. Selecciona un perfil.');
      return;
    }
    if (S.busy && k !== 461 && k !== 27) {
      e.preventDefault();
      return;
    }
    if (S.full && S.play) {
      var live = S.play.kind === 'live',
        used = true;
      if (k === 461 || k === 27 || k === 8 || k === 413) exitFull();else if (k === 13 && document.activeElement && document.activeElement.id === 'osdNext') {
        playNextItem();
      } else if (k === 13 && document.activeElement && document.activeElement.id === 'osdPrevious') {
        playPreviousItem();
      } else if ((k === 37 || k === 39) && document.activeElement && /^osd(Next|Previous)$/.test(document.activeElement.id)) {
        var target = $('#' + (k === 37 ? 'osdPrevious' : 'osdNext'));
        if (!target.classList.contains('hidden')) setFocus(target);
        showOsd();
      } else if (k === 13) {
        if (live) showOsd();else {
          if (vid.paused) safePlay();else vid.pause();
          showOsd();
        }
      } else if (k === 415) {
        safePlay();
        showOsd();
      } else if (k === 19) {
        vid.pause();
        showOsd();
      } else if (k === 9990) {
        if (vid.paused) safePlay();else vid.pause();
        showOsd();
      } else if (k === 38) {
        live ? zap(-1) : showOsd();
      } else if (k === 40) {
        if (nextQueueIndex() >= 0 || previousQueueIndex() >= 0) {
          showOsd();
          setFocus($('#' + (nextQueueIndex() >= 0 ? 'osdNext' : 'osdPrevious')));
        } else showOsd();
      } else if (k === 39 || k === 417) {
        if (!live) {
          vid.currentTime = Math.min(vid.duration || 1e9, vid.currentTime + (window.SmartSettings ? SmartSettings.get('jump', 10) : 10) * (k === 417 ? 3 : 1));
        }
        showOsd();
      } else if (k === 37 || k === 412) {
        if (!live) {
          vid.currentTime = Math.max(0, vid.currentTime - (window.SmartSettings ? SmartSettings.get('jump', 10) : 10) * (k === 412 ? 3 : 1));
        }
        showOsd();
      } else used = false;
      if (used) e.preventDefault();
      return;
    }
    var dir = {
      37: 'left',
      38: 'up',
      39: 'right',
      40: 'down'
    }[k];
    if (dir) {
      if (isText(el) && (dir === 'left' || dir === 'right')) {
        var len = el.value.length,
          ss = el.selectionStart,
          se = el.selectionEnd;
        var atEdge = ss === se && (dir === 'left' ? ss === 0 : ss === len);
        if (!atEdge) return;
      }
      e.preventDefault();
      move(dir);
      return;
    }
    if (k === 13) {
      if (isText(el)) {
        if (NATIVE) {
          try {
            SPN.showKeyboard();
          } catch (e1) {}
        }
        return;
      }
      if (el && el.classList && el.classList.contains('f')) {
        e.preventDefault();
        el.click();
      }
      return;
    }
    if (k === 461 || k === 27 || k === 8 && !isText(el)) {
      e.preventDefault();
      if (S.screen !== 'setup') back();else if (NATIVE) exitApp();
      return;
    }
    if ((k === 405 || k === 89) && S.screen === 'browse' && S.b && S.b.type === 'live') {
      var row = el && el.closest && el.closest('.row');
      if (row) {
        var x = S.b.view[+row.dataset.i];
        toggleFav(x);
        row.querySelector('.st').textContent = isFav(x) ? '★' : '';
        if (S.b.catId === '__fav' && !isFav(x)) {
          S.b.items = favItems();
          applyFilter();
          setFocus($('#bList .f') || $('#bCats .sel'));
        }
      }
    }
  }
  document.addEventListener('keydown', onKeyDown);
  window.__nativeKey = function (k) {
    onKeyDown({
      keyCode: k,
      target: document.activeElement || document.body,
      preventDefault: function () {}
    });
  };
  var rpcPending = {},
    rpcSequence = 0,
    profileEpoch = 0,
    lastSources = [],
    sourceItem = null,
    editingProfile = null,
    searchSequence = 0,
    searchTimer;
  function nativeRpc(action, data) {
    if (WEBOS) return window.SmartWebOS.request(action, data || {});
    return new Promise(function (resolve, reject) {
      if (!window.SPN || !SPN.request) return reject(new Error('Esta función necesita el APK de SmartPlay Órbita.'));
      var id = String(++rpcSequence),
        timeout = setTimeout(function () {
          delete rpcPending[id];
          reject(new Error('El proveedor no respondió a tiempo. Prueba otro perfil.'));
        }, 90000);
      rpcPending[id] = {
        resolve: resolve,
        reject: reject,
        timer: timeout
      };
      SPN.request(id, action, JSON.stringify(data || {}));
    });
  }
  window.__smartReply = function (id, value, error) {
    var p = rpcPending[id];
    if (!p) return;
    clearTimeout(p.timer);
    delete rpcPending[id];
    error ? p.reject(new Error(error)) : p.resolve(value);
  };
  function allProfiles() {
    var edits = store.get('providerEdits', {}),
      custom = store.get('customProviders', []);
    var result = SmartProviders.defaults.map(function (p) {
      return Object.assign({}, p, edits[p.id] || {});
    }).concat(custom).concat(store.get('customPlaylists', [])).concat(Object.keys(PROFILES).map(function (name, i) {
      return {
        id: 'original-' + i,
        name: name,
        kind: 'playlist',
        cfg: Object.assign({
          profileId: 'original-' + i
        }, PROFILES[name]),
        note: name === 'Casa 3' ? 'Lista M3U original de SmartPlay' : 'Conexión Xtream original de SmartPlay'
      };
    }));
    return result.filter(function (p, i) {
      return result.findIndex(function (q) {
        return q.id === p.id;
      }) === i;
    });
  }
  function activeProfileName() {
    var id = S.cfg && S.cfg.profileId;
    var p = allProfiles().find(function (p) {
      return p.id === id;
    });
    return p ? p.name : 'Mi lista IPTV';
  }
  function showProfiles(message) {
    profileEpoch++;
    searchSequence++;
    S.connectToken = (S.connectToken || 0) + 1;
    clearInterval(S.heroTimer);
    stopVideo();
    S.play = null;
    S.b = null;
    S.d = null;
    S.stack = [];
    S.focusMemo = {};
    S.cache = {};
    busy(false);
    show('profiles');
    var saved = store.get('cfg', {});
    $('#providerGrid').innerHTML = allProfiles().map(function (p) {
      var active = saved && saved.profileId === p.id;
      return '<button class="f provider-card' + (active ? ' chosen' : '') + '" data-activate="' + esc(p.id) + '">' + '<span class="provider-badge ' + esc(p.id) + '">' + esc(p.name.slice(0, 2).toUpperCase()) + '</span>' + '<strong>' + esc(p.name) + '</strong><small>' + esc(p.note || 'Complemento personalizado') + '</small><em>' + (active ? 'Último perfil utilizado' : p.kind === 'addon' && !p.url ? 'Configurar' : 'Abrir perfil') + '</em></button>';
    }).join('');
    $('#profileStatus').textContent = message || 'Selecciona un proveedor con OK. Puedes cambiarlo desde Inicio en cualquier momento.';
    setFocus($('#providerGrid .chosen') || $('#providerGrid .f'));
  }
  function activateProfile(_x9) {
    return _activateProfile.apply(this, arguments);
  }
  function _activateProfile() {
    _activateProfile = _asyncToGenerator(function* (id) {
      var p = allProfiles().find(function (p) {
        return p.id === id;
      });
      if (!p) return;
      if (p.kind === 'addon' && !p.url) {
        showAddons(id);
        return;
      }
      if (p.kind === 'playlist' && p.cfg.mode === 'x' && (!p.cfg.user || !p.cfg.pass)) {
        showSetup('', Object.assign({
          name: p.name
        }, p.cfg));
        return;
      }
      var epoch = ++profileEpoch;
      busy(true, 'Conectando con ' + p.name + '…');
      try {
        var cfg = p.kind === 'playlist' ? p.cfg : {
          mode: 'addon',
          profileId: p.id
        };
        yield connect(cfg);
        if (epoch !== profileEpoch) return;
        busy(false);
        enterHome(true);
        if (p.kind === 'addon') toast('Perfil activo: ' + p.name + '. La disponibilidad de vídeo depende de sus fuentes.');
      } catch (error) {
        if (epoch !== profileEpoch) return;
        busy(false);
        $('#profileStatus').textContent = p.name + ': ' + (error.message || T.noNet);
        toast(error.message || T.noNet, 6000);
        if (p.kind === 'playlist') {
          showSetup(error.message, Object.assign({
            name: p.name
          }, p.cfg));
          return;
        }
        if (/configur|manifiesto/i.test(error.message)) showAddons(id, error.message);
      }
    });
    return _activateProfile.apply(this, arguments);
  }
  function showAddons(id, message) {
    S.stack = [];
    show('addons');
    var providers = allProfiles().filter(function (p) {
      return p.kind === 'addon';
    });
    $('#addonList').innerHTML = providers.map(function (p) {
      return '<button class="f addon-entry" data-edit-provider="' + esc(p.id) + '"><strong>' + esc(p.name) + '</strong><span>' + esc(p.url ? 'Manifiesto guardado · pulsa para editar' : 'Pendiente de configuración') + '</span></button>';
    }).join('');
    $('#supplements').innerHTML = '<h3>Complementos de apoyo</h3>' + SmartProviders.supplements.map(function (s) {
      return '<p><b>' + esc(s.name) + '</b><br>' + esc(s.note) + '</p>';
    }).join('');
    editProvider(id || 'aiostreams');
    $('#addonStatus').textContent = message || 'Los enlaces personales se guardan solo en este dispositivo.';
    setFocus($('#addonList .f') || $('#addonName'));
  }
  function editProvider(id) {
    editingProfile = allProfiles().find(function (p) {
      return p.id === id;
    }) || null;
    $('#editTitle').textContent = editingProfile ? editingProfile.name : 'Añadir complemento';
    $('#editNote').textContent = editingProfile ? editingProfile.note || 'Complemento personalizado' : 'Pega el manifiesto HTTPS de tu proveedor.';
    $('#addonName').value = editingProfile ? editingProfile.name : '';
    $('#addonUrl').value = editingProfile ? editingProfile.url || '' : '';
    $('#configureAddon').classList.toggle('hidden', !editingProfile || !editingProfile.config);
    $('#addonStatus').textContent = '';
  }
  function saveAddon() {
    return _saveAddon.apply(this, arguments);
  }
  function _saveAddon() {
    _saveAddon = _asyncToGenerator(function* () {
      var url,
        name = $('#addonName').value.trim(),
        epoch = profileEpoch;
      try {
        url = SmartProviders.normalize($('#addonUrl').value.trim());
      } catch (error) {
        $('#addonStatus').textContent = error.message;
        return;
      }
      if (!name) {
        $('#addonStatus').textContent = 'Escribe un nombre para el perfil.';
        return;
      }
      busy(true, 'Comprobando el manifiesto…');
      try {
        var manifest = yield getJSON(url);
        if (!manifest.id || !Array.isArray(manifest.resources)) throw new Error('El enlace no contiene un manifiesto válido.');
        if (manifest.behaviorHints && manifest.behaviorHints.configurationRequired) throw new Error('Completa la configuración del proveedor y pega el manifiesto generado.');
        if (epoch !== profileEpoch) return;
        var id = editingProfile ? editingProfile.id : 'custom-' + Date.now();
        if (SmartProviders.defaults.some(function (p) {
          return p.id === id;
        })) {
          var edits = store.get('providerEdits', {});
          edits[id] = {
            url: url,
            name: name
          };
          store.set('providerEdits', edits);
        } else {
          var custom = store.get('customProviders', []),
            existing = custom.find(function (p) {
              return p.id === id;
            });
          if (existing) {
            existing.url = url;
            existing.name = name;
          } else custom.push({
            id: id,
            name: name,
            kind: 'addon',
            url: url
          });
          store.set('customProviders', custom);
        }
        busy(false);
        showProfiles('Manifiesto comprobado y guardado: ' + name);
        yield activateProfile(id);
      } catch (error) {
        busy(false);
        $('#addonStatus').textContent = error.message || T.noNet;
      }
    });
    return _saveAddon.apply(this, arguments);
  }
  function nativePlayback(_x0) {
    return _nativePlayback.apply(this, arguments);
  }
  function _nativePlayback() {
    _nativePlayback = _asyncToGenerator(function* (item) {
      sourceItem = item;
      if (!item.provider) {
        S.advanceAuto = false;
        S.pendingHistory = {
          item: item,
          id: 'iptv:' + (S.cfg.profileId || 'iptv') + ':' + item.key
        };
        SPN.openSource(JSON.stringify({
          source: {
            url: item.url
          },
          title: item.name,
          id: (S.cfg.profileId || 'iptv') + ':' + item.key,
          art: item.icon || '',
          live: item.type === 'live',
          next: nextQueueTitle(),
          previous: previousQueueTitle()
        }));
        return;
      }
      var epoch = profileEpoch,
        provider = S.P;
      busy(true, 'Buscando fuentes en ' + activeProfileName() + '…');
      try {
        var streams = yield provider.sources(item);
        if (epoch !== profileEpoch || provider !== S.P) return;
        busy(false);
        if (!streams.length) {
          S.advanceAuto = false;
          toast(item.type === 'live' ? 'Este canal figura en el catálogo, pero no tiene una fuente compatible publicada.' : 'El proveedor no devolvió fuentes para este título. Prueba otro perfil.', 6500);
          return;
        }
        lastSources = streams.map(function (s) {
          return Object.assign({}, s, {
            _profile: activeProfileName()
          });
        });
        if (S.advanceAuto || item.type === 'live' && lastSources.length === 1) {
          S.advanceAuto = false;
          var group = S.selectedSource && S.selectedSource.behaviorHints && S.selectedSource.behaviorHints.bingeGroup;
          var match = group ? lastSources.findIndex(function (s) {
            return !s._unavailableReason && s.behaviorHints && s.behaviorHints.bingeGroup === group;
          }) : -1;
          if (match < 0) match = lastSources.findIndex(function (s) {
            return !s._unavailableReason;
          });
          if (match >= 0) {
            launchSource(match);
            return;
          }
        }
        showSourceList();
      } catch (error) {
        if (epoch === profileEpoch) {
          busy(false);
          toast(error.message || T.noNet, 6500);
        }
      }
    });
    return _nativePlayback.apply(this, arguments);
  }
  function showSourceList() {
    if (S.screen !== 'sources') go('sources');
    $('#sourceTitle').textContent = sourceItem.name + ' · ' + activeProfileName() + ' · ' + lastSources.length + ' ' + tr('fuentes recibidas') + ' · ' + lastSources.filter(function (s) {
      return !s._unavailableReason;
    }).length + ' ' + tr('compatibles');
    if (WEBOS && window.SmartLG) SmartLG.sourceSummary(lastSources, sourceItem.name, activeProfileName());
    $('#sourceList').innerHTML = lastSources.map(function (s, i) {
      if (WEBOS && window.SmartLG) return SmartLG.sourceCard(s, i);
      var kind = s._unavailableReason ? 'NO COMPATIBLE' : s.infoHash ? 'TORRENT' : s.externalUrl ? 'SERVICIO EXTERNO' : 'HTTP / HLS';
      return '<button class="f source-entry" data-source="' + i + '"><span class="source-kind">' + kind + '</span><strong>' + esc(s.name || 'Fuente ' + (i + 1)) + '</strong><small>' + esc(s._unavailableReason || s.title || s.description || (s.infoHash ? 'Descarga temporal en disco · Media3' : s.externalUrl ? 'Se abrirá la aplicación o el navegador' : 'Reproductor Media3 / ExoPlayer')) + '</small></button>';
    }).join('');
    setFocus($('#sourceList .f'));
  }
  function launchSource(index) {
    var source = lastSources[index];
    if (!source || !sourceItem) return;
    if (source._unavailableReason) {
      toast(source._unavailableReason, 6500);
      return;
    }
    S.selectedSource = source;
    if (WEBOS) {
      webosPlayback(source, sourceItem);
      return;
    }
    S.pendingHistory = {
      item: sourceItem,
      id: (source._profile || 'iptv') + ':' + (sourceItem.videoId || sourceItem.key)
    };
    SPN.openSource(JSON.stringify({
      source: source,
      title: sourceItem.name,
      id: sourceItem.videoId || sourceItem.key,
      art: sourceItem.icon || '',
      live: sourceItem.type === 'live',
      next: nextQueueTitle(),
      previous: previousQueueTitle()
    }));
  }
  function queueIndex(direction) {
    var p = S.play;
    if (!p || !p.list || p.list.length < 2) return -1;
    if (p.kind === 'live') {
      for (var n = 1; n < p.list.length; n++) {
        var index = (p.idx + direction * n + p.list.length) % p.list.length,
          candidate = p.list[index];
        if (!candidate.meta || !Array.isArray(candidate.meta.streams) || candidate.meta.streams.length) return index;
      }
      return -1;
    }
    var index = p.idx + direction;
    return index >= 0 && index < p.list.length ? index : -1;
  }
  function nextQueueIndex() {
    return queueIndex(1);
  }
  function previousQueueIndex() {
    return queueIndex(-1);
  }
  function updateNextControl() {
    ['Next', 'Previous'].forEach(function (which) {
      var button = $('#osd' + which);
      if (!button) return;
      button.classList.toggle('hidden', (which === 'Next' ? nextQueueIndex() : previousQueueIndex()) < 0);
      var label = (which === 'Next' ? 'Siguiente ' : 'Anterior ') + (S.play && S.play.kind === 'live' ? 'canal' : 'episodio');
      button.setAttribute('aria-label', tr(label));
      button.title = tr(label);
    });
  }
  function applyWebosTracks() {
    if (!window.SmartSettings) return;
    function preferred(tracks, first, second, subtitles) {
      var codes = [first, second].filter(Boolean),
        found = -1;
      codes.some(function (code) {
        for (var i = 0; tracks && i < tracks.length; i++) {
          var language = String(tracks[i].language || '').toLowerCase();
          if (language === code || language.indexOf(code + '-') === 0) {
            found = i;
            return true;
          }
        }
        return false;
      });
      for (var i = 0; tracks && i < tracks.length; i++) if (subtitles) tracks[i].mode = SmartSettings.get('subAuto', true) && i === found ? 'showing' : 'disabled';else if (found >= 0) tracks[i].enabled = i === found;
    }
    preferred(vid.audioTracks, SmartSettings.get('audioPrimary', ''), SmartSettings.get('audioSecondary', ''), false);
    preferred(vid.textTracks, SmartSettings.get('subPrimary', ''), SmartSettings.get('subSecondary', ''), true);
  }
  function applyPreferences() {
    if (!window.SmartSettings) return;
    document.body.dataset.theme = SmartSettings.get('theme', 'orbit');
    document.body.classList.toggle('hide-poster-names', !SmartSettings.get('posterNames', true));
    document.body.classList.toggle('blur-episodes', SmartSettings.get('blurEpisodes', false));
    $('#osdClock').style.display = SmartSettings.get('clock', false) ? '' : 'none';
    var cue = $('#cueAppearance');
    if (!cue) {
      cue = document.createElement('style');
      cue.id = 'cueAppearance';
      document.head.appendChild(cue);
    }
    var colors = {
      white: '#fff',
      black: '#000',
      yellow: '#ffed66',
      cyan: '#85edeb',
      transparent: 'transparent'
    };
    cue.textContent = 'video::cue{color:' + colors[SmartSettings.get('subText', 'white')] + ';background-color:' + colors[SmartSettings.get('subBg', 'transparent')] + ';font-size:' + Math.round(26 * SmartSettings.get('subSize', 100) / 100) + 'px;font-weight:' + (SmartSettings.get('subBold', false) ? 'bold' : 'normal') + ';text-shadow:1px 1px 2px ' + colors[SmartSettings.get('subEdge', 'black')] + '}';
    if (WEBOS) applyWebosTracks();
  }
  function nextQueueTitle() {
    var index = nextQueueIndex();
    return index < 0 ? '' : S.play.list[index].name;
  }
  function previousQueueTitle() {
    var index = previousQueueIndex();
    return index < 0 ? '' : S.play.list[index].name;
  }
  function playNextItem() {
    playQueueItem(1);
  }
  function playPreviousItem() {
    playQueueItem(-1);
  }
  function playQueueItem(direction) {
    var index = queueIndex(direction),
      p = S.play;
    if (index < 0) return;
    savePos(true);
    if (WEBOS) stopVideo();
    S.advanceAuto = true;
    if (p.kind === 'live') playLive(p.list[index], p.list, index);else playVod(p.list[index], p.list, index);
  }
  function webosPlayback(_x1, _x10) {
    return _webosPlayback.apply(this, arguments);
  }
  function _webosPlayback() {
    _webosPlayback = _asyncToGenerator(function* (source, item) {
      if (source.externalUrl) {
        window.SmartWebOS.openBrowser(source.externalUrl);
        return;
      }
      if (!S.play) S.play = S.lastQueue && S.lastQueue.item.key === item.key ? S.lastQueue : {
        kind: item.type === 'live' ? 'live' : 'vod',
        item: item,
        list: [item],
        idx: 0
      };
      var token = S.mediaRequest = (S.mediaRequest || 0) + 1;
      S.lgSource = source;
      var url = source.url;
      if (!url && source.infoHash) {
        var engine = store.get('webosEngine', '').replace(/\/+$/, '');
        if (!/^https?:\/\//i.test(engine)) {
          if (window.SmartLG) SmartLG.engineDialog();else toast('En LG los torrents necesitan un motor HTTP externo. Configúralo en Complementos.', 8000);
          return;
        }
        var trackers = (source.sources || []).filter(function (v) {
          return /^(tracker:|https?:|udp:)/.test(v);
        }).map(function (v) {
          return 'tr=' + enc(v.replace(/^tracker:/, ''));
        });
        url = engine + '/' + source.infoHash + '/' + (source.fileIdx == null ? -1 : source.fileIdx) + (trackers.length ? '?' + trackers.join('&') : '');
      }
      if (!/^https?:\/\//i.test(url || '')) {
        toast('Esta fuente no ofrece un enlace compatible con LG.', 6000);
        return;
      }
      busy(true, 'Preparando vídeo para LG…');
      try {
        var hints = source.behaviorHints || {},
          headers = hints.proxyHeaders && hints.proxyHeaders.request || {};
        var options = {};
        if (source.infoHash && window.SmartWebOS.prepare) {
          busy(true, 'Esperando datos del motor torrent (máximo 90 s)…');
          var prepared = yield window.SmartWebOS.prepare(url, headers, source.behaviorHints && source.behaviorHints.filename || '');
          options = prepared.options || {};
        }
        if (token !== S.mediaRequest) return;
        var playable = yield window.SmartWebOS.media(url, headers, options);
        if (token !== S.mediaRequest) return;
        busy(false);
        item.url = playable;
        setRect(true);
        S.full = true;
        startVideo(playable, store.get('pos:' + playable, 0));
        showOsd();
      } catch (error) {
        if (token !== S.mediaRequest) return;
        busy(false);
        if (window.SmartLG) SmartLG.playbackFailure(error.message || T.playErr);else toast(error.message || T.playErr, 7000);
      }
    });
    return _webosPlayback.apply(this, arguments);
  }
  window.__smartError = function (message) {
    busy(false);
    toast(message, 6000);
  };
  window.__smartPlaybackClosed = function (result) {
    busy(false);
    S.full = false;
    document.documentElement.classList.remove('nfull');
    try {
      var pending = S.pendingHistory;
      S.pendingHistory = null;
      if (pending && pending.item.type !== 'live' && SPN.savedPosition) {
        var pos = SPN.savedPosition(pending.id),
          recent = store.get('recent', []).filter(function (x) {
            return x.key !== pending.item.key;
          });
        if (pos > 5000 && result !== -1) {
          recent.unshift(Object.assign({}, pending.item, {
            _resume: true,
            _position: pos
          }));
        }
        store.set('recent', recent.slice(0, 15));
      }
    } catch (ignored) {}
    if (result === 3 && previousQueueIndex() >= 0) {
      playPreviousItem();
      return;
    }
    if (result === -1 && nextQueueIndex() >= 0) {
      playNextItem();
      return;
    }
    if (result === 1 && sourceItem && sourceItem.provider && lastSources.length) showSourceList();else focusFirst();
  };
  function remoteSearch() {
    var context = S.b,
      provider = S.P,
      request = ++searchSequence;
    context.query = this.value.trim();
    if (!context.query && context.baseItems) context.items = context.baseItems;
    applyFilter();
    clearTimeout(searchTimer);
    if (!provider.search || context.query.length < 2) return;
    var query = context.query;
    searchTimer = setTimeout(_asyncToGenerator(function* () {
      try {
        var results = yield provider.search(context.type, query);
        if (request !== searchSequence || S.b !== context || S.P !== provider || !results) return;
        context.items = results;
        applyFilter();
      } catch (ignored) {}
    }), 500);
  }
  document.addEventListener('click', function (event) {
    var b = event.target.closest && event.target.closest('.f');
    if (!b) return;
    if (b.id === 'heroPlay' || b.id === 'heroInfo') {
      if (S.heroItem) openHomeItem(S.heroItem);else openBrowse('movies');
      return;
    }
    if (b.dataset.account) {
      openAccount(b.dataset.account);
      return;
    }
    if (b.dataset.accountTab) {
      renderAccount(b.dataset.accountTab);
      return;
    }
    if (b.dataset.plan || b.dataset.billingPending) {
      toast('Facturación no conectada. No se realizará ningún cobro.', 4200);
      return;
    }
    if (b.id === 'accountBack') {
      back();
      return;
    }
    if (b.dataset.home) {
      enterHome(false);
      return;
    }
    if (b.dataset.featured !== undefined) {
      var item = S.featured[+b.dataset.featured];
      if (item) openHomeItem(item);
      return;
    }
    if (b.dataset.activate) {
      activateProfile(b.dataset.activate);
      return;
    }
    if (b.dataset.editProvider) {
      editProvider(b.dataset.editProvider);
      setFocus($('#addonUrl'));
      return;
    }
    if (b.dataset.source !== undefined) {
      launchSource(+b.dataset.source);
      return;
    }
    if (b.id === 'homeProfile' || b.id === 'setupProfiles' || b.id === 'addonsBack') showProfiles();else if (b.id === 'myPlaylist') showSetup('', {
      mode: 'x'
    });else if (b.id === 'manageAddons') showAddons();else if (b.id === 'saveAddon') saveAddon();else if (b.id === 'newAddon') {
      editProvider(null);
      setFocus($('#addonName'));
    } else if (b.id === 'configureAddon' && editingProfile && editingProfile.config) {
      if (WEBOS) window.SmartWebOS.openBrowser(editingProfile.config);else SPN.openBrowser(editingProfile.config);
    } else if (b.id === 'saveWebosEngine') {
      var endpoint = $('#webosEngine').value.trim().replace(/\/+$/, '');
      if (endpoint && !/^https?:\/\/[^\s]+$/i.test(endpoint)) {
        toast('Introduce una dirección HTTP o HTTPS válida.');
        return;
      }
      store.set('webosEngine', endpoint);
      toast('Motor externo guardado.');
    } else if (b.id === 'sourcesBack') back();
  });
  window.__smartSettingsAction = function () {
    var _ref3 = _asyncToGenerator(function* (action) {
      if (action === 'profiles') {
        showProfiles();
        return;
      }
      if (action === 'addons') {
        showAddons();
        return;
      }
      if (action === 'diagnostic') {
        var diagnostic = SmartSettings.get('lastFailure', '');
        if (NATIVE && SPN.settings) {
          try {
            diagnostic = JSON.parse(SPN.settings()).lastFailure || '';
          } catch (ignored) {}
        }
        toast(diagnostic || 'Sin fallos guardados.', 8000);
        return;
      }
      if (action === 'clear') {
        if (NATIVE && SPN.clearHistory) SPN.clearHistory();
        Object.keys(localStorage).forEach(function (k) {
          if (/^spl_(?:profile:.*:)?(?:pos:|recent$)/.test(k)) localStorage.removeItem(k);
        });
        toast('Historial y progreso borrados.');
        return;
      }
      if (action === 'engine') {
        var value = $('#prefEngine').value.trim().replace(/\/+$/, '');
        if (!/^https?:\/\/[^\s]+$/i.test(value)) {
          toast('Introduce una URL HTTP o HTTPS válida.');
          return;
        }
        try {
          if (WEBOS) store.set('webosEngine', value);else SmartSettings.set('engine', value);
          toast('Servidor guardado.');
        } catch (error) {
          toast(error.message);
        }
        return;
      }
      if (action === 'check') {
        var endpoint = WEBOS ? store.get('webosEngine', '') : SmartSettings.get('engine', '');
        busy(true, 'Comprobando servidor…');
        try {
          yield getText(endpoint.replace(/\/+$/, '') + '/settings', 15000);
          toast('Servidor conectado.');
        } catch (error) {
          toast('Servidor no disponible.');
        } finally {
          busy(false);
        }
      }
    });
    return function (_x11) {
      return _ref3.apply(this, arguments);
    };
  }();
  if (window.SmartSettings) {
    SmartSettings.onChange(applyPreferences);
    applyPreferences();
  }
  function boot() {
    return _boot.apply(this, arguments);
  }
  function _boot() {
    _boot = _asyncToGenerator(function* () {
      if (NATIVE && SPN.legacyProfiles && !store.get('legacyImported', false)) {
        try {
          var incoming = JSON.parse(SPN.legacyProfiles()),
            lists = store.get('customPlaylists', []);
          incoming.forEach(function (p) {
            if (!lists.some(function (x) {
              return x.id === p.id;
            })) lists.push(p);
          });
          store.set('customPlaylists', lists);
          store.set('legacyImported', true);
        } catch (ignored) {}
      }
      showProfiles();
    });
    return _boot.apply(this, arguments);
  }
  window.__spl = {
    S: S
  };
  if (WEBOS) window.__spl.lg = {
    retry: function () {
      if (S.lgSource && S.play) webosPlayback(S.lgSource, S.play.item);
    },
    more: renderMore,
    next: playNextItem,
    previous: playPreviousItem,
    show: showOsd,
    hide: hideOsd,
    leave: exitFull,
    stop: function () {
      savePos(true);
      stopVideo();
    },
    hasSources: function () {
      return !!(sourceItem && sourceItem.provider && lastSources.length);
    },
    sources: function () {
      savePos(true);
      stopVideo();
      showSourceList();
    },
    engine: function () {
      showAddons();
      var field = $('#webosEngine');
      if (field) setFocus(field);
    }
  };
  boot();
})();