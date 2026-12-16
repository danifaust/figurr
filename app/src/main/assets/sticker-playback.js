(function(root,factory){
 if(typeof module==='object'&&module.exports)module.exports=factory(require('./size-estimate.js').ANIMATED_IMAGE_LIMIT_BYTES);
 else root.StickerPlayback=factory(root.StickerSize.ANIMATED_IMAGE_LIMIT_BYTES);
})(typeof globalThis!=='undefined'?globalThis:this,ANIMATED_IMAGE_LIMIT_BYTES=>{
 'use strict';
 const t=text=>globalThis.FigurrI18n?globalThis.FigurrI18n.t(text):text;
 function timing(bytes){
  const b=bytes instanceof Uint8Array?bytes:new Uint8Array(bytes),ends=[];let total=0;
  const tag=i=>String.fromCharCode(...b.subarray(i,i+4)),u32=i=>new DataView(b.buffer,b.byteOffset,b.byteLength).getUint32(i,true);
  if(b.length<12||tag(0)!=='RIFF'||tag(8)!=='WEBP'||u32(4)+8!==b.length)throw Error(t('WebP inválido.'));
  for(let at=12;at<b.length;){if(at+8>b.length)throw Error('WebP incompleto.');const size=u32(at+4),next=at+8+size+(size&1);if(next>b.length)throw Error('WebP incompleto.');
   if(tag(at)==='ANMF'){if(size<16||ends.length>=600)throw Error(t('Animação inválida.'));const ms=b[at+20]+b[at+21]*256+b[at+22]*65536;total+=Math.max(10,ms);ends.push(total);}at=next;
  }
  return {ends,total};
 }
 function frameAt(ends,time){const ms=Math.max(0,time)*1000;let low=0,high=ends.length-1;while(low<high){const mid=(low+high)>>1;if(ms<ends[mid])high=mid;else low=mid+1;}return low;}
 function create({duration,audio=null,render,changed=()=>{},failed=()=>{},now=()=>performance.now(),schedule=fn=>setTimeout(fn,33),cancel=id=>clearTimeout(id)}){
  let running=false,disposed=false,master=false,anchor=0,started=0,task=null,generation=0;
  const listeners=[],on=(name,fn)=>{if(audio){audio.addEventListener(name,fn);listeners.push([name,fn]);}};
  const length=()=>typeof duration==='function'?duration():duration;
  const time=()=>Math.min(length(),master?Math.max(0,audio.currentTime):anchor+(running?(now()-started)/1000:0));
  const notify=()=>changed({playing:running,time:time(),duration:length()});
  function pause(){if(disposed)return;anchor=time();running=false;master=false;generation++;if(task!==null)cancel(task);task=null;audio?.pause();render(anchor);notify();}
  function tick(){task=null;if(!running||disposed)return;const at=time();render(at);notify();if(at>=length()){pause();return;}task=schedule(tick);}
  function play(){
   if(disposed)return;if(running){pause();return;}audio?.pause();anchor=0;started=now();master=!!audio;running=true;const attempt=++generation;render(0);notify();
   if(audio){try{audio.currentTime=0;Promise.resolve(audio.play()).catch(()=>{if(!disposed&&generation===attempt){pause();failed(t('Não foi possível reproduzir o áudio. Toque para tentar novamente.'));}});}catch{pause();failed(t('Não foi possível reproduzir o áudio.'));}}
   if(running)task=schedule(tick);
  }
  on('ended',()=>{if(!running)return;anchor=Math.max(0,audio.currentTime);started=now();master=false;if(task===null)task=schedule(tick);});
  on('pause',()=>{if(running&&master&&!audio.ended)pause();});
  on('error',()=>{pause();failed(t('Não foi possível ler o áudio desta prévia.'));});
  return {play,pause,get time(){return time();},get playing(){return running;},destroy(){if(disposed)return;pause();disposed=true;generation++;for(const [name,fn] of listeners)audio.removeEventListener(name,fn);}};
 }
 function mount({canvas,url,audio=null,duration=0,changed=()=>{},failed=()=>{},Decoder=globalThis.ImageDecoder}){
  const abort=new AbortController(),context=canvas.getContext('2d');let decoder,player,disposed=false,wanted=0,shown=-1,pumping=false,loaded=false,timeline={ends:[],total:0};
  canvas.width=canvas.height=512;
  const report=()=>{if(!disposed)changed({ready:loaded,playing:player?.playing||false,time:player?.time||0,duration:Math.max(duration,timeline.total/1000)});};
  async function pump(){
   if(pumping||disposed||!decoder)return;pumping=true;
   try{while(!disposed&&wanted!==shown){const index=wanted,result=await decoder.decode({frameIndex:index});try{if(!disposed&&wanted===index){context.clearRect(0,0,512,512);context.drawImage(result.image,0,0,512,512);shown=index;}}finally{result.image.close();}}}
   catch(error){if(!disposed){player?.pause();failed(t('Não foi possível decodificar esta prévia.'));}}
   finally{pumping=false;}
  }
  const render=time=>{wanted=frameAt(timeline.ends,time);void pump();};
  const ready=(async()=>{
   try{const response=await fetch(url,{signal:abort.signal});if(!response.ok)throw Error(t('Mídia indisponível.'));const bytes=new Uint8Array(await response.arrayBuffer());if(bytes.length>ANIMATED_IMAGE_LIMIT_BYTES)throw Error(t('Prévia acima do limite.'));timeline=timing(bytes);if(disposed)return;
    if(!Decoder){const bitmap=await createImageBitmap(new Blob([bytes],{type:'image/webp'}));try{if(!disposed)context.drawImage(bitmap,0,0,512,512);}finally{bitmap.close();}if(timeline.ends.length>1)throw Error(t('Atualize o Android System WebView para reproduzir esta animação com áudio.'));}
    else{decoder=new Decoder({data:bytes,type:'image/webp',preferAnimation:true});await decoder.tracks.ready;if(disposed)return;if(decoder.tracks.selectedTrack.frameCount!==Math.max(1,timeline.ends.length))throw Error(t('Animação incompleta.'));await pump();if(shown<0)throw Error(t('Não foi possível decodificar esta prévia.'));}
    if(disposed)return;player=create({duration:()=>Math.max(duration,timeline.total/1000),audio,render,changed:report,failed});loaded=true;report();
   }catch(error){if(!disposed){failed(error.message||t('Não foi possível abrir a prévia.'));report();}}
  })();
  return {ready,play(){if(loaded)player.play();},pause(){player?.pause();},destroy(){if(disposed)return;player?.destroy();disposed=true;abort.abort();try{decoder?.close();}catch{}}};
 }
 return {timing,frameAt,create,mount};
});
