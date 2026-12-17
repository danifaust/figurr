import test from 'node:test';import assert from 'node:assert/strict';import {createRequire} from 'node:module';
const {estimate,ANIMATED_IMAGE_LIMIT_BYTES}=createRequire(import.meta.url)('../app/src/main/assets/size-estimate.js');
const sticker={draft:true,info:{kind:'video',width:480,height:854,durationMs:47136}},options={start:0,duration:9.99,fps:12,imageQuality:50,zoom:1,panX:0,panY:0,audioBitrate:32};
test('initial estimate is a range and needs no DOM, decoder or encoder',()=>{const e=estimate(sticker,options);assert.equal(e.image.basis,'initial');assert.ok(e.image.min<e.image.expected&&e.image.expected<e.image.max);assert.equal(e.audio,null);});
test('fewer frames, shorter cuts and lower quality reduce expected size',()=>{const original=estimate(sticker,options).image.expected;for(const settings of [{fps:6},{duration:5},{imageQuality:35}])assert.ok(estimate(sticker,{...options,...settings}).image.expected<original);});
test('measured FPS/quality example stays within ten percent after calibration',()=>{const sample={...options,quality:50,bytes:831194};const e=estimate(sticker,{...options,fps:6,imageQuality:35},{samples:[sample]});assert.equal(e.image.basis,'history');assert.ok(Math.abs(e.image.expected-352838)/352838<.1);assert.ok(e.image.min<352838&&e.image.max>352838);assert.equal(e.image.status,'likely-fits');});
test('moving the cut widens uncertainty even with a reference for the original',()=>{const sample={...options,bytes:831194};const e=estimate(sticker,{...options,start:27.4,fps:6,imageQuality:35},{samples:[sample]});assert.equal(e.image.status,'uncertain');assert.ok(e.image.max>ANIMATED_IMAGE_LIMIT_BYTES);});
test('audio has independent bounds including per-packet container overhead',()=>{const e=estimate(sticker,options,{hasSound:true});assert.ok(e.audio.min<54455&&e.audio.max>54455);assert.ok(Math.abs(e.audio.expected-54455)<2000);assert.equal(e.image.expected,estimate(sticker,options).image.expected);assert.equal(estimate(sticker,{...options,mute:true},{hasSound:true}).audio,null);});
test('the animated WebP can use all 512,000 bytes even with separate audio',()=>{
 const measured=bytes=>estimate(sticker,options,{samples:[{...options,bytes}],hasSound:true});
 const atLimit=measured(512_000);
 assert.equal(atLimit.image.status,'likely-fits');
 assert.ok(atLimit.image.expected+atLimit.audio.expected>512_000);
 assert.equal(measured(512_001).image.status,'likely-large');
 const probe={model:2,settings:options,expected:511_000,min:510_000,max:513_000};
 assert.equal(estimate(sticker,options,{probes:[probe]}).image.status,'uncertain');
});
test('a separate recorded sound uses its own duration and bitrate',()=>{const a=estimate(sticker,options,{hasSound:true,soundDuration:3.2}).audio,b=estimate(sticker,{...options,audioBitrate:16},{hasSound:true,soundDuration:3.2}).audio;assert.ok(a.max<estimate(sticker,options,{hasSound:true}).audio.max);assert.ok(b.expected<a.expected);});
test('framing changes the visible area while preserving the 512-pixel canvas',()=>{assert.ok(estimate(sticker,{...options,zoom:2}).image.expected>estimate(sticker,options).image.expected);});
test('an already converted sticker provides its actual FPS and quality as reference',()=>{const converted={...sticker,draft:false,settings:options,fps:6,quality:35,imageBytes:352838,durationMs:9990};const e=estimate(converted,{...options,fps:6,imageQuality:35});assert.equal(e.image.expected,352838);assert.equal(e.image.basis,'measured');});
test('texture proxy increases initial size; invalid inputs remain finite',()=>{assert.ok(estimate(sticker,options,{detail:.4}).image.expected>estimate(sticker,options,{detail:.02}).image.expected);const e=estimate({info:{kind:'video'}},{fps:NaN,duration:Infinity,zoom:'bad'},{samples:[{bytes:-1}]});assert.ok(Number.isFinite(e.image.max));assert.equal(estimate({info:{kind:'image'}},options),null);});

