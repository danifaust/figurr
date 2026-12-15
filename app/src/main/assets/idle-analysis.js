(function(root,factory){const api=factory();if(typeof module==='object'&&module.exports)module.exports=api;else root.IdleAnalysis=api;})(typeof globalThis!=='undefined'?globalThis:this,()=>{
 'use strict';
 function create({run,blocked,delay=1400,timers=globalThis}){
  let timer=null,key=null,attempted=null,stopped=false;
  function arm(){if(timer!==null)timers.clearTimeout(timer);timer=timers.setTimeout(tick,delay);}
  function tick(){timer=null;if(stopped||key===null||key===attempted)return;if(blocked()){arm();return;}attempted=key;run(key);}
  return {update(next){if(stopped)return;if(next!==key){key=next;attempted=null;arm();}},wake(){if(!stopped&&key!==attempted)arm();},retry(){attempted=null;this.wake();},stop(){stopped=true;if(timer!==null)timers.clearTimeout(timer);timer=null;}};
 }
 return {create};
});
