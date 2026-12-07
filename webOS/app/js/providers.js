function asyncGeneratorStep(n, t, e, r, o, a, c) { try { var i = n[a](c), u = i.value; } catch (n) { return void e(n); } i.done ? t(u) : Promise.resolve(u).then(r, o); }
function _asyncToGenerator(n) { return function () { var t = this, e = arguments; return new Promise(function (r, o) { var a = n.apply(t, e); function _next(n) { asyncGeneratorStep(a, r, o, _next, _throw, "next", n); } function _throw(n) { asyncGeneratorStep(a, r, o, _next, _throw, "throw", n); } _next(void 0); }); }; }
(function (root) {
  'use strict';

  var CINEMETA = 'https://fonte.example.invalid/manifest.json';
  var defaults = [{
    id: 'saimo',
    name: 'Saimo',
    kind: 'saimo',
    note: 'TV en vivo, películas, series, anime y doramas'
  }, {
    id: 'fenix',
    name: 'FenixFlix',
    kind: 'addon',
    url: 'https://fonte.example.invalid/manifest.json',
    config: 'https://fonte.example.invalid/',
    note: 'Catálogo y fuentes de FenixFlix'
  }, {
    id: 'torrentio',
    name: 'Torrentio',
    kind: 'addon',
    url: 'https://fonte.example.invalid/manifest.json',
    note: 'Fuentes torrent · catálogo de Cinemeta'
  }, {
    id: 'comet',
    name: 'Comet',
    kind: 'addon',
    url: 'https://fonte.example.invalid/manifest.json',
    config: 'https://fonte.example.invalid/configure',
    note: 'Fuentes de Comet · catálogo de Cinemeta'
  }, {
    id: 'mediafusion',
    name: 'MediaFusion',
    kind: 'addon',
    url: 'https://fonte.example.invalid/manifest.json',
    config: 'https://fonte.example.invalid/app/configure',
    note: 'Puede requerir configurar el proveedor'
  }, {
    id: 'aiostreams',
    name: 'AIOStreams',
    kind: 'addon',
    url: '',
    config: 'https://fonte.example.invalid/stremio/configure',
    note: 'Introduce tu manifiesto personal para activarlo'
  }, {
    id: 'youtube',
    name: 'YouTube',
    kind: 'addon',
    url: 'https://fonte.example.invalid/manifest.json',
    note: 'Catálogos de canales de YouTube · apertura externa'
  }, {
    id: 'watchhub',
    name: 'WatchHub',
    kind: 'addon',
    url: 'https://fonte.example.invalid/manifest.json',
    note: 'Dónde ver un título · abre el servicio correspondiente'
  }];
  var supplements = [{
    name: 'Cinemeta',
    url: CINEMETA,
    note: 'Fichas, catálogos y episodios para proveedores de fuentes'
  }, {
    name: 'OpenSubtitles',
    url: 'https://fonte.example.invalid/manifest.json',
    note: 'Subtítulos disponibles desde el reproductor Media3'
  }];
  function base(u) {
    return String(u || '').replace(/^stremio:\/\//, 'https://').replace(/\/+$/, '').replace(/\/manifest\.json$/, '');
  }
  function normalize(u) {
    var parsed = new URL(base(u));
    if (parsed.protocol !== 'https:' || parsed.username || parsed.password || parsed.search || parsed.hash) throw new Error('Introduce un enlace HTTPS de manifest.json válido.');
    return parsed.href.replace(/\/$/, '') + '/manifest.json';
  }
  function path(u, resource, type, id, extra) {
    return base(u) + '/' + resource + '/' + encodeURIComponent(type) + '/' + encodeURIComponent(id) + (extra ? '/' + extra : '') + '.json';
  }
  function list(a) {
    return Array.isArray(a) ? a : [];
  }
  function normalizeStreams(streams) {
    return list(streams).map(function (raw) {
      var source = raw && typeof raw === 'object' ? Object.assign({}, raw) : {
        name: 'Fuente',
        _unavailableReason: 'El proveedor devolvió una fuente sin datos de reproducción.'
      };
      ['url', 'externalUrl', 'infoHash'].forEach(function (k) {
        if (typeof source[k] === 'string') source[k] = source[k].trim();
      });
      if (/^magnet:\?/i.test(source.url || '')) {
        try {
          var query = new URL(source.url).searchParams,
            hash = String(query.get('xt') || '').replace(/^urn:btih:/i, '');
          if (/^[a-f0-9]{40}$/i.test(hash)) {
            source.infoHash = hash.toLowerCase();
            delete source.url;
            source.sources = list(source.sources).concat(query.getAll('tr').map(function (t) {
              return 'tracker:' + t;
            }));
          }
        } catch (ignored) {}
      }
      if (!source.url && !source.externalUrl && /^[A-Za-z0-9_-]{11}$/.test(source.ytId || '')) source.externalUrl = 'https://fonte.example.invalid/watch?v=' + source.ytId;
      if (!/^https?:\/\//i.test(source.url || '') && !source.externalUrl && !/^[a-f0-9]{40}$/i.test(source.infoHash || '')) source._unavailableReason = 'El proveedor no incluyó un enlace compatible para esta opción.';
      return source;
    }).sort(function (a, b) {
      function rank(s) {
        return s._unavailableReason ? 3 : /^https?:\/\//i.test(s.url || '') ? 0 : s.infoHash ? 1 : 2;
      }
      function peers(s) {
        var m = String(s.title || s.description || '').match(/👤[\s:]*(\d+)/);
        return Number(s.seeders == null ? m ? m[1] : -1 : s.seeders);
      }
      return rank(a) - rank(b) || peers(b) - peers(a);
    });
  }
  function extraPath(values) {
    return Object.keys(values || {}).sort().map(function (k) {
      return encodeURIComponent(k) + '=' + encodeURIComponent(values[k]);
    }).join('&');
  }
  function resource(m, name, type, id) {
    return list(m.resources).some(function (r) {
      if (typeof r === 'string') return r === name;
      return r.name === name && (!r.types || r.types.indexOf(type) >= 0) && (!r.idPrefixes || r.idPrefixes.some(function (prefix) {
        return id.indexOf(prefix) === 0;
      }));
    });
  }
  function item(meta, profile) {
    var series = meta.type === 'series' || meta.type === 'anime' || meta.type === 'dorama';
    return {
      key: profile.id + ':' + meta.id,
      sid: series ? meta.id : null,
      name: meta.name || meta.title || meta.id,
      type: series ? 'series' : /^(tv|channel|live|radio)$/.test(meta.type) ? 'live' : 'movies',
      icon: meta.poster || meta.logo || '',
      rating: Number(meta.imdbRating) || 0,
      plot: meta.description || '',
      meta: meta,
      provider: profile.id,
      addonType: meta.type,
      videoId: meta.id
    };
  }
  function episode(v, parent, profile) {
    return {
      key: profile.id + ':' + v.id,
      name: v.title || v.name || 'Episodio ' + v.episode,
      num: Number(v.episode) || 0,
      type: 'movies',
      icon: v.thumbnail || parent.icon,
      meta: parent.meta,
      provider: profile.id,
      addonType: parent.addonType,
      videoId: v.id,
      parent: parent,
      streams: v.streams
    };
  }
  function create(_x, _x2, _x3, _x4) {
    return _create.apply(this, arguments);
  }
  function _create() {
    _create = _asyncToGenerator(function* (profile, net, rpc, settings) {
      function cinemaEnabled() {
        return !settings || settings.get('cinemeta', true);
      }
      if (profile.kind === 'saimo') return saimo(profile, rpc, net, settings);
      if (!profile.url) throw new Error('Configura este perfil con tu enlace personal de manifest.json.');
      var manifest = yield net(profile.url);
      if (!manifest || !manifest.id || !Array.isArray(manifest.resources)) throw new Error('El proveedor no devolvió un manifiesto válido.');
      if (manifest.behaviorHints && manifest.behaviorHints.configurationRequired) throw new Error('El proveedor requiere configuración. Abre Configurar y guarda su manifiesto personal.');
      var catalogs = {},
        pages = {},
        metaCache = {},
        cinema;
      var fenix = profile.id === 'fenix' || /^https:\/\/fenixflix\.fenixhub\.online\//i.test(profile.url);
      function cm() {
        return _cm.apply(this, arguments);
      }
      function _cm() {
        _cm = _asyncToGenerator(function* () {
          if (!cinema) cinema = yield net(CINEMETA);
          return cinema;
        });
        return _cm.apply(this, arguments);
      }
      function metadata(_x14) {
        return _metadata.apply(this, arguments);
      }
      function _metadata() {
        _metadata = _asyncToGenerator(function* (x) {
          if (metaCache[x.videoId]) return metaCache[x.videoId];
          var m;
          if (resource(manifest, 'meta', x.addonType, x.videoId)) {
            try {
              m = (yield net(path(profile.url, 'meta', x.addonType, x.videoId))).meta;
            } catch (e) {}
          }
          if (!m && cinemaEnabled() && /^tt\d+$/.test(x.videoId)) m = (yield net(path(CINEMETA, 'meta', x.addonType, x.videoId))).meta;
          m = m || x.meta;
          metaCache[x.videoId] = m;
          x.meta = m;
          x.icon = m.poster || x.icon;
          x.plot = m.description || x.plot;
          return m;
        });
        return _metadata.apply(this, arguments);
      }
      return {
        kind: 'addon',
        profile: profile,
        manifest: manifest,
        info: {},
        cats: function () {
          var _cats2 = _asyncToGenerator(function* (type) {
            var wanted = type === 'movies' ? ['movie'] : type === 'series' ? ['series'] : ['tv', 'channel'];
            var entries = list(manifest.catalogs).filter(function (c) {
              return wanted.indexOf(c.type) >= 0;
            });
            var catalogManifest = profile.url;
            if (!entries.length && type !== 'live' && cinemaEnabled()) {
              entries = list((yield cm()).catalogs).filter(function (c) {
                return wanted.indexOf(c.type) >= 0;
              });
              catalogManifest = CINEMETA;
            }
            entries = entries.map(function (c) {
              return Object.assign({}, c, {
                _manifest: catalogManifest
              });
            });
            if (fenix && cinemaEnabled() && type !== 'live' && catalogManifest !== CINEMETA && resource(manifest, 'stream', wanted[0], 'tt1234567')) {
              var support;
              try {
                support = yield cm();
              } catch (ignored) {
                support = {};
              }
              list(support.catalogs).filter(function (c) {
                return wanted.indexOf(c.type) >= 0 && !list(c.extra).some(function (e) {
                  return e.isRequired;
                });
              }).forEach(function (c) {
                entries.push(Object.assign({}, c, {
                  name: 'Explorar · ' + (c.name || c.id) + ' (Cinemeta)',
                  _manifest: CINEMETA
                }));
              });
            }
            var output = [];
            entries.forEach(function (c) {
              var extras = list(c.extra),
                variants = [{
                  values: {},
                  labels: []
                }];
              extras.filter(function (e) {
                return e.isRequired;
              }).forEach(function (e) {
                var next = [];
                if (e.name === 'skip') {
                  variants.forEach(function (v) {
                    v.values.skip = '0';
                  });
                  return;
                }
                list(e.options).forEach(function (option) {
                  variants.forEach(function (v) {
                    var values = Object.assign({}, v.values);
                    values[e.name] = option;
                    next.push({
                      values: values,
                      labels: v.labels.concat([String(option)])
                    });
                  });
                });
                variants = next;
              });
              var genre = extras.find(function (e) {
                return e.name === 'genre' && !e.isRequired && list(e.options).length;
              });
              if (genre) {
                var expanded = variants.slice();
                variants.forEach(function (v) {
                  list(genre.options).forEach(function (option) {
                    var values = Object.assign({}, v.values);
                    values.genre = option;
                    expanded.push({
                      values: values,
                      labels: v.labels.concat([String(option)])
                    });
                  });
                });
                variants = expanded;
              }
              variants.forEach(function (v) {
                var id = type + ':' + output.length;
                catalogs[id] = {
                  manifest: c._manifest || catalogManifest,
                  catalog: c,
                  values: v.values
                };
                output.push({
                  id: id,
                  name: (c.name || c.id) + (v.labels.length ? ' · ' + v.labels.join(' · ') : '')
                });
              });
            });
            return output;
          });
          function cats(_x15) {
            return _cats2.apply(this, arguments);
          }
          return cats;
        }(),
        items: function () {
          var _items2 = _asyncToGenerator(function* (type, id) {
            var entry = catalogs[id];
            if (!entry) return [];
            var extra = extraPath(entry.values),
              r = yield net(path(entry.manifest, 'catalog', entry.catalog.type, entry.catalog.id, extra));
            var metas = list(r.metas),
              items = metas.map(function (m) {
                return item(m, profile);
              });
            pages[id] = {
              offset: metas.length,
              seen: new Set(items.map(function (x) {
                return x.key;
              })),
              done: !metas.length
            };
            return items;
          });
          function items(_x16, _x17) {
            return _items2.apply(this, arguments);
          }
          return items;
        }(),
        canMore: function (id) {
          var entry = catalogs[id],
            page = pages[id];
          return !!(entry && page && !page.done && (fenix || list(entry.catalog.extra).some(function (e) {
            return e.name === 'skip';
          }) || list(entry.catalog.extraSupported).indexOf('skip') >= 0));
        },
        more: function () {
          var _more = _asyncToGenerator(function* (type, id) {
            var entry = catalogs[id],
              page = pages[id];
            if (!entry || !page || page.done) return [];
            var values = Object.assign({}, entry.values, {
              skip: String(page.offset)
            });
            var r = yield net(path(entry.manifest, 'catalog', entry.catalog.type, entry.catalog.id, extraPath(values)));
            var metas = list(r.metas),
              fresh = [];
            metas.forEach(function (m) {
              var x = item(m, profile);
              if (!page.seen.has(x.key)) {
                page.seen.add(x.key);
                fresh.push(x);
              }
            });
            page.offset += metas.length;
            page.done = !metas.length || !fresh.length;
            return fresh;
          });
          function more(_x18, _x19) {
            return _more.apply(this, arguments);
          }
          return more;
        }(),
        search: function () {
          var _search = _asyncToGenerator(function* (type, query) {
            var wanted = type === 'movies' ? 'movie' : type === 'series' ? 'series' : 'channel';
            var c = list(manifest.catalogs).find(function (c) {
              return c.type === wanted && list(c.extra).some(function (e) {
                return e.name === 'search';
              });
            });
            var url = profile.url;
            if (!c && type !== 'live' && cinemaEnabled()) {
              url = CINEMETA;
              c = list((yield cm()).catalogs).find(function (c) {
                return c.type === wanted && list(c.extra).some(function (e) {
                  return e.name === 'search';
                });
              });
            }
            if (!c) return null;
            var r = yield net(path(url, 'catalog', c.type, c.id, 'search=' + encodeURIComponent(query)));
            return list(r.metas).map(function (m) {
              return item(m, profile);
            });
          });
          function search(_x20, _x21) {
            return _search.apply(this, arguments);
          }
          return search;
        }(),
        vodInfo: function () {
          var _vodInfo2 = _asyncToGenerator(function* (x) {
            var m = yield metadata(x);
            return {
              plot: m.description,
              genre: list(m.genres).join(' · '),
              duration: m.runtime,
              releasedate: m.releaseInfo
            };
          });
          function vodInfo(_x22) {
            return _vodInfo2.apply(this, arguments);
          }
          return vodInfo;
        }(),
        seriesInfo: function () {
          var _seriesInfo2 = _asyncToGenerator(function* (x) {
            var m = yield metadata(x),
              seasons = {};
            list(m.videos).forEach(function (v) {
              if (!v.id || v.released && Date.parse(v.released) > Date.now()) return;
              var sn = String(v.season == null ? 1 : v.season);
              (seasons[sn] = seasons[sn] || []).push(episode(v, x, profile));
            });
            Object.keys(seasons).forEach(function (k) {
              seasons[k].sort(function (a, b) {
                return a.num - b.num;
              });
            });
            return {
              info: {
                plot: m.description,
                genre: list(m.genres).join(' · ')
              },
              seasons: seasons
            };
          });
          function seriesInfo(_x23) {
            return _seriesInfo2.apply(this, arguments);
          }
          return seriesInfo;
        }(),
        sources: function () {
          var _sources2 = _asyncToGenerator(function* (x) {
            if (profile.id === 'youtube' && /^yt_id:/.test(x.videoId)) {
              var yt = x.videoId.split(':').pop();
              return [{
                name: 'YouTube',
                externalUrl: 'https://fonte.example.invalid/' + (/^UC/.test(yt) ? 'channel/' + yt : 'watch?v=' + encodeURIComponent(yt))
              }];
            }
            if (!resource(manifest, 'stream', x.addonType, x.videoId)) return [];
            var r = yield net(path(profile.url, 'stream', x.addonType, x.videoId));
            return normalizeStreams(r.streams);
          });
          function sources(_x24) {
            return _sources2.apply(this, arguments);
          }
          return sources;
        }()
      };
    });
    return _create.apply(this, arguments);
  }
  function saimo(profile, rpc, net, settings) {
    var resolved = {},
      descriptions = {},
      channels;
    function describe(_x5) {
      return _describe.apply(this, arguments);
    }
    function _describe() {
      _describe = _asyncToGenerator(function* (x) {
        if (settings && !settings.get('cinemeta', true)) return x.meta || {};
        if (!descriptions[x.key]) descriptions[x.key] = saimoDescription(x, rpc, net);
        return descriptions[x.key];
      });
      return _describe.apply(this, arguments);
    }
    function detail(_x6) {
      return _detail.apply(this, arguments);
    }
    function _detail() {
      _detail = _asyncToGenerator(function* (x) {
        var key = x.parent ? x.parent.key : x.key;
        if (!resolved[key]) resolved[key] = yield rpc('saimo.resolve', {
          item: x.meta
        });
        return resolved[key];
      });
      return _detail.apply(this, arguments);
    }
    return {
      kind: 'saimo',
      profile: profile,
      info: {},
      cats: function () {
        var _cats = _asyncToGenerator(function* (type) {
          if (type === 'live') {
            channels = yield rpc('saimo.live', {});
            var seen = {};
            channels.forEach(function (m) {
              seen[m.group || 'TV en vivo'] = true;
            });
            return [{
              id: '__all',
              name: 'Todos los canales · ' + channels.length
            }].concat(Object.keys(seen).sort().map(function (g) {
              return {
                id: g,
                name: g
              };
            }));
          }
          var types = type === 'movies' ? [['movie', 'Películas']] : [['series', 'Series'], ['anime', 'Anime'], ['dorama', 'Doramas']];
          var cats = [];
          types.forEach(function (t) {
            '#ABCDEFGHIJKLMNOPQRSTUVWXYZ'.split('').forEach(function (l) {
              cats.push({
                id: t[0] + ':' + l,
                name: t[1] + ' · ' + l
              });
            });
          });
          return cats;
        });
        function cats(_x7) {
          return _cats.apply(this, arguments);
        }
        return cats;
      }(),
      items: function () {
        var _items = _asyncToGenerator(function* (type, cat) {
          var ms;
          if (type === 'live') ms = list(channels).filter(function (m) {
            return cat === '__all' || (m.group || 'TV en vivo') === cat;
          });else {
            var split = cat.split(':');
            ms = yield rpc('saimo.browse', {
              type: split[0],
              letter: split[1]
            });
          }
          return ms.map(function (m) {
            return item(m, profile);
          });
        });
        function items(_x8, _x9) {
          return _items.apply(this, arguments);
        }
        return items;
      }(),
      vodInfo: function () {
        var _vodInfo = _asyncToGenerator(function* (x) {
          var m = yield describe(x);
          if (m.description) x.plot = m.description;
          if (m.poster) x.icon = m.poster;
          return {
            plot: m.description || 'Sinopsis no disponible para este título.',
            genre: list(m.genres).join(' · '),
            duration: m.runtime,
            releasedate: m.releaseInfo
          };
        });
        function vodInfo(_x0) {
          return _vodInfo.apply(this, arguments);
        }
        return vodInfo;
      }(),
      seriesInfo: function () {
        var _seriesInfo = _asyncToGenerator(function* (x) {
          var m = yield detail(x),
            seasons = {};
          x.meta = m;
          list(m.videos).forEach(function (v) {
            var k = String(v.season == null ? 1 : v.season);
            (seasons[k] = seasons[k] || []).push(episode(v, x, profile));
          });
          Object.keys(seasons).forEach(function (k) {
            seasons[k].sort(function (a, b) {
              return a.num - b.num;
            });
          });
          return {
            info: {},
            seasons: seasons
          };
        });
        function seriesInfo(_x1) {
          return _seriesInfo.apply(this, arguments);
        }
        return seriesInfo;
      }(),
      sources: function () {
        var _sources = _asyncToGenerator(function* (x) {
          if (x.streams) return x.streams;
          if (x.type === 'live' && x.meta && Array.isArray(x.meta.streams)) return x.meta.streams;
          return list((yield detail(x)).streams);
        });
        function sources(_x10) {
          return _sources.apply(this, arguments);
        }
        return sources;
      }()
    };
  }
  function saimoDescription(_x11, _x12, _x13) {
    return _saimoDescription.apply(this, arguments);
  }
  function _saimoDescription() {
    _saimoDescription = _asyncToGenerator(function* (x, rpc, net) {
      var local = x.meta || {},
        m;
      try {
        local = yield rpc('saimo.metadata', {
          item: local
        });
      } catch (ignored) {}
      if (local.description) return local;
      var type = x.addonType === 'movie' ? 'movie' : 'series';
      var title = String(local.name || x.name || '').replace(/\s*\(\d{4}\)$/, '').trim();
      var year = String(local.year || '').slice(0, 4),
        tmdb = String(local._tmdbId || '');
      var clean = function (v) {
        return String(v || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().replace(/[^a-z0-9]+/g, ' ').trim();
      };
      try {
        var response = yield net(path(CINEMETA, 'catalog', type, 'top', 'search=' + encodeURIComponent(title)));
        var candidates = list(response.metas).filter(function (c) {
          return !year || !c.releaseInfo || String(c.releaseInfo).slice(0, 4) === year;
        }).slice(0, 5);
        for (var i = 0; i < candidates.length; i++) {
          try {
            m = (yield net(path(CINEMETA, 'meta', type, candidates[i].id))).meta;
            if (!m) continue;
            var matches = tmdb ? String(m.moviedb_id || '') === tmdb : clean(m.name) === clean(title) && (!year || String(m.year || m.releaseInfo || '').slice(0, 4) === year);
            if (matches && m.description) return Object.assign({}, local, {
              description: m.description,
              poster: local.poster || m.poster,
              genres: m.genres || local.genres,
              runtime: m.runtime,
              releaseInfo: m.releaseInfo
            });
          } catch (ignored) {}
        }
      } catch (ignored) {}
      return local;
    });
    return _saimoDescription.apply(this, arguments);
  }
  var exported = {
    defaults: defaults,
    supplements: supplements,
    create: create,
    normalize: normalize,
    path: path,
    item: item,
    normalizeStreams: normalizeStreams
  };
  if (typeof module !== 'undefined' && module.exports) module.exports = exported;else root.SmartProviders = exported;
})(typeof window !== 'undefined' ? window : this);