test('exactly matching previous conversion is a measurement, not a broad estimate',()=>{const e=estimate(sticker,options,{samples:[{...options,bytes:831194}]});assert.equal(e.image.basis,'measured');assert.equal(e.image.min,831194);assert.equal(e.image.max,831194);});
test('codec probe replaces the coarse model only for the exact image settings',()=>{const probe={model:2,settings:options,expected:810000,min:729000,max:891000,margin:.1,sampledFrames:30,totalFrames:120};const e=estimate(sticker,options,{probes:[probe]});assert.equal(e.image.basis,'probe');assert.equal(e.image.expected,810000);assert.notEqual(estimate(sticker,{...options,start:1},{probes:[probe]}).image.basis,'probe');assert.notEqual(estimate(sticker,{...options,zoom:2},{probes:[probe]}).image.basis,'probe');});
test('measurements of unedited art are invalidated by an overlay while audio measurements remain valid',()=>{
 const probe={model:2,settings:options,expected:440_000,min:440_000,max:440_000,exact:true,audioKey:'same-audio',audio:{bytes:36_000}};
 const edited={...options,composition:{layers:[{kind:'text',text:'Figurr'}],strokes:[]}};
 const e=estimate(sticker,edited,{samples:[{...options,bytes:440_000}],probes:[probe],hasSound:true,audioKey:'same-audio'});
 assert.notEqual(e.image.basis,'measured');
 assert.ok(e.image.min<e.image.expected&&e.image.max>e.image.expected);
 assert.equal(e.audio.expected,36_000);
 const guidesOnly={...options,composition:{layers:[],strokes:[],cutout:{referenceMs:0,marks:[{kind:'keep',points:[1,1]}]}}};
 assert.equal(estimate(sticker,guidesOnly,{probes:[probe]}).image.basis,'measured');
});
test('scene-quality schedules invalidate image measurements and expire when the cut changes',()=>{
 const plan={startMs:0,durationMs:9990,changes:[[0,-5],[1500,5]]};
 const settings={...options,sceneQuality:plan};
 const old={model:2,settings:options,expected:480000,min:480000,max:480000,exact:true};
 assert.notEqual(estimate(sticker,settings,{probes:[old]}).image.basis,'measured');
 const {key}=createRequire(import.meta.url)('../app/src/main/assets/size-estimate.js');
 assert.equal(key({...settings,start:.1}),key({...options,start:.1}));
 assert.notEqual(key(settings),key(options));
});
test('measured audio is invalidated by a changed audio signature',()=>{const probe={model:2,settings:options,expected:800000,min:720000,max:880000,margin:.1,audioKey:'original',audio:{bytes:54455}};const same=estimate(sticker,options,{probes:[probe],hasSound:true,audioKey:'original'}),changed=estimate(sticker,options,{probes:[probe],hasSound:true,audioKey:'new-bitrate'});assert.equal(same.audio.min,54455);assert.equal(same.audio.max,54455);assert.notEqual(changed.audio.min,changed.audio.max);});

test('audio already converted with unchanged settings is shown as measured',()=>{const s={...sticker,draft:false,settings:options,soundBytes:54455};const {audioKey}=createRequire(import.meta.url)('../app/src/main/assets/size-estimate.js');const e=estimate(s,options,{hasSound:true,audioKey:audioKey(s,options)});assert.equal(e.audio.basis,'measured');assert.equal(e.audio.min,e.audio.max);assert.notEqual(audioKey(s,options),audioKey(s,{...options,normalize:false}));});

test('internal detail invalidates precise image size while keeping audio reusable',()=>{const probe={model:2,settings:options,expected:800000,min:720000,max:880000,margin:.1,audioKey:'same-audio',audio:{bytes:54455}};const e=estimate(sticker,{...options,detailSize:256},{probes:[probe],hasSound:true,audioKey:'same-audio'});assert.notEqual(e.image.basis,'probe');assert.equal(e.audio.basis,'measured');assert.equal(e.audio.expected,54455);});
