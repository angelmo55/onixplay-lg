  async function webosPlayback(source, item) {
    if (source.externalUrl) { window.SmartWebOS.openBrowser(source.externalUrl); return; }
    if(!S.play)S.play=S.lastQueue&&S.lastQueue.item.key===item.key?S.lastQueue:{kind:item.type==='live'?'live':'vod',item:item,list:[item],idx:0};
    var token=S.mediaRequest=(S.mediaRequest||0)+1;S.lgSource=source;
    var url = source.url;
    if (!url && source.infoHash) {
      var engine = store.get('webosEngine', '').replace(/\/+$/, '');
      if (!/^https?:\/\//i.test(engine)) { if(window.SmartLG)SmartLG.engineDialog();else toast('En LG los torrents necesitan un motor HTTP externo. Configúralo en Complementos.',8000);return; }
      var trackers = (source.sources || []).filter(function (v) { return /^(tracker:|https?:|udp:)/.test(v); }).map(function (v) { return 'tr=' + enc(v.replace(/^tracker:/, '')); });
      url = engine + '/' + source.infoHash + '/' + (source.fileIdx == null ? -1 : source.fileIdx) + (trackers.length ? '?' + trackers.join('&') : '');
    }
    if (!/^https?:\/\//i.test(url || '')) { toast('Esta fuente no ofrece un enlace compatible con LG.',6000); return; }
    busy(true, 'Preparando vídeo para LG…');
    try {
      var hints = source.behaviorHints || {}, headers = hints.proxyHeaders && hints.proxyHeaders.request || {};
      var options={};
      if(source.infoHash&&window.SmartWebOS.prepare){
        busy(true,'Esperando datos del motor torrent (máximo 90 s)…');
        var prepared=await window.SmartWebOS.prepare(url,headers,source.behaviorHints&&source.behaviorHints.filename||'');
        options=prepared.options||{};
      }
      if(token!==S.mediaRequest)return;
      var playable = await window.SmartWebOS.media(url, headers,options);
      if(token!==S.mediaRequest)return;
      busy(false); item.url = playable; setRect(true); S.full = true; startVideo(playable, store.get('pos:' + playable,0)); showOsd();
    } catch (error) { if(token!==S.mediaRequest)return;busy(false);if(window.SmartLG)SmartLG.playbackFailure(error.message||T.playErr);else toast(error.message||T.playErr,7000); }
  }
