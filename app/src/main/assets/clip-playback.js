(function(root,factory){const api=factory();if(typeof module==='object'&&module.exports)module.exports=api;else root.ClipPlayback=api;})(typeof globalThis!=='undefined'?globalThis:this,()=>{
 'use strict';
 const t=text=>globalThis.FigurrI18n?globalThis.FigurrI18n.t(text):text;
 function create(media,{selection,changed=()=>{},failed=()=>{},delay=setTimeout,cancelDelay=clearTimeout,every=setInterval,cancelEvery=clearInterval}){
  let wanted=null,intent=false,disposed=false,reload=false,generation=0,previewTimer,tickTimer,watchdog;
  const listeners=[];
  const on=(name,fn)=>{media.addEventListener(name,fn);listeners.push([name,fn]);};
  const notify=()=>changed({playing:intent,pending:wanted!==null||media.seeking||media.readyState<2,error:!!media.error||reload});
  function clearTimers(){cancelEvery(tickTimer);cancelDelay(watchdog);tickTimer=watchdog=undefined;}
  function pause(){intent=false;generation++;clearTimers();media.pause();notify();}
  function applySeek(){
   // Seeking is asynchronous. Keep only the newest destination until seeked.
   if(disposed||wanted===null||media.readyState<1||media.seeking||media.error)return;
   const target=wanted;wanted=null;
   if(Math.abs(media.currentTime-target)>.015){try{media.currentTime=target;}catch{wanted=target;}}
   notify();
  }
  function preview(time,immediate=false){
   if(disposed)return;pause();wanted=Math.max(0,Number(time)||0);cancelDelay(previewTimer);
   if(immediate)applySeek();else previewTimer=delay(applySeek,90);
  }
  function clock(){
   if(disposed)return;
   // A stale timeupdate from the previous position must not stop the new cut.
   if(intent&&wanted===null&&!media.seeking&&media.readyState>=2&&media.currentTime>=selection().end){pause();}
   notify();
  }
  function play(){
   if(disposed)return;
   if(intent||!media.paused){pause();return;}
   cancelDelay(previewTimer);clearTimers();const attempt=++generation;intent=true;wanted=selection().start;
   // A decode error is permanent for this resource instance until load().
   // Reload only on an explicit play action, preserving the cut and framing.
   if(media.error||reload){reload=false;media.load();}
   applySeek();notify();
   // Keep play() inside the user's click, including when metadata is pending.
   try{Promise.resolve(media.play()).catch(error=>{if(disposed||attempt!==generation||!intent)return;pause();if(error?.name!=='AbortError')failed(t('Não foi possível reproduzir a prévia. Toque novamente para recarregar.'));reload=true;});}
   catch{pause();reload=true;failed(t('Não foi possível reproduzir a prévia. Toque novamente para recarregar.'));}
   watchdog=delay(()=>{if(intent&&(wanted!==null||media.seeking||media.readyState<2)){pause();reload=true;notify();failed(t('A prévia não respondeu. Toque em reproduzir para recarregar.'));}},8000);
  }
  on('loadedmetadata',applySeek);on('seeked',()=>{applySeek();clock();});on('timeupdate',clock);
  on('play',()=>{if(!intent){media.pause();notify();return;}cancelEvery(tickTimer);tickTimer=every(clock,30);notify();});
  on('pause',()=>{if(media.paused){intent=false;generation++;clearTimers();}notify();});
  on('error',()=>{pause();reload=true;notify();failed(t('A prévia travou ao ler o vídeo. Toque em reproduzir para recarregar; seus ajustes foram mantidos.'));});
  return {preview,play,pause,flush:()=>{cancelDelay(previewTimer);applySeek();},destroy(){if(disposed)return;disposed=true;generation++;cancelDelay(previewTimer);clearTimers();media.pause();for(const [name,fn] of listeners)media.removeEventListener(name,fn);}};
 }
 return {create};
});
