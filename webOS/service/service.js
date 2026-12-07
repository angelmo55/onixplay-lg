'use strict';
if(!Object.assign)Object.assign=function(target){for(var i=1;i<arguments.length;i++){var source=arguments[i];if(source)Object.keys(source).forEach(function(k){target[k]=source[k];});}return target;};
var Service=require('webos-service'),network=require('./network'),catalog=require('./catalog');
var service=new Service('com.onixplay.tv.service');
function respond(message,promise){promise.then(function(value){message.respond({returnValue:true,value:value});},function(error){message.respond({returnValue:false,errorText:error.message||'Servicio no disponible'});});}
service.register('fetch',function(message){respond(message,network.text(message.payload.url));});
service.register('catalog',function(message){respond(message,catalog.request(message.payload.action,message.payload.args||{}));});
service.register('media',function(message){respond(message,network.media(message.payload.url,message.payload.headers||{},message.payload.options||{}));});
service.register('prepare',function(message){respond(message,network.prepare(message.payload.url,message.payload.headers||{},message.payload.filename||''));});
service.register('ping',function(message){message.respond({returnValue:true});});
