'use strict';
var zlib=require('zlib'),http=require('http'),https=require('https'),urls=require('url'),fs=require('fs');
// Node 0.12/OpenSSL on webOS 4.x reads one PEM certificate per ca entry.
var roots=fs.readFileSync(__dirname+'/roots.pem','utf8').match(/-----BEGIN CERTIFICATE-----[\s\S]*?-----END CERTIFICATE-----/g);
if(!roots||!roots.length)throw new Error('Trusted certificate bundle is missing');
var relay,relayReady=false,waiting=[],tickets={},sequence=0;

function open(address,headers,count,done,limit){
 var settled=false;function complete(err,res,finalUrl){if(settled){if(res)res.resume();return;}settled=true;done(err,res,finalUrl);}
 var parsed=urls.parse(address);
 if(!/^https?:$/.test(parsed.protocol||''))return complete(new Error('Only HTTP(S) is supported'));
 var options={hostname:parsed.hostname,port:parsed.port,path:parsed.path,method:'GET',headers:headers||{},ca:roots,servername:parsed.hostname,rejectUnauthorized:true,secureProtocol:'TLSv1_2_method'};
 var req=(parsed.protocol==='https:'?https:http).request(options,function(res){
  if([301,302,303,307,308].indexOf(res.statusCode)>=0&&res.headers.location){res.resume();if(count>=8)return complete(new Error('Too many redirects'));return open(urls.resolve(address,res.headers.location),headers,count+1,complete,limit);}
  complete(null,res,address);
 });
 req.setTimeout(limit||20000,function(){complete(new Error('Connection timed out'));req.abort();});req.on('error',function(e){complete(e);});req.end();return req;
}
function text(address){return new Promise(function(resolve,reject){
 open(address,{'User-Agent':'OnixPlay-LG/1.8.0','Accept-Encoding':'identity'},0,function(err,res){
  if(err)return reject(err);if(res.statusCode<200||res.statusCode>=300){res.resume();return reject(new Error('HTTP '+res.statusCode));}
  var stream=res;if(/gzip/i.test(res.headers['content-encoding']||'')||/\.gz(?:[?#]|$)/i.test(address)){stream=zlib.createGunzip();res.pipe(stream);}
  var parts=[],size=0;stream.on('data',function(b){size+=b.length;if(size>16000000){res.destroy();if(stream!==res)stream.destroy();reject(new Error('Response too large'));}else parts.push(b);});
  stream.on('end',function(){resolve(Buffer.concat(parts).toString('utf8'));});stream.on('error',reject);res.on('error',reject);
 });
});}
function media(address,headers,options){options=options||{};return new Promise(function(resolve,reject){
 function register(){var custom=headers&&Object.keys(headers).length||options.mime||options.timeout;var key=custom?String(Date.now())+'-'+String(++sequence):'public';tickets[key]={url:address,headers:headers||{},options:options};var ids=Object.keys(tickets).filter(function(k){return k!=='public';});while(ids.length>32){delete tickets[ids.shift()];}resolve('http://127.0.0.1:'+relay.address().port+'/media/'+key+'/'+encodeURIComponent(address));}
 if(relayReady)return register();
 waiting.push({register:register,reject:reject});if(relay)return;
 relay=http.createServer(function(req,out){
  var parts=(req.url||'').split('/'),ticket=tickets[parts[2]],address;
  if(!ticket){out.writeHead(404);return out.end();}
  try{address=decodeURIComponent(parts.slice(3).join('/'));}catch(e){out.writeHead(400);return out.end();}
  var headers={};Object.keys(ticket.headers).forEach(function(k){if(!/[\r\n]/.test(k+ticket.headers[k]))headers[k]=ticket.headers[k];});
  if(req.headers.range)headers.Range=req.headers.range;headers['Accept-Encoding']='identity';
  open(address,headers,0,function(err,res,finalUrl){
   if(err){out.writeHead(502);return out.end('Media connection failed');}
   if(out.destroyed){res.destroy();return;}
   var mime=res.headers['content-type']||'',hls=/mpegurl/i.test(mime)||/\.m3u8(?:[?#]|$)/i.test(finalUrl);
   if(hls&&res.statusCode===200){
    var chunks=[],size=0;res.on('data',function(b){size+=b.length;if(size>2000000)res.destroy();else chunks.push(b);});
    res.on('end',function(){
     function proxy(u){return 'http://127.0.0.1:'+relay.address().port+'/media/'+parts[2]+'/'+encodeURIComponent(urls.resolve(finalUrl,u));}
     var body=Buffer.concat(chunks).toString('utf8').split(/\r?\n/).map(function(line){
      if(line&&line.charAt(0)!=='#')return proxy(line.trim());
      return line.replace(/URI="([^"]+)"/g,function(all,u){return 'URI="'+proxy(u)+'"';});
     }).join('\n');out.writeHead(200,{'Content-Type':'application/vnd.apple.mpegurl','Access-Control-Allow-Origin':'*'});out.end(body);
    });res.on('error',function(){if(!out.headersSent)out.writeHead(502);out.end();});
   }else{
    var reply={'Access-Control-Allow-Origin':'*'};['content-type','content-length','content-range','accept-ranges'].forEach(function(k){if(res.headers[k])reply[k]=res.headers[k];});
    if(ticket.options.mime&&(!reply['content-type']||/octet-stream/i.test(reply['content-type'])))reply['content-type']=ticket.options.mime;
    out.writeHead(res.statusCode,reply);res.pipe(out);out.on('close',function(){res.destroy();});
   }
  },ticket.options.timeout||20000);
 });relay.on('error',function(error){var pending=waiting;waiting=[];relayReady=false;relay=null;pending.forEach(function(item){item.reject(error);});});relay.listen(0,'127.0.0.1',function(){relayReady=true;var pending=waiting;waiting=[];pending.forEach(function(item){item.register();});});
});}
function prepare(address,headers,filename){return new Promise(function(resolve,reject){
 var ended=false,response,request,timer=setTimeout(function(){finish(new Error('El motor no entregó datos en 90 segundos. Comprueba que la PC siga encendida y prueba otra fuente con pares disponibles.'));},90000);
 function finish(error,mime){if(ended)return;ended=true;clearTimeout(timer);if(response)response.destroy();if(request)request.abort();if(error)reject(error);else resolve({options:{timeout:90000,mime:mime||''}});}
 var h={};Object.keys(headers).forEach(function(k){h[k]=headers[k];});h.Range='bytes=0-1023';h['Accept-Encoding']='identity';
 request=open(address,h,0,function(error,res){
  if(error)return finish(new Error(/ECONNREFUSED|EHOSTUNREACH|ENETUNREACH/.test(error.code||'')?'No se pudo conectar al motor externo. Comprueba que Stremio Service esté abierto, la IP y el permiso de red de Windows.':error.message));
  response=res;if(res.statusCode!==200&&res.statusCode!==206)return finish(new Error('El motor respondió HTTP '+res.statusCode+'. Prueba otra fuente o revisa su configuración.'));
  var mime=res.headers['content-type']||'',known=/\.mkv$/i.test(filename)?'video/x-matroska':/\.mp4$/i.test(filename)?'video/mp4':/\.webm$/i.test(filename)?'video/webm':'';
  if(/text\/html|application\/json/.test(mime))return finish(new Error('El motor devolvió una página o un error en lugar de vídeo. Revisa la URL del motor.'));
  res.once('data',function(bytes){if(!bytes.length)return;var sniff=bytes.length>8&&bytes.toString('ascii',4,8)==='ftyp'?'video/mp4':'';finish(null,known||sniff||(/video\/|mpegurl/.test(mime)?mime:''));});
  res.on('end',function(){if(!ended)finish(new Error('El motor respondió sin datos de vídeo. Prueba otra fuente.'));});res.on('error',function(error){finish(error);});
 },90000);
});}
module.exports={text:text,media:media,prepare:prepare};
