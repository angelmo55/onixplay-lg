(function(){
 'use strict';
 var loadTimer;
 var app=window.__spl,api=app.lg,S=app.S,video=document.getElementById('vid'),modal=null,previousFocus,bar=document.querySelector('.bar');
 function $(id){return document.getElementById(id);}function text(s){return window.SmartSettings?SmartSettings.text(s):s;}
 function icon(path){return '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="'+path+'"/></svg>';}
 var paths={back:'M11 5v14l-9-7zM22 5v14l-9-7z',next:'M2 5v14l9-7zM13 5v14l9-7z',play:'M7 4v16l14-8z',pause:'M6 4h4v16H6zM14 4h4v16h-4z',audio:'M3 9h4l5-5v16l-5-5H3zM16 5v3a5 5 0 010 8v3a8 8 0 000-14z',subs:'M2 4h20v16H2zM5 9v6h5v-2H7v-2h3V9zM13 9v6h6v-2h-4v-2h4V9z',list:'M3 4h3v3H3zM9 4h12v3H9zM3 10h3v3H3zM9 10h12v3H9zM3 16h3v3H3zM9 16h12v3H9z',stop:'M5 5h14v14H5z'};
 var oldPrevious=$('osdPrevious'),oldNext=$('osdNext'),controls=document.createElement('div');controls.id='lgControls';
 function button(id,path,label){var b=document.createElement('button');b.id=id;b.className='f';b.innerHTML=icon(path)+'<small>'+text(label)+'</small>';b.setAttribute('aria-label',text(label));return b;}
 controls.appendChild(oldPrevious);controls.appendChild(button('lgRewind',paths.back,'Retroceder'));controls.appendChild(button('lgToggle',paths.pause,'Pausar'));controls.appendChild(button('lgForward',paths.next,'Adelantar'));controls.appendChild(oldNext);controls.appendChild(button('lgAudio',paths.audio,'Audio'));controls.appendChild(button('lgSubs',paths.subs,'Subtítulos'));controls.appendChild(button('lgSources',paths.list,'Fuentes'));controls.appendChild(button('lgGuide',paths.list,'Guía de TV'));controls.appendChild(button('lgStop',paths.stop,'Volver'));
 $('osdNavigation').remove();document.querySelector('.osd-bot').appendChild(controls);
 var status=document.createElement('div');status.id='lgPlaybackState';document.querySelector('.osd-bot').insertBefore(status,document.querySelector('.osd-line'));
 var liveLabel=document.createElement('span');liveLabel.id='lgLiveLabel';liveLabel.textContent=text('En directo');liveLabel.className='hidden';document.querySelector('.osd-line').appendChild(liveLabel);
 bar.classList.add('f');bar.tabIndex=0;bar.setAttribute('role','slider');bar.setAttribute('aria-label',text('Progreso del vídeo'));
 function focus(el){
  if(!el)return;var containers=[],node=el.parentElement;
  while(node&&node!==document.body){if(/^(bCats|bList|sourceList|providerGrid|dEps)$/.test(node.id)||node.classList.contains('lg-dialog')||node.classList.contains('s-body')||node.classList.contains('preview'))containers.push(node);node=node.parentElement;}
  var old=containers.map(function(c){return c.scrollTop;});el.focus();containers.forEach(function(c,i){c.scrollTop=old[i];});
  containers.forEach(function(c){var r=el.getBoundingClientRect(),q=c.getBoundingClientRect(),margin=18;if(r.bottom>q.bottom-margin)c.scrollTop+=r.bottom-q.bottom+margin;else if(r.top<q.top+margin)c.scrollTop-=q.top+margin-r.top;});
 }
 function browseKey(k){
  if(S.screen!=='browse'||!S.b||[37,38,39,40].indexOf(k)<0)return false;
  var cur=document.activeElement,cats=Array.prototype.slice.call($('bCats').querySelectorAll('.f')),c=cats.indexOf(cur),items=Array.prototype.slice.call($('bList').querySelectorAll('[data-i]')),index=items.indexOf(cur),next;
  if(c>=0){if(k===38)next=c?cats[c-1]:$('bBack');else if(k===40)next=cats[Math.min(c+1,cats.length-1)];else if(k===39)next=items[Math.min(S.b.lgFocusIndex||0,items.length-1)]||$('bSearch');else next=cur;focus(next);return true;}
  if(cur.id==='lgGuideBrowse'&&k===37){focus(items[Math.min(S.b.lgFocusIndex||0,items.length-1)]);return true;}
  if(cur.id==='bMore'){if(k===38){focus(items[items.length-1]);return true;}if(k===37){focus($('bCats').querySelector('.sel')||cats[0]);return true;}if(k===40)return true;return false;}
  if(index<0)return false;S.b.lgFocusIndex=index;
  if(k===39&&S.b.type==='live'){var guideButton=$('lgGuideBrowse');if(guideButton&&!epg.classList.contains('hidden'))focus(guideButton);return true;}
  var cols=1;if(S.b.type!=='live'){
   var firstTop=items[0].offsetTop;cols=Math.min(5,items.length);
   for(var i=1;i<items.length;i++){if(items[i].offsetTop>firstTop+2){cols=i;break;}}
  }
  if(k===37&&index%cols===0){focus($('bCats').querySelector('.sel')||cats[0]);return true;}
  if(k===39&&index%cols===cols-1)return true;
  var target=index+(k===38?-cols:k===40?cols:k===37?-1:1);
  if(target<0){focus($('bSearch'));return true;}
  if(target>=items.length){
   if(S.b.shown<S.b.view.length){api.more();items=Array.prototype.slice.call($('bList').querySelectorAll('[data-i]'));}
   if(target>=items.length){if(index<Math.floor((items.length-1)/cols)*cols)target=items.length-1;else{focus($('bMore')||cur);return true;}}
  }
  if(items[target]){S.b.lgFocusIndex=target;focus(items[target]);}return true;
 }
 document.addEventListener('focusin',function(e){var el=e.target;if(el&&el.classList&&el.classList.contains('f'))focusInView(el);});
 function focusInView(el){var node=el.parentElement;while(node&&node!==document.body){if(node.id==='bCats'||node.id==='bList'||node.id==='sourceList'){var r=el.getBoundingClientRect(),q=node.getBoundingClientRect();if(r.bottom>q.bottom-18)node.scrollTop+=r.bottom-q.bottom+18;else if(r.top<q.top+18)node.scrollTop-=q.top+18-r.top;}node=node.parentElement;}}
 function show(){api.show();}function seek(d){if(!S.play||S.play.kind==='live'||!isFinite(video.duration))return;video.currentTime=Math.max(0,Math.min(video.duration,video.currentTime+d));show();}
 function closeModal(){if(!modal)return;modal.remove();modal=null;if(S.full)show();focus(previousFocus);}
 function dialog(title,message,items){
  if(modal)closeModal();previousFocus=document.activeElement;modal=document.createElement('div');modal.className='lg-modal';modal.setAttribute('role','dialog');modal.setAttribute('aria-modal','true');
  var panel=document.createElement('div');panel.className='lg-dialog';var h=document.createElement('h2');h.id='lgDialogTitle';h.textContent=text(title);panel.appendChild(h);modal.setAttribute('aria-labelledby',h.id);
  if(message){var p=document.createElement('p');p.textContent=text(message);panel.appendChild(p);}
  items.forEach(function(item){var b=document.createElement('button');b.className='f pill'+(item.track?' track':'');b.textContent=text(item.label);b.onclick=function(){if(item.keepOpen)return;closeModal();if(item.action)item.action();};panel.appendChild(b);});modal.appendChild(panel);document.body.appendChild(modal);focus(panel.querySelector('button'));clearTimeout(S.osdTimer);
 }
 function engineDialog(){dialog('Reproducir torrents en LG','Esta fuente es un torrent. Para reproducirla en LG, conecta un motor HTTP externo desde Complementos. Los enlaces HTTP/HLS funcionan directamente.',[{label:'Cancelar'},{label:'Configurar motor',action:api.engine}]);}
 function tracks(sub){var list=sub?video.textTracks:video.audioTracks,items=[];
  if(sub)items.push({label:'Desactivados',track:true,action:function(){for(var j=0;list&&j<list.length;j++)list[j].mode='disabled';}});
  for(var i=0;list&&i<list.length;i++)(function(index){var track=list[index],selected=sub?track.mode==='showing':track.enabled;items.push({label:(selected?'✓ ':'')+(track.label||track.language||text(sub?'Subtítulos':'Audio')+' '+(index+1)),track:true,action:function(){for(var j=0;j<list.length;j++)if(sub)list[j].mode=j===index?'showing':'disabled';else list[j].enabled=j===index;}});})(i);
  var message=!list||!list.length?'Esta fuente no expone pistas seleccionables al reproductor de tu LG. Puedes probar otra fuente.':'';
  items.push({label:'Volver'});dialog(sub?'Subtítulos':'Audio',message,items);
 }
 function refresh(){
  var live=S.play&&S.play.kind==='live',paused=video.paused;
  $('lgToggle').innerHTML=icon(paused?paths.play:paths.pause)+'<small>'+text(paused?'Reproducir':'Pausar')+'</small>';
  $('lgToggle').setAttribute('aria-label',text(paused?'Reproducir':'Pausar'));
  $('lgRewind').disabled=$('lgForward').disabled=!!live;liveLabel.classList.toggle('hidden',!live);
  $('lgSources').disabled=!api.hasSources();
  $('lgGuide').classList.toggle('hidden',!live||!S.P||S.P.kind!=='saimo');
  if(live&&S.P&&S.P.kind==='saimo')requestEpg(S.play.item.name,false);
  oldPrevious.setAttribute('title',text(live?'Canal anterior':'Episodio anterior'));oldNext.setAttribute('title',text(live?'Siguiente canal':'Siguiente episodio'));
  bar.setAttribute('aria-valuemin','0');bar.setAttribute('aria-valuemax',String(isFinite(video.duration)?Math.floor(video.duration):0));bar.setAttribute('aria-valuenow',String(Math.floor(video.currentTime||0)));
 }
 document.addEventListener('click',function(e){var target=e.target.closest&&e.target.closest('#lgControls button');if(!target)return;var id=target.id;if(id==='lgToggle'){if(video.paused){var p=video.play();if(p&&p.catch)p.catch(function(){});}else video.pause();show();}else if(id==='lgRewind')seek(-SmartSettings.get('jump',10));else if(id==='lgForward')seek(SmartSettings.get('jump',10));else if(id==='lgAudio')tracks(false);else if(id==='lgSubs')tracks(true);else if(id==='lgSources')api.sources();else if(id==='lgGuide')openGuide(S.play.item.name);else if(id==='lgStop')api.leave();});
 bar.addEventListener('click',function(e){if(S.play&&S.play.kind!=='live'&&isFinite(video.duration)){var r=bar.getBoundingClientRect();if(r.width)video.currentTime=Math.max(0,Math.min(video.duration,(e.clientX-r.left)/r.width*video.duration));show();}});
 ['play','pause','timeupdate','loadedmetadata'].forEach(function(name){video.addEventListener(name,refresh);});
 video.addEventListener('loadstart',function(){status.textContent=text('Cargando vídeo…');});
 video.addEventListener('waiting',function(){status.textContent=text('Cargando vídeo…');});video.addEventListener('playing',function(){status.textContent=text(S.play&&S.play.kind==='live'?'En directo':'Reproduciendo');});video.addEventListener('error',function(){status.textContent=text('No se pudo reproducir esta fuente.');});
 function escape(value){return String(value==null?'':value).replace(/[&<>"']/g,function(c){return {'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c];});}
 function compact(value){return String(value||'').replace(/\s+/g,' ').trim();}
 function sourceCard(source,index){
  var raw=compact(source.title||source.description),name=compact(source.name)||text('Fuente')+' '+(index+1),quality=/(2160p|1080p|720p|480p|4k|HDR10\+?|Dolby Vision)/i.exec(name+' '+raw),size=/(\d+[.,]?\d*\s*(?:GB|GiB|MB|MiB))/i.exec(raw),peers=/👤[\s:]*(\d+)/.exec(raw);
  var torrent=!!source.infoHash,kind=source._unavailableReason?'NO COMPATIBLE':torrent?'TORRENT':source.externalUrl?'SERVICIO EXTERNO':'HTTP / HLS',details=[text(kind)];
  if(quality)details.push(quality[1].toUpperCase());if(size)details.push(size[1]);if(peers)details.push(peers[1]+' '+text('pares'));
  if(torrent&&!/^https?:\/\//i.test(JSON.parse(localStorage.getItem('spl_webosEngine')||'""')))details.push(text('Necesita motor externo'));
  return '<button class="f source-entry" data-source="'+index+'"><span class="source-kind">'+escape(details.join(' · '))+'</span><strong>'+escape(name)+'</strong><small>'+escape(compact(source._unavailableReason)||raw||text(source.externalUrl?'Se abrirá el servicio externo':'Vídeo directo'))+'</small></button>';
 }
 function sourceSummary(sources,title,profile){
  var torrents=sources.filter(function(s){return !!s.infoHash;}).length,direct=sources.filter(function(s){return !s.infoHash&&!s._unavailableReason&&!s.externalUrl;}).length;
  $('sourceTitle').textContent=title+' · '+profile+' · '+sources.length+' '+text('opciones')+' · '+direct+' HTTP/HLS · '+torrents+' torrents';
  var note=$('lgSourceNote');if(!note){note=document.createElement('div');note.id='lgSourceNote';$('sources').appendChild(note);}
  note.innerHTML='';var message=document.createElement('span');message.textContent=text(torrents?'En LG, las fuentes torrent necesitan un motor HTTP externo. Los enlaces HTTP/HLS se reproducen directamente.':'Elige una fuente con OK. Puedes volver y probar otra si no está disponible.');note.appendChild(message);
  if(torrents){var configure=document.createElement('button');configure.className='f pill';configure.textContent=text('Configurar motor');configure.onclick=api.engine;note.appendChild(configure);}
 }
 var epgCache={},epgSequence=0,epgTimer,epgChannel='';
 var epg=document.createElement('div');epg.id='lgEpg';epg.className='hidden';epg.innerHTML='<h3>'+text('Guía de TV')+'</h3><p id="lgEpgNow"></p><p id="lgEpgNext"></p><button id="lgGuideBrowse" class="f pill">'+text('Ver programación')+'</button>';
 document.querySelector('.preview').appendChild(epg);$('lgGuideBrowse').onclick=function(){if(epgChannel)openGuide(epgChannel);};
 function clockAt(ms){var date=new Date(ms);return ('0'+date.getHours()).slice(-2)+':'+('0'+date.getMinutes()).slice(-2);}
 function epgRows(data){return (data.programmes||[]).filter(function(p){return p.end>Date.now();});}
 function requestEpg(channel,force){
  var old=epgCache[channel];if(!force&&old&&old.until>Date.now())return old.task;
  var task=window.SmartWebOS.request('saimo.guide',{channel:channel}).catch(function(){return {programmes:[],unavailable:true};});epgCache[channel]={until:Date.now()+300000,task:task};return task;
 }
 function openGuide(channel){
  dialog('Guía de TV',channel+' · '+text('Cargando programación…'),[{label:'Volver'}]);var activeModal=modal;
  requestEpg(channel,false).then(function(data){if(modal!==activeModal)return;var rows=epgRows(data),now=Date.now(),items=[{label:'Volver'}];
   rows.forEach(function(p){items.push({label:clockAt(p.start)+'–'+clockAt(p.end)+' · '+(p.start<=now?text('Ahora')+' · ':'')+p.title,track:true,keepOpen:true});});
   if(data.website)items.push({label:'Abrir guía web',action:function(){window.SmartWebOS.openBrowser(data.website);}});
   dialog(text('Guía de TV')+' · '+channel,rows.length?text('Horarios según la zona horaria del televisor.'):'No hay programación publicada para este canal.',items);
  });
 }
 function showEpg(channel){
  epgChannel=channel;var sequence=++epgSequence;epg.classList.remove('hidden');$('lgEpgNow').textContent=text('Cargando programación…');$('lgEpgNext').textContent='';
  requestEpg(channel,false).then(function(data){if(sequence!==epgSequence||epgChannel!==channel)return;var rows=epgRows(data),now=Date.now(),current=rows.filter(function(p){return p.start<=now&&p.end>now;})[0],next=rows.filter(function(p){return p.start>now;})[0];
   $('lgEpgNow').textContent=current?text('Ahora')+' · '+clockAt(current.start)+'–'+clockAt(current.end)+' · '+current.title:text('Sin programación actual');
   $('lgEpgNext').textContent=next?text('Después')+' · '+clockAt(next.start)+' · '+next.title:text('Sin próximo programa publicado');
  });
 }
 document.addEventListener('focusin',function(e){var row=e.target.closest&&e.target.closest('#bList .row');clearTimeout(epgTimer);if(!S.P||S.P.kind!=='saimo'||!S.b||S.b.type!=='live'){epg.classList.add('hidden');epgChannel='';return;}if(!row)return;var item=S.b.view[Number(row.dataset.i)];if(item)epgTimer=setTimeout(function(){showEpg(item.name);},250);});
 setInterval(function(){if(!S.full&&S.screen==='browse'&&S.b&&S.b.type==='live'&&S.P&&S.P.kind==='saimo'&&epgChannel)showEpg(epgChannel);},60000);
 function cancelLoading(){clearTimeout(loadTimer);loadTimer=null;}
 function playbackFailure(message){cancelLoading();api.stop();dialog('No se pudo iniciar el vídeo',message,[{label:'Cambiar fuente',action:api.sources},{label:'Reintentar',action:api.retry},{label:'Volver',action:api.leave}]);}
 function watchLoading(){cancelLoading();if(!S.play)return;loadTimer=setTimeout(function(){if(S.play)playbackFailure('La fuente no inició el vídeo a tiempo. El motor puede estar sin datos o el formato puede no ser compatible con tu LG. Prueba otra fuente.');},60000);}
 video.addEventListener('loadstart',watchLoading);video.addEventListener('waiting',watchLoading);video.addEventListener('playing',cancelLoading);video.addEventListener('pause',cancelLoading);video.addEventListener('ended',cancelLoading);
 video.addEventListener('error',function(){if(!video.getAttribute('src'))return;var error=video.error,code=error&&error.code;playbackFailure(code===3||code===4?'Tu LG no pudo decodificar esta fuente. Prueba un enlace H.264/AVC con audio AAC u otra calidad.':'La conexión de vídeo se interrumpió. Comprueba el motor externo y prueba otra fuente.');});
 window.SmartLG={cancelLoading:cancelLoading,playbackFailure:playbackFailure,focus:focus,sourceCard:sourceCard,sourceSummary:sourceSummary,refresh:refresh,engineDialog:engineDialog,confirmExit:function(){dialog('¿Quieres salir de la app?','',[{label:'Cancelar'},{label:'Salir',action:function(){api.stop();window.close();}}]);},key:function(e){
  var k=e.keyCode,back=k===461||k===27||k===8;
  if(modal){e.preventDefault();var buttons=Array.prototype.slice.call(modal.querySelectorAll('button')),index=buttons.indexOf(document.activeElement);if(back)closeModal();else if(k===13&&index>=0)buttons[index].click();else if(k===37||k===38)focus(buttons[Math.max(0,index-1)]);else if(k===39||k===40||k===9)focus(buttons[Math.min(buttons.length-1,index+1)]);return true;}
  if(!S.full||!S.play){
   if(S.screen==='sources'&&(k===38||k===40)&&document.activeElement.hasAttribute('data-source')){var rows=Array.prototype.slice.call($('sourceList').querySelectorAll('[data-source]')),at=rows.indexOf(document.activeElement),to=at+(k===38?-1:1);focus(rows[to]||(k===38?$('refreshSources'):$('lgSourceNote').querySelector('button'))||rows[at]);e.preventDefault();return true;}
   if(browseKey(k)){e.preventDefault();return true;}return false;}
  if([13,37,38,39,40,415,19,417,412,413,176,177,9990,461,27,8].indexOf(k)<0)return false;
  e.preventDefault();if(back){if(!$('osd').classList.contains('hidden'))api.hide();else api.leave();return true;}
  var visible=!$('osd').classList.contains('hidden'),focused=document.activeElement;
  if(!visible&&(k===13||k>=37&&k<=40)){show();focus($('lgToggle'));return true;}
  if(k===13){if(focused&&focused.closest('#lgControls'))focused.click();else $('lgToggle').click();}
  else if(k===37||k===39){if(focused===bar)seek((k===37?-1:1)*SmartSettings.get('jump',10));else{var b=Array.prototype.slice.call(controls.querySelectorAll('button')).filter(function(x){return !x.disabled&&!x.classList.contains('hidden');}),n=b.indexOf(focused);focus(b[Math.max(0,Math.min(b.length-1,n+(k===37?-1:1)))]);show();}}
  else if(k===38){if(S.play.kind!=='live')focus(bar);show();}else if(k===40){focus($('lgToggle'));show();}
  else if(k===176)api.next();else if(k===177)api.previous();else if(k===9990)$('lgToggle').click();
  else if(k===415){var play=video.play();if(play&&play.catch)play.catch(function(){});show();}else if(k===19){video.pause();show();}else if(k===417)seek(30);else if(k===412)seek(-30);else if(k===413)api.leave();
  return true;
 }};
 refresh();
})();
