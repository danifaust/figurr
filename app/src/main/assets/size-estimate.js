(function(root,factory){const api=factory();if(typeof module==='object'&&module.exports)module.exports=api;else root.StickerSize=api;})(typeof globalThis!=='undefined'?globalThis:this,()=>{
 'use strict';
 const ANIMATED_IMAGE_LIMIT_BYTES = 512_000;
 const number=(n,f)=>Number.isFinite(Number(n))?Number(n):f,clamp=(n,a,b)=>Math.max(a,Math.min(b,n));
 function options(o={}){return {start:Math.max(0,number(o.start,0)),duration:clamp(number(o.duration,5),.5,9.99),fps:clamp(number(o.fps,12),1,30),detailSize:number(o.detailSize,512),quality:clamp(number(o.imageQuality??o.quality,50),20,90),zoom:clamp(number(o.zoom,1),.5,3),panX:clamp(number(o.panX,0),-100,100),panY:clamp(number(o.panY,0),-100,100)};}
 function area(info,o){const w=Math.max(1,number(info.width,512)),h=Math.max(1,number(info.height,512)),scale=Math.min(512/w,512/h)*o.zoom,dw=w*scale,dh=h*scale,x=(512-dw)/2+o.panX*2.56,y=(512-dh)/2+o.panY*2.56;return Math.max(.005,Math.max(0,Math.min(512,x+dw)-Math.max(0,x))*Math.max(0,Math.min(512,y+dh)-Math.max(0,y))/262144);}
 const frames=o=>Math.max(2,Math.ceil(o.duration*o.fps));
 function compositionKey(settings){
  const c=settings?.composition;if(!c)return '';
  const marks=c.cutout?.marks||[],guided=marks.some(m=>m.kind==='keep')&&marks.some(m=>m.kind==='remove');
  if(!(c.layers?.length||c.strokes?.length||c.background||c.outline||guided))return '';
  if(guided||!c.cutout)return JSON.stringify(c);
  const active={...c};delete active.cutout;return JSON.stringify(active);
 }
 function sceneKey(settings){
  const plan=settings?.sceneQuality;if(!plan)return '';
  const o=options(settings);
  return plan.startMs===Math.round(o.start*1000)&&plan.durationMs===Math.round(o.duration*1000)&&Array.isArray(plan.changes)?JSON.stringify(plan.changes):'';
 }
 function key(settings){const o=options(settings);return [Math.round(o.start*1000),Math.round(o.duration*1000),o.fps,o.quality,o.zoom.toFixed(4),o.panX.toFixed(3),o.panY.toFixed(3),o.detailSize,compositionKey(settings),settings?.compact?'compact':'',sceneKey(settings)].join('|');}
 function audioSignature(sticker,o,pending){if(o.mute)return 'silent';const external=!!(sticker.soundSource||pending);return JSON.stringify([pending?.source||sticker.soundSource||sticker.source,Math.round((external?o.soundStart||0:o.start||0)*1000),Math.round(Math.min(9.99,external?o.soundDuration||10:o.duration||5)*1000),o.audioBitrate||32,o.normalize!==false]);}

 function estimate(sticker,settings={},{samples=[],probes=[],audioKey='',detail=.1,hasSound=false,soundDuration}={}){
  const info=sticker.info||{},o=options(settings);if(info.kind==='image')return null;
  const refs=[...samples];
  if(!sticker.draft&&sticker.imageBytes>0)refs.push({bytes:sticker.imageBytes,...sticker.settings,fps:sticker.fps||sticker.settings?.fps,imageQuality:sticker.quality||sticker.settings?.imageQuality,duration:(sticker.durationMs||0)/1000});
  const measured=refs.find(ref=>ref.bytes>0&&key(ref)===key(settings));
  const probe=[...probes].reverse().find(p=>p?.model===2&&p.expected>0&&key(p.settings)===key(settings));
  let best,score=Infinity;
  for(const ref of refs){if(!(ref.bytes>0))continue;const r=options(ref),distance=(compositionKey(ref)===compositionKey(settings)&&sceneKey(ref)===sceneKey(settings)&&!!ref.compact===!!settings.compact?0:3)+Math.abs(o.start-r.start)/Math.max(1,r.duration)+Math.abs(Math.log(frames(o)/frames(r)))+.03*Math.abs(o.quality-r.quality)+Math.abs(o.zoom-r.zoom)+Math.hypot(o.panX-r.panX,o.panY-r.panY)/100;if(distance<score){best={ref,r};score=distance;}}
  let expected,low,high,basis;
  if(best){const {ref,r}=best;expected=ref.bytes*frames(o)/frames(r)*Math.pow((o.quality+10)/(r.quality+10),.55)*Math.pow(area(info,o)/area(info,r),.85);const similar=compositionKey(ref)===compositionKey(settings)&&sceneKey(ref)===sceneKey(settings)&&!!ref.compact===!!settings.compact&&Math.abs(o.start-r.start)<.5&&Math.abs(o.zoom-r.zoom)<.15&&Math.hypot(o.panX-r.panX,o.panY-r.panY)<10&&Math.abs(o.duration-r.duration)<2;
   low=similar?.72:.4;high=similar?1.32:2.1;basis='history';
  }else{const edge=clamp(number(detail,.1),0,1),bpp=(info.kind==='video'?.04:.015)+1.6*edge*edge+.12*edge;expected=42+frames(o)*(32+262144*area(info,o)*bpp*Math.pow((o.quality+10)/60,.65));low=.4;high=2.8;basis='initial';}
  let image={expected:Math.round(expected),min:Math.max(64,Math.round(expected*low)),max:Math.max(64,Math.round(expected*high)),basis};
  if(probe)image={expected:probe.expected,min:probe.min,max:probe.max,basis:probe.exact?'measured':'probe',margin:probe.margin,sampledFrames:probe.sampledFrames,totalFrames:probe.totalFrames};
  if(measured)image={expected:measured.bytes,min:measured.bytes,max:measured.bytes,basis:'measured',margin:0};
  image.status = image.max <= ANIMATED_IMAGE_LIMIT_BYTES ? 'likely-fits'
   : image.min > ANIMATED_IMAGE_LIMIT_BYTES ? 'likely-large' : 'uncertain';
  let audio=null;
  if(hasSound&&!settings.mute){const duration=clamp(number(soundDuration,o.duration),.1,9.99),bitrate=clamp(number(settings.audioBitrate,32),16,64),payload=duration*bitrate*125,overhead=110+28*Math.ceil((duration*48000+312)/960);audio={expected:Math.round(payload+overhead),min:Math.round(payload*.7+overhead),max:Math.round(payload*1.35+overhead)};}
  if(audio&&!sticker.draft&&sticker.soundBytes>0&&audioSignature(sticker,sticker.settings||{})===audioKey)audio={expected:sticker.soundBytes,min:sticker.soundBytes,max:sticker.soundBytes,basis:'measured'};
  const audioProbe=[...probes].reverse().find(p=>p?.audioKey===audioKey&&p.audio?.bytes>0);
  if(audio&&audioProbe)audio={expected:audioProbe.audio.bytes,min:audioProbe.audio.bytes,max:audioProbe.audio.bytes,basis:'measured'};
  return {image,audio};
 }
 // Read three tiny native-scale patches of a frame already decoded for preview.
 // No seeking, encoding, processing of the whole clip, or extra bridge request.
 function detail(media){
  try{const w=media.videoWidth||media.naturalWidth,h=media.videoHeight||media.naturalHeight;if(!w||!h)return null;const canvas=document.createElement('canvas');canvas.width=144;canvas.height=48;const c=canvas.getContext('2d',{willReadFrequently:true});
   for(let i=0;i<3;i++){const side=Math.min(48,w,h);c.drawImage(media,Math.max(0,(w-side)*[.2,.5,.8][i]),Math.max(0,(h-side)*[.2,.5,.8][i]),side,side,i*48,0,48,48);}
   const pixels=c.getImageData(0,0,144,48).data;let sum=0,count=0;
   for(let y=0;y<48;y++)for(let x=1;x<144;x++){if(x%48===0)continue;const a=(y*144+x)*4,b=a-4;sum+=Math.abs(.2126*(pixels[a]-pixels[b])+.7152*(pixels[a+1]-pixels[b+1])+.0722*(pixels[a+2]-pixels[b+2]));count++;}
   return sum/(count*255);
  }catch{return null;}
 }
 return {estimate,detail,key,sceneKey,audioKey:audioSignature,ANIMATED_IMAGE_LIMIT_BYTES};
});
