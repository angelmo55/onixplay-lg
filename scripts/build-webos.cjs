const fs=require('fs'),path=require('path');const root=path.resolve(__dirname,'..');
const babel=require('@babel/core');const preset=require.resolve('@babel/preset-env');
const assets=path.join(root,'app/src/main/assets'),out=path.join(root,'webOS/app');
fs.cpSync(assets,out,{recursive:true});
for(const file of ['js/app.js','js/providers.js','js/settings.js']){
 let code=fs.readFileSync(path.join(out,file),'utf8');
 if(file==='js/app.js')code=adaptController(code);
 fs.writeFileSync(path.join(out,file),babel.transformSync(code,{presets:[[preset,{targets:{chrome:'53'},modules:false}]],comments:false,compact:false}).code);
}
fs.copyFileSync(path.join(root,'webOS/platform.js'),path.join(out,'js/platform.js'));
let html=fs.readFileSync(path.join(out,'index.html'),'utf8').replace('<body>','<body class="webos">').replace('<script src="js/providers.js">','<script src="js/platform.js"></script>\n<script src="js/providers.js">');
html=html.replace('<div id="supplements"', '<div class="webos-engine"><h3>Torrents en LG</h3><p class="hint">Necesitan un motor HTTP externo. Los enlaces directos utilizan el reproductor de la TV.</p><label>Motor externo (opcional)<input id="webosEngine" class="f" placeholder="https://fonte.example.invalid" autocomplete="off"></label><button id="saveWebosEngine" class="f pill">Guardar motor</button></div><div id="supplements"');
html=html.replace('</head>','<link rel="stylesheet" href="css/lg-ui.css"><link rel="stylesheet" href="css/lg-onix.css"></head>').replace('</body>','<script src="js/lg-ui.js"></script><script src="js/lg-intro.js"></script></body>');
fs.writeFileSync(path.join(out,'index.html'),html);
fs.copyFileSync(path.join(root,'webOS/lg-ui.js'),path.join(out,'js/lg-ui.js'));
fs.copyFileSync(path.join(root,'webOS/lg-ui.css'),path.join(out,'css/lg-ui.css'));
fs.copyFileSync(path.join(root,'webOS/lg-onix.css'),path.join(out,'css/lg-onix.css'));
fs.copyFileSync(path.join(root,'webOS/lg-intro.js'),path.join(out,'js/lg-intro.js'));
fs.appendFileSync(path.join(out,'css/app.css'),`\n/* Layout fallback for the Chromium 53 engine in webOS 4.x. */
.webos .provider-grid{display:flex;flex-wrap:wrap;padding:4px;align-content:flex-start}
.webos .provider-card{width:calc(25% - 24px);margin:12px;min-height:245px;flex-shrink:0}
.webos .provider-card>*{margin-bottom:10px}
.webos .grid{display:flex;flex-wrap:wrap}
.webos .grid .poster{width:calc(20% - 26px);margin:12px 13px;flex-shrink:0}
.webos .addon-columns{display:flex}
.webos .addon-list{width:620px;flex-shrink:0;margin-right:40px}
.webos .addon-editor{flex:1;min-width:0}
.webos .cards .card{margin-left:20px;margin-right:20px}
.webos .pill,.webos .btn{margin-right:12px;margin-bottom:12px}
.webos .source-entry{margin-bottom:18px}
.webos-engine{margin-top:22px;border-top:1px solid var(--line);padding-top:20px}
.webos .provider-card,.webos .cats,.webos .addon-editor{background:linear-gradient(140deg,rgba(95,134,172,.32),rgba(33,43,75,.75))}
`);
const icon=path.join(root,'app/src/main/res/mipmap-xxxhdpi/ic_launcher.png');
fs.copyFileSync(fs.existsSync(icon)?icon:path.join(root,'app/src/main/res/mipmap-hdpi/ic_launcher.png'),path.join(out,'icon.png'));
fs.copyFileSync(path.join(out,'icon.png'),path.join(out,'largeIcon.png'));
fs.writeFileSync(path.join(out,'appinfo.json'),JSON.stringify({id:'com.onixplay.tv',version:'1.8.0',vendor:'Onix Play',type:'web',main:'index.html',title:'Onix Play',icon:'icon.png',largeIcon:'largeIcon.png',bgColor:'#070b19',resolution:'1920x1080',disableBackHistoryAPI:true,requiredACG:['application.launcher']},null,2));
fs.writeFileSync(path.join(root,'webOS/service/roots.pem'),require('tls').rootCertificates.join('\n'));
console.log('webOS app generated with Chromium 53-compatible JavaScript and flex layouts.');

