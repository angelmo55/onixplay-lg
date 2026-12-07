const {JSDOM}=require('jsdom'),assert=require('node:assert/strict'),fs=require('fs'),path=require('path');
const root=process.env.ORBITA_WEBOS_ROOT||path.resolve(__dirname,'../webOS');
const dom=new JSDOM('<html><body><img id="poster"><span id="art"></span></body></html>',{url:'https://app.example/',runScripts:'outside-only'}),w=dom.window,calls=[];
let timers=0,cleared=0;w.setInterval=()=>++timers;w.clearInterval=()=>cleared++;
const timeout=w.setTimeout.bind(w);w.setTimeout=(cb,ms)=>timeout(cb,ms===35000?30:ms);
w.PalmServiceBridge=function(){this.call=(uri,payload)=>{const args=JSON.parse(payload);calls.push({uri,args});if(args.url==='https://timeout.example')return;timeout(()=>this.onservicecallback(JSON.stringify(args.url==='https://bad.example'?{returnValue:false,errorText:'Certificate rejected'}:{returnValue:true,value:uri.endsWith('/media')?'http://127.0.0.1:1234/media/public/'+encodeURIComponent(args.url):'OK'})),2);};};
w.eval(fs.readFileSync(path.join(root,'platform.js'),'utf8'));
(async()=>{
 assert.equal(await w.SmartWebOS.fetch('https://catalog.example'),'OK');await assert.rejects(w.SmartWebOS.fetch('https://bad.example'),/Certificate rejected/);
 await assert.rejects(w.SmartWebOS.fetch('https://timeout.example'),/no respondió/);
 await w.SmartWebOS.media('https://video.example',{});assert.equal(timers,1);w.SmartWebOS.stop();assert.equal(cleared,0,'relay stays alive for artwork after closing player');
 w.document.querySelector('#poster').src='https://images.example/a.jpg';w.document.querySelector('#art').style.backgroundImage='url("https://images.example/bg.jpg")';
 await new Promise(r=>setTimeout(r,180));assert.match(w.document.querySelector('#poster').src,/127\.0\.0\.1:1234\/media/);assert.match(w.document.querySelector('#art').style.backgroundImage,/127\.0\.0\.1/);
 const count=calls.filter(c=>c.args.url==='https://images.example/a.jpg').length;w.document.querySelector('#poster').src='https://images.example/a.jpg';await new Promise(r=>setTimeout(r,180));assert.equal(calls.filter(c=>c.args.url==='https://images.example/a.jpg').length,count,'reuse image ticket');
 w.dispatchEvent(new w.Event('beforeunload'));assert.equal(cleared,1);console.log('PASS: LG bridge errors/timeouts, relay lifetime, HTTPS posters/backgrounds and artwork ticket reuse.');
})().catch(e=>{console.error(e);process.exitCode=1;}).finally(()=>w.close());
