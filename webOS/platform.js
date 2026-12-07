(function(){
 'use strict';
 var active=[],heartbeat;
 function call(method,params,limit){return new Promise(function(resolve,reject){
  if(!window.PalmServiceBridge)return reject(new Error('El servicio de LG no está disponible.'));
  if(method==='media'&&!heartbeat)heartbeat=setInterval(function(){call('ping',{}).catch(function(){});},2000);
  var bridge=new PalmServiceBridge(),timer=setTimeout(function(){var i=active.indexOf(bridge);if(i>=0)active.splice(i,1);bridge.onservicecallback=function(){};reject(new Error('El servicio de red de LG no respondió. Cierra y vuelve a abrir la app.'));},limit||35000);active.push(bridge);
  bridge.onservicecallback=function(raw){clearTimeout(timer);var i=active.indexOf(bridge);if(i>=0)active.splice(i,1);try{var data=JSON.parse(raw);if(data.returnValue===false)reject(new Error(data.errorText||'Servicio no disponible'));else resolve(data.value==null?data:data.value);}catch(error){reject(error);}};
  bridge.call('luna://com.onixplay.tv.service/'+method,JSON.stringify(params||{}));
 });}
 window.SmartWebOS={
  fetch:function(url){return call('fetch',{url:url});},
  request:function(action,args){return call('catalog',{action:action,args:args},action==='saimo.guide'?65000:35000);},
  media:function(url,headers,options){return call('media',{url:url,headers:headers,options:options||{}});},
  prepare:function(url,headers,filename){return call('prepare',{url:url,headers:headers,filename:filename},95000);},
  // Artwork shares the relay: retain it while this app is open.
  stop:function(){},
  openBrowser:function(url){if(!/^https?:\/\//i.test(url||''))return;var b=new PalmServiceBridge();active.push(b);b.onservicecallback=function(){var i=active.indexOf(b);if(i>=0)active.splice(i,1);};b.call('luna://com.webos.applicationManager/launch',JSON.stringify({id:'com.webos.app.browser',params:{target:url}}));}
 };
 // Load HTTPS artwork through the same verified TLS bridge as catalogs/media.
 window.addEventListener('beforeunload',function(){clearInterval(heartbeat);});
 var pictures={},pictureTimer;
 function picture(url){
  if(!pictures[url]){var keys=Object.keys(pictures);if(keys.length>=512)delete pictures[keys[0]];pictures[url]=call('media',{url:url,headers:{}}).catch(function(){delete pictures[url];return null;});}
  return pictures[url];
 }
 function refreshPictures(){
  var nodes=document.querySelectorAll('img[src^="https://"],[style*="https://"]');
  Array.prototype.forEach.call(nodes,function(node){
   if(node.tagName==='IMG'){
    var original=node.getAttribute('src');picture(original).then(function(local){if(local&&node.getAttribute('src')===original)node.setAttribute('src',local);});
   }else{
    var original=node.style.backgroundImage,match=/url\(["']?(https:\/\/.*?)["']?\)/.exec(original);
    if(match)picture(match[1]).then(function(local){if(local&&node.style.backgroundImage===original)node.style.backgroundImage='url("'+local+'")';});
   }
  });
 }
 if(window.MutationObserver){new MutationObserver(function(){clearTimeout(pictureTimer);pictureTimer=setTimeout(refreshPictures,80);}).observe(document.documentElement,{childList:true,subtree:true,attributes:true,attributeFilter:['src','style']});}
 // Chromium 53 supports these primitives, but not async functions or CSS Grid.
 if(!Element.prototype.closest)Element.prototype.closest=function(s){var node=this;while(node&&node.nodeType===1){if(node.matches(s))return node;node=node.parentElement;}return null;};
})();