// Apply LG host hooks only to the generated app; keep the Android controller intact.
function adaptController(code){
 const changes=[
 ["function exitApp() {", "function exitApp() { if(WEBOS&&window.SmartLG){SmartLG.confirmExit();return;}"],
 ["function setFocus(el) {", "function setFocus(el) { if(WEBOS&&window.SmartLG){SmartLG.focus(el);return;}"],
 ["function onKeyDown(e) {", "function onKeyDown(e) { if(WEBOS&&window.SmartLG&&SmartLG.key(e))return;"],
 ["function stopVideo() {", "function stopVideo() { if(WEBOS){S.mediaRequest=(S.mediaRequest||0)+1;if(window.SmartLG)SmartLG.cancelLoading();}"],
 ["updateOsd();\n    clearTimeout(S.osdTimer)", "updateOsd();if(WEBOS&&window.SmartLG)SmartLG.refresh();\n    clearTimeout(S.osdTimer)"],
 ["$('#sourceList').innerHTML = lastSources.map(function (s, i) {", "if(WEBOS&&window.SmartLG)SmartLG.sourceSummary(lastSources,sourceItem.name,activeProfileName());\n    $('#sourceList').innerHTML = lastSources.map(function (s, i) {if(WEBOS&&window.SmartLG)return SmartLG.sourceCard(s,i);"],
 ["window.__spl = { S: S };", "window.__spl = {S:S};if(WEBOS)window.__spl.lg={retry:function(){if(S.lgSource&&S.play)webosPlayback(S.lgSource,S.play.item);},more:renderMore,next:playNextItem,previous:playPreviousItem,show:showOsd,hide:hideOsd,leave:exitFull,stop:function(){savePos(true);stopVideo();},hasSources:function(){return !!(sourceItem&&sourceItem.provider&&lastSources.length);},sources:function(){savePos(true);stopVideo();showSourceList();},engine:function(){showAddons();var field=$('#webosEngine');if(field)setFocus(field);}};"]
 ];
 changes.forEach(([from,to])=>{if(!code.includes(from))throw Error('Missing LG hook: '+from);code=code.replace(from,to);});
 // The shared LG controller includes source/header/engine cancellation and loading support.
 const original=fs.readFileSync(path.join(root,'webOS/playback-adapter.js'),'utf8');
 if(!original.includes('async function webosPlayback'))throw Error('LG playback adapter unavailable');
 const start=code.indexOf('  async function webosPlayback(source, item) {'),finish=code.indexOf('  window.__smartError',start);
 code=code.slice(0,start)+original+code.slice(finish);
 return code;
}

for(const name of fs.readdirSync(path.join(out,'css'))){if(!name.endsWith('.css'))continue;const p=path.join(out,'css',name);let css=fs.readFileSync(p,'utf8');css=css.replace(/#([0-9a-f]{8}|[0-9a-f]{4})(?![0-9a-f])/gi,(all,h)=>{if(h.length===4)h=h.split('').map(c=>c+c).join('');return 'rgba('+parseInt(h.slice(0,2),16)+','+parseInt(h.slice(2,4),16)+','+parseInt(h.slice(4,6),16)+','+(parseInt(h.slice(6,8),16)/255).toFixed(3)+')';});css=css.replace(/([;{])\s*inset\s*:\s*([^;{}]+)(?=;|})/g,(all,prefix,v)=>{const a=v.trim().split(/\s+/);if(a.length>4||v.includes('calc('))return all;return prefix+'top:'+a[0]+';right:'+(a[1]||a[0])+';bottom:'+(a[2]||a[0])+';left:'+(a[3]||a[1]||a[0]);});fs.writeFileSync(p,css);}
