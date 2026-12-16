import test from 'node:test';import assert from 'node:assert/strict';import {createRequire} from 'node:module';import fs from 'node:fs';
const {create,timing,frameAt,mount}=createRequire(import.meta.url)('../app/src/main/assets/sticker-playback.js');
class Audio extends EventTarget{paused=true;ended=false;currentTime=.9;plays=0;play(){this.paused=false;this.ended=false;this.plays++;return Promise.resolve();}pause(){this.paused=true;this.dispatchEvent(new Event('pause'));}}
function setup(audio=new Audio(),duration=1.2){let clock=0,id=0;const tasks=new Map(),drawn=[],errors=[];const player=create({audio,duration,render:t=>drawn.push(t),failed:t=>errors.push(t),now:()=>clock,schedule:f=>{tasks.set(++id,f);return id;},cancel:i=>tasks.delete(i)});return {audio,player,drawn,errors,tasks,step(ms){clock=ms;const callbacks=[...tasks.values()];tasks.clear();callbacks.forEach(f=>f());}};}
test('opening waits for explicit play; audio and image reset to the same zero',()=>{const f=setup();f.step(800);assert.equal(f.audio.plays,0);assert.equal(f.drawn.length,0);f.player.play();assert.equal(f.audio.currentTime,0);assert.equal(f.audio.plays,1);assert.equal(f.drawn.at(-1),0);f.player.destroy();});
test('audio clock controls frames even during buffering and late callbacks',()=>{const f=setup();f.player.play();f.step(500);assert.equal(f.drawn.at(-1),0);f.audio.currentTime=.7;f.step(1500);assert.equal(f.drawn.at(-1),.7);f.player.destroy();});
test('pause freezes frames and replay restarts both tracks',()=>{const f=setup();f.player.play();f.audio.currentTime=.5;f.step(500);f.player.pause();const count=f.drawn.length;f.step(1000);assert.equal(f.drawn.length,count);assert.equal(f.audio.paused,true);f.player.play();assert.equal(f.audio.currentTime,0);assert.equal(f.drawn.at(-1),0);f.player.destroy();});
test('silent animation ends once instead of looping',()=>{const f=setup(null);f.player.play();f.step(700);assert.equal(f.drawn.at(-1),.7);f.step(1500);assert.equal(f.player.playing,false);assert.equal(f.player.time,1.2);assert.equal(f.tasks.size,0);});
test('a short audio finishes while a longer animation completes on the common timeline',()=>{const f=setup();f.player.play();f.audio.currentTime=.4;f.audio.ended=true;f.audio.dispatchEvent(new Event('ended'));assert.equal(f.tasks.size,1);f.step(400);assert.equal(f.drawn.at(-1),.8);f.step(1000);assert.equal(f.player.playing,false);});
test('closing cancels frames and ignores a late play rejection',async()=>{const f=setup();let reject;f.audio.play=()=>new Promise((_,no)=>reject=no);f.player.play();f.player.destroy();const count=f.drawn.length;reject(Error('closed'));await Promise.resolve();f.step(1000);assert.equal(f.tasks.size,0);assert.equal(f.drawn.length,count);assert.deepEqual(f.errors,[]);});
test('variable WebP delays select frames by elapsed audio time',()=>{assert.equal(frameAt([100,350,1000],.099),0);assert.equal(frameAt([100,350,1000],.1),1);assert.equal(frameAt([100,350,1000],.35),2);assert.equal(frameAt([100,350,1000],9),2);const bytes=fs.readFileSync(new URL('../examples/media/oi-anim.webp',import.meta.url)),t=timing(bytes);assert.ok(t.ends.length>1);assert.equal(t.total,1200);});
test('truncated WebP cannot index outside the buffer',()=>{const bytes=fs.readFileSync(new URL('../examples/media/oi-anim.webp',import.meta.url));assert.throws(()=>timing(bytes.subarray(0,25)));const bad=Buffer.from(bytes);bad.writeUInt32LE(0xffffffff,16);assert.throws(()=>timing(bad));});

test('playback accepts a WebP at 512,000 bytes and blocks a larger one',async()=>{
 const source=fs.readFileSync(new URL('../examples/media/oi-anim.webp',import.meta.url));
 const oldFetch=globalThis.fetch;
 const errors=[];
 class Decoder{
  tracks={ready:Promise.resolve(),selectedTrack:{frameCount:timing(source).ends.length}};
  async decode(){return {image:{close(){}}};}
  close(){}
 }
 const canvas={getContext:()=>({clearRect(){},drawImage(){}})};
 try{
  for(const size of [512_000,512_002]){
   const bytes=Buffer.alloc(size);
   source.copy(bytes);
   bytes.writeUInt32LE(size-8,4);
   bytes.write('JUNK',source.length);
   bytes.writeUInt32LE(size-source.length-8,source.length+4);
   globalThis.fetch=async()=>({ok:true,arrayBuffer:async()=>Uint8Array.from(bytes).buffer});
   const view=mount({canvas,url:'/local.webp',Decoder,failed:message=>errors.push(message)});
   try{await view.ready;}finally{view.destroy();}
   assert.deepEqual(errors,size===512_000?[]:['Prévia acima do limite.']);
  }
 }finally{globalThis.fetch=oldFetch;}
});

test('mount decodes one paused frame and closing releases the decoder',async()=>{const oldFetch=globalThis.fetch;const bytes=fs.readFileSync(new URL('../examples/media/oi-anim.webp',import.meta.url));let decodes=0,closes=0,framesClosed=0,draws=0;globalThis.fetch=async()=>({ok:true,arrayBuffer:async()=>bytes.buffer.slice(bytes.byteOffset,bytes.byteOffset+bytes.byteLength)});class Decoder{tracks={ready:Promise.resolve(),selectedTrack:{frameCount:timing(bytes).ends.length}};async decode(){decodes++;return {image:{close(){framesClosed++;}}};}close(){closes++;}}const canvas={getContext:()=>({clearRect(){},drawImage(){draws++;}})},audio=new Audio();try{const view=mount({canvas,url:'/local.webp',audio,duration:1.2,Decoder});await view.ready;assert.equal(audio.plays,0);assert.equal(decodes,1);assert.equal(draws,1);assert.equal(framesClosed,1);view.destroy();assert.equal(closes,1);}finally{globalThis.fetch=oldFetch;}});
