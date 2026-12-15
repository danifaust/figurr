(function(root,factory){const api=factory();if(typeof module==='object'&&module.exports)module.exports=api;else root.StickerEditor=api;})(typeof globalThis!=='undefined'?globalThis:this,()=>{
 'use strict';
 const clamp=(v,a,b)=>Math.max(a,Math.min(b,Number(v)||0));
 function trim(start,duration,total){total=Math.max(.5,Number(total)||.5);duration=clamp(duration,.5,Math.min(10,total));start=clamp(start,0,total-duration);return {start,duration,end:start+duration};}
 function edge(which,time,selection,total){const {start,end}=selection;return which==='start'?trim(clamp(time,Math.max(0,end-10),end-.5),end-clamp(time,Math.max(0,end-10),end-.5),total):trim(start,clamp(time,start+.5,Math.min(total,start+10))-start,total);}
 function mark(which,time,selection,total){if(which==='start'){const start=clamp(time,0,total-.5);return trim(start,Math.min(selection.duration,total-start),total);}const end=clamp(time,.5,total),start=clamp(selection.start,Math.max(0,end-10),end-.5);return trim(start,end-start,total);}
 // pan is half the stage size at 100; keep the source point under the fingers.
 function gesture(base,from,to,ratio,width){const zoom=clamp(base.zoom*ratio,.5,3),r=zoom/base.zoom;return {zoom,panX:clamp((to.x-r*from.x+r*base.panX*width/200)*200/width,-100,100),panY:clamp((to.y-r*from.y+r*base.panY*width/200)*200/width,-100,100)};}
 return {clamp,trim,edge,mark,gesture};
});
