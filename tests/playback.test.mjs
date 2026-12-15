import test from 'node:test';
import assert from 'node:assert/strict';
import {createRequire} from 'node:module';
const {create}=createRequire(import.meta.url)('../app/src/main/assets/clip-playback.js');
class Media extends EventTarget {
 paused=true;seeking=false;readyState=3;error=null;time=0;seeks=[];loads=0;plays=0;
 get currentTime(){return this.time;}
 set currentTime(value){this.target=value;this.seeks.push(value);this.seeking=true;}
 emit(name){this.dispatchEvent(new Event(name));}
 finishSeek(){this.time=this.target;this.seeking=false;this.readyState=3;this.emit('seeked');}
 pause(){this.paused=true;this.emit('pause');}
 play(){this.paused=false;this.plays++;this.emit('play');return Promise.resolve();}
 load(){this.loads++;this.readyState=0;this.error=null;this.seeking=false;this.time=0;}
}
function setup(){const media=new Media(),tasks=new Map(),errors=[];let id=0;const cut={start:27.4,end:37.4};
 const player=create(media,{selection:()=>cut,failed:e=>errors.push(e),delay:(fn,ms)=>{tasks.set(++id,{fn,ms});return id;},cancelDelay:i=>tasks.delete(i),every:()=>++id,cancelEvery:()=>{}});
 return {media,player,cut,errors,tasks,preview(){for(const [i,t] of [...tasks])if(t.ms===90){tasks.delete(i);t.fn();}}};
}
test('rapid preview changes coalesce and serialize the newest seek',()=>{const f=setup();for(const t of [3,10,27.4])f.player.preview(t);f.preview();assert.deepEqual(f.media.seeks,[27.4]);f.player.preview(30);f.preview();f.player.preview(32);f.preview();assert.deepEqual(f.media.seeks,[27.4]);f.media.finishSeek();assert.deepEqual(f.media.seeks,[27.4,32]);f.player.destroy();});
test('old timeupdate cannot pause play while destination is pending',()=>{const f=setup();f.media.time=42;f.media.seeking=true;f.media.target=40;f.player.play();f.media.emit('timeupdate');assert.equal(f.media.paused,false);f.media.finishSeek();assert.deepEqual(f.media.seeks,[27.4]);assert.equal(f.media.paused,false);f.media.finishSeek();f.media.time=28;f.media.emit('timeupdate');assert.equal(f.media.paused,false);f.media.time=37.5;f.media.emit('timeupdate');assert.equal(f.media.paused,true);f.player.destroy();});
test('fatal decode error reloads only on the next explicit play',()=>{const f=setup();f.media.error={code:3};f.media.readyState=1;f.media.emit('error');assert.equal(f.media.loads,0);f.player.play();assert.equal(f.media.loads,1);assert.equal(f.media.plays,1);assert.deepEqual(f.media.seeks,[]);f.media.readyState=1;f.media.emit('loadedmetadata');assert.deepEqual(f.media.seeks,[27.4]);f.media.finishSeek();assert.equal(f.media.paused,false);f.player.destroy();});
test('play remains in the explicit action even before metadata exists',()=>{const f=setup();f.media.readyState=0;f.player.play();assert.equal(f.media.plays,1);assert.deepEqual(f.media.seeks,[]);f.media.readyState=1;f.media.emit('loadedmetadata');assert.deepEqual(f.media.seeks,[27.4]);f.player.destroy();});
test('pause cancels the play watchdog and ignores a superseded play rejection',async()=>{const f=setup();let reject;f.media.play=()=>new Promise((_,no)=>reject=no);f.player.play();f.player.pause();reject(Object.assign(new Error('superseded'),{name:'AbortError'}));await Promise.resolve();assert.deepEqual(f.errors,[]);assert.equal([...f.tasks.values()].some(t=>t.ms===8000),false);f.player.destroy();});
test('disposing removes delayed seeks and media listeners',()=>{const f=setup();f.player.preview(10);f.player.destroy();assert.equal(f.tasks.size,0);f.media.emit('loadedmetadata');assert.deepEqual(f.media.seeks,[]);});

test('a spontaneous video play event cannot start silent preview playback',()=>{const f=setup();f.media.play();assert.equal(f.media.paused,true);f.player.play();assert.equal(f.media.paused,false);f.player.destroy();});
