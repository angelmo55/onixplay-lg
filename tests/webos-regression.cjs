const assert=require('node:assert/strict'),fs=require('fs'),path=require('path');const {JSDOM}=require('jsdom');
const network=require('../webOS/service/network');
const fixtures={
 'catalogo.txt':'canal: Canal de prueba\ncategoria: Noticias\nfonte: https://media.example/live.m3u8\nreferer: https://site.example/\n',
 'canais.txt':'', 'indice.txt':'base: 3 https://media.example/library/\nA\t1\t1',
 'filmes-A.txt':'A Via (2020)\tdub=3:1,https://backup.example/film.mp4\tleg=3:2.mkv',
 'series-A.txt':'Água\t2024\t2\t2', 'series-A-2.txt':'@Água\t2024\n1\t1\tdub\t3:10\n1\t1\tleg\t3:11\n2\t1\tdub\t3:12.mp4?test=1',
 'fichas.txt':'capa: https://image.example/w342\nf\tA Via (2020)\t1\t/a.jpg\tAção'
};
network.text=async url=>{const file=url.slice(url.lastIndexOf('/')+1);if(file in fixtures)return fixtures[file];throw Error('Unknown fixture '+file);};
const catalog=require('../webOS/service/catalog');
(async()=>{
 const channels=await catalog.request('saimo.live',{});assert.equal(channels.length,1);assert.equal(channels[0].streams[0].behaviorHints.proxyHeaders.request.Referer,'https://site.example/');
 const films=await catalog.request('saimo.browse',{type:'movie',letter:'A'});assert.equal(films.length,1);const film=await catalog.request('saimo.resolve',{item:films[0]});assert.equal(film.streams.length,3);assert.equal(film.streams[0].url,'https://media.example/library/1.mp4');
 const shows=await catalog.request('saimo.browse',{type:'series',letter:'A'});const show=await catalog.request('saimo.resolve',{item:shows[0]});assert.equal(show.videos.length,2);assert.equal(show.videos[0].streams.length,2);assert.match(show.videos[1].streams[0].url,/12.mp4\?test=1/);
 const art=await catalog.request('saimo.metadata',{item:films[0]});assert.equal(art._tmdbId,'1');assert.equal(art.poster,'https://image.example/w342/a.jpg');
 const root=path.resolve(__dirname,'../webOS/app');const dom=new JSDOM(fs.readFileSync(root+'/index.html','utf8'),{url:'https://fonte.example.invalid/',runScripts:'outside-only',pretendToBeVisual:true});const w=dom.window,d=w.document;w.HTMLElement.prototype.scrollIntoView=function(){};
 Object.defineProperty(w.HTMLElement.prototype,'offsetParent',{get(){const s=this.closest('.screen');return s&&!s.classList.contains('on')?null:d.body;}});
 w.HTMLMediaElement.prototype.play=function(){return Promise.resolve();};w.HTMLMediaElement.prototype.pause=function(){};w.HTMLMediaElement.prototype.load=function(){};
 w.SmartWebOS={stop(){},request:(a,p)=>catalog.request(a,p),fetch:async url=>{
  if(url.endsWith('manifest.json'))return JSON.stringify({id:'test',resources:['catalog','stream'],catalogs:[{id:'top',type:'movie',name:'Popular',extra:[{name:'skip'}]}]});
  if(url.includes('/catalog/'))return JSON.stringify({metas:[{id:'tt123',type:'movie',name:'Test'}]});
  if(url.includes('/stream/'))return JSON.stringify({streams:[{infoHash:'a'.repeat(40),fileIdx:0,name:'Torrent'}]});return '{}';
 },media:async url=>url,openBrowser(){}};
 for(const file of ['js/providers.js','js/translations.js','js/settings.js','js/app.js'])w.eval(fs.readFileSync(root+'/'+file,'utf8'));
 const click=s=>{assert.ok(d.querySelector(s),s);d.querySelector(s).click();};const wait=()=>new Promise(r=>setTimeout(r,50));
 assert.equal(d.querySelectorAll('.provider-card').length,11);click('[data-activate="saimo"]');await wait();click('[data-go="live"]');await wait();click('#bList .row');await wait();assert.match(d.querySelector('#vid').src,/live.m3u8/);assert.equal(w.__spl.S.full,true);
 w.__nativeKey(461);click('#bBack');click('#homeProfile');click('[data-activate="torrentio"]');await wait();click('[data-go="movies"]');await wait();click('#bList .poster');await wait();click('#dPlay');await wait();click('[data-source="0"]');await wait();assert.match(d.querySelector('#toast').textContent,/motor HTTP externo/);
 click('#sourcesBack');click('#dBack');click('#bBack');click('#homeProfile');click('#manageAddons');d.querySelector('#webosEngine').value='https://fonte.example.invalid';click('#saveWebosEngine');assert.equal(JSON.parse(w.localStorage.getItem('spl_webosEngine')),'https://fonte.example.invalid');
 dom.window.close();console.log('PASS: webOS catalog service fixtures, source headers, movie resolution, grouped seasons, metadata IDs, transpiled UI, direct playback dispatch and external torrent engine setting.');
})().catch(e=>{console.error(e);process.exitCode=1;});
