const assert=require('node:assert/strict'),fs=require('fs'),path=require('path'),os=require('os'),vm=require('vm'),https=require('https'),http=require('http'),cp=require('child_process');
const service=process.env.ORBITA_WEBOS_SERVICE||path.resolve(__dirname,'../webOS/service');
const temp=fs.mkdtempSync(path.join(os.tmpdir(),'orbita-lg-tls-')),relays=[];
function openssl(args){cp.execFileSync('openssl',args,{cwd:temp,stdio:'ignore'});}
function cert(name,subject){openssl(['req','-x509','-newkey','rsa:2048','-nodes','-keyout',name+'.key','-out',name+'.pem','-days','2','-subj','/CN='+subject]);}
function loadNetwork(bundle,timerLimit){
 const module={exports:{}};
 const nativeHttp=Object.create(http);nativeHttp.createServer=handler=>{const server=http.createServer(handler);relays.push(server);return server;};
 const nativeHttps=Object.create(https);nativeHttps.request=(options,cb)=>{
  assert.ok(Array.isArray(options.ca),'Legacy Node requires one certificate per ca array entry');
  assert.equal(options.servername,'localhost');assert.equal(options.rejectUnauthorized,true);assert.equal(options.secureProtocol,'TLSv1_2_method');
  return https.request(options,cb);
 };
 vm.runInNewContext(fs.readFileSync(path.join(service,'network.js'),'utf8'),{module,exports:module.exports,require:name=>name==='fs'?{readFileSync:()=>bundle}:name==='http'?nativeHttp:name==='https'?nativeHttps:require(name),__dirname:service,Promise,Buffer,Date,Error,console,setTimeout:(cb,ms)=>setTimeout(cb,ms===90000&&timerLimit?timerLimit:ms),clearTimeout});
 return module.exports;
}
function get(url,headers){return new Promise((resolve,reject)=>{http.get(url,{headers},res=>{const chunks=[];res.on('data',b=>chunks.push(b));res.on('end',()=>resolve({status:res.statusCode,body:Buffer.concat(chunks).toString(),headers:res.headers}));res.on('error',reject);}).on('error',reject);});}
(async()=>{
 cert('root1','Unrelated first root');cert('root2','Trusted second root');
 openssl(['req','-newkey','rsa:2048','-nodes','-keyout','leaf.key','-out','leaf.csr','-subj','/CN=localhost']);fs.writeFileSync(path.join(temp,'leaf.ext'),'subjectAltName=DNS:localhost\n');
 openssl(['x509','-req','-in','leaf.csr','-CA','root2.pem','-CAkey','root2.key','-CAcreateserial','-out','leaf.pem','-days','2','-extfile','leaf.ext']);
 const root1=fs.readFileSync(path.join(temp,'root1.pem'),'utf8'),root2=fs.readFileSync(path.join(temp,'root2.pem'),'utf8');
 const network=loadNetwork(root1+'\n'+root2);let requests=0;
 const server=https.createServer({key:fs.readFileSync(path.join(temp,'leaf.key')),cert:fs.readFileSync(path.join(temp,'leaf.pem')),minVersion:'TLSv1.2',maxVersion:'TLSv1.2'},(req,res)=>{
  requests++;assert.equal(req.socket.servername,'localhost');assert.equal(req.socket.getProtocol(),'TLSv1.2');
  if(req.url==='/redirect'){res.writeHead(301,{Location:'/master.m3u8'});return res.end();}
  if(req.url==='/master.m3u8'){res.setHeader('Content-Type','application/vnd.apple.mpegurl');return res.end('#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=128000\nlevels/child.m3u8\n');}
  if(req.url==='/levels/child.m3u8'){res.setHeader('Content-Type','application/vnd.apple.mpegurl');return res.end('#EXTM3U\n#EXT-X-KEY:METHOD=AES-128,URI="../key"\n#EXTINF:5,\n../segment.ts\n');}
  if(req.url==='/segment.ts'){assert.equal(req.headers.referer,'https://source.example/');assert.equal(req.headers.range,'bytes=0-3');res.writeHead(206,{'Content-Range':'bytes 0-3/8','Content-Type':'video/mp2t'});return res.end('DATA');}
  if(req.url==='/guide.xml.gz'){res.setHeader('Content-Type','application/gzip');return res.end(require('zlib').gzipSync('<tv>EPG fixture</tv>'));}
  if(req.url==='/opaque'){res.writeHead(206,{'Content-Type':'application/octet-stream'});return res.end(Buffer.from([0,0,0,24,102,116,121,112,105,115,111,109]));}
  if(req.url==='/empty')return res.end();if(req.url==='/failure'){res.writeHead(503);return res.end('Unavailable');}
  if(req.url==='/notvideo'){res.setHeader('Content-Type','application/json');return res.end('{}');}
  if(req.url==='/stall'){res.writeHead(200);res.flushHeaders();return;}
  if(req.url==='/manifest.json')return res.end('{"name":"Fixture"}');res.end('IMAGE');
 });await new Promise(r=>server.listen(0,r));const base='https://localhost:'+server.address().port;
 try{
  assert.equal(JSON.parse(await network.text(base+'/manifest.json')).name,'Fixture');
  const bad=loadNetwork(root1);await assert.rejects(bad.text(base+'/manifest.json'),/certificate|issuer|verify/i);
  const url=await network.media(base+'/redirect',{Referer:'https://source.example/'}),master=await get(url);assert.equal(master.status,200);
  const childUrl=master.body.split('\n').find(s=>s.startsWith('http://')),child=await get(childUrl);assert.match(child.body,/URI="http:\/\/127\.0\.0\.1/);
  const segment=child.body.split('\n').find(s=>s.startsWith('http://')),data=await get(segment,{Range:'bytes=0-3'});assert.equal(data.status,206);assert.equal(data.body,'DATA');assert.equal(data.headers['content-range'],'bytes 0-3/8');
  // Parallel first relay registrations must wait until listen completes.
  const fresh=loadNetwork(root1+'\n'+root2),pictures=await Promise.all(Array.from({length:60},(_,i)=>fresh.media(base+'/poster'+i,{})));
  assert.equal(new Set(pictures.map(u=>new URL(u).port)).size,1);assert.equal((await get(pictures[0])).body,'IMAGE');
  for(let i=0;i<50;i++)await fresh.media(base+'/custom'+i,{Referer:'https://source.example/'});
  assert.equal((await get(pictures[0])).status,200,'public artwork ticket survives custom playback registrations');
  assert.equal(await network.text(base+'/guide.xml.gz'),'<tv>EPG fixture</tv>');
  const ready=await network.prepare(base+'/opaque',{},'');assert.equal(ready.options.mime,'video/mp4');assert.equal(ready.options.timeout,90000);
  const opaqueUrl=await network.media(base+'/opaque',{},ready.options);assert.equal((await get(opaqueUrl)).headers['content-type'],'video/mp4');
  await assert.rejects(network.prepare(base+'/empty',{},''),/sin datos/);await assert.rejects(network.prepare(base+'/failure',{},''),/HTTP 503/);await assert.rejects(network.prepare(base+'/notvideo',{},''),/en lugar de vídeo/);
  const limited=loadNetwork(root1+'\n'+root2,100);await assert.rejects(limited.prepare(base+'/stall',{},''),/90 segundos/);
  assert.ok(requests>=7);console.log('PASS: legacy CA array, second-root trust, TLS 1.2, SNI, reject untrusted cert, 301, nested HLS/key rewriting, Range/206, parallel relay startup stable artwork tickets, torrent first-byte preparation, MIME inference, empty/error responses and bounded stalled startup.');
 }finally{await new Promise(r=>server.close(r));for(const relay of relays)await new Promise(r=>relay.close(r));}
})().catch(e=>{console.error(e);process.exitCode=1;}).finally(()=>fs.rmSync(temp,{recursive:true,force:true}));
