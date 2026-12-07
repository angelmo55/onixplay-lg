const assert = require('node:assert/strict');
const P = require('../app/src/main/assets/js/providers.js');

(async () => {
  const many=P.normalizeStreams(Array.from({length:150},(_,i)=>({name:'HTTP '+i,url:' https://example.org/'+i+' '})).concat([{name:'unknown',url:'other:video'},{url:'magnet:?xt=urn:btih:'+ 'a'.repeat(40)+'&tr=https%3A%2F%2Ftracker.example'},{ytId:'abcdefghijk'}]));
  assert.equal(many.length,153);assert.equal(many[0].url,'https://example.org/0');
  assert.ok(many.find(s=>s.infoHash==='a'.repeat(40)).sources.includes('tracker:https://tracker.example'));
  assert.ok(many.find(s=>s.externalUrl==='https://fonte.example.invalid/watch?v=abcdefghijk'));
  assert.ok(many.find(s=>s.name==='unknown')._unavailableReason);
  const requests = [];
  const manifest = {id:'fixture',resources:['catalog','stream'],catalogs:[
    {id:'library',type:'movie',name:'Biblioteca',extra:[{name:'genre',isRequired:true,options:['Action','Drama']},{name:'skip'}]}
  ]};
  const provider = await P.create({id:'test',kind:'addon',url:'https://test.example/manifest.json'}, async url => {
    requests.push(url);
    if (url.endsWith('manifest.json')) return manifest;
    const skip = /skip=(\d+)/.exec(url);
    const offset = skip ? Number(skip[1]) : 0;
    return {metas:(offset === 0 ? ['1','2'] : offset === 2 ? ['2','3','4'] : []).map(id => ({id,type:'movie',name:'Film '+id}))};
  });
  const cats = await provider.cats('movies');
  assert.equal(cats.length,2,'required genre catalogs should be visible');
  assert.equal((await provider.items('movies',cats[0].id)).length,2);
  assert.equal(provider.canMore(cats[0].id),true);
  assert.deepEqual((await provider.more('movies',cats[0].id)).map(x=>x.videoId),['3','4'],'deduplicate subsequent pages');
  assert.ok(requests.some(u=>u.includes('genre=Action')&&u.includes('skip=2')));
  assert.deepEqual(await provider.more('movies',cats[0].id),[]);
  assert.equal(provider.canMore(cats[0].id),false,'empty page stops paging');
  assert.ok(requests.some(u=>u.includes('skip=5')),'offset counts raw rows, including duplicates');
  let identicalRequests=0;
  const repeating=await P.create({id:'repeat',kind:'addon',url:'https://repeat.example/manifest.json'},async url=>url.endsWith('manifest.json')?manifest:(identicalRequests++,{metas:[{id:'same',type:'movie',name:'Same'}]}));
  const rc=await repeating.cats('movies');await repeating.items('movies',rc[0].id);await repeating.more('movies',rc[0].id);
  assert.equal(repeating.canMore(rc[0].id),false,'provider ignoring skip must not loop forever');
  const fenixRequests=[];
  const fenixManifest={id:'fenix',resources:[{name:'stream',types:['movie','series'],idPrefixes:['tt']}],catalogs:[{id:'popular',type:'movie',name:'Filmes Populares'},{id:'recent',type:'movie',name:'Filmes Recentes'}]};
  const fenix=await P.create({id:'fenix',kind:'addon',url:'https://fonte.example.invalid/manifest.json'},async url=>{
    fenixRequests.push(url);
    if(url.includes('cinemeta')&&url.endsWith('manifest.json'))return {catalogs:[{id:'top',type:'movie',name:'Popular',extra:[{name:'skip'},{name:'genre',options:['Action','Drama']}]}]};
    if(url.endsWith('manifest.json'))return fenixManifest;
    return {metas:[{id:url.includes('skip=1')?'tt2':'tt1',type:'movie',name:'Fenix title'}]};
  });
  const fc=await fenix.cats('movies');
  assert.equal(fc[0].name,'Filmes Populares');assert.equal(fc[1].name,'Filmes Recentes');
  assert.ok(fc.some(c=>c.name.includes('Cinemeta')),'supplemental catalogs must identify their origin');
  await fenix.items('movies',fc[0].id);assert.equal(fenix.canMore(fc[0].id),true,'Fenix pages can be requested without advertised skip');
  assert.equal((await fenix.more('movies',fc[0].id))[0].videoId,'tt2');assert.ok(fenixRequests.some(u=>u.includes('/popular/skip=1.json')));
  const isolated=await P.create({id:'fenix',kind:'addon',url:'https://fonte.example.invalid/manifest.json'},async url=>{if(url.includes('cinemeta'))throw Error('offline');return fenixManifest;});
  assert.equal((await isolated.cats('movies')).length,2,'Cinemeta outage must not hide the provider own catalogs');
  const metadataCalls=[];
  const saimo=await P.create({id:'saimo',kind:'saimo'},async url=>{
    metadataCalls.push(url);
    if(url.includes('/catalog/'))return {metas:[{id:'ttwrong',releaseInfo:'2014'},{id:'ttcorrect',releaseInfo:'2014'}]};
    return {meta:{name:'Interstellar',moviedb_id:url.includes('ttcorrect')?157336:999,description:url.includes('ttcorrect')?'Verified synopsis':'Wrong synopsis',releaseInfo:'2014'}};
  },async (action,args)=> action==='saimo.metadata'?{...args.item,_tmdbId:'157336'}:args.item);
  const x=P.item({id:'saimo:one',type:'movie',name:'Interestelar',year:'2014'}, {id:'saimo'});
  const info=await saimo.vodInfo(x);
  assert.equal(info.plot,'Verified synopsis','localized titles must match TMDB identity before attaching synopsis');
  const unmatched=await P.create({id:'saimo',kind:'saimo'},async url=>url.includes('/catalog/')?{metas:[{id:'wrong',releaseInfo:'2014'}]}:{meta:{moviedb_id:888,description:'Wrong synopsis'}},async (action,args)=>({...args.item,_tmdbId:'157336'}));
  assert.equal((await unmatched.vodInfo(x)).plot,'Sinopsis no disponible para este título.');
  console.log('PASS: required catalog filters, pagination, deduplication, exhaustion, repeated-page protection, localized synopsis identity and unmatched-title fallback.');
})().catch(e=>{console.error(e);process.exitCode=1});
