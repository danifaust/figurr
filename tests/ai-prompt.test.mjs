import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
const scope={};vm.runInNewContext(readFileSync(new URL('../app/src/main/assets/ai-prompt.js',import.meta.url),'utf8'),scope);
const build=scope.AIStickerPrompt.build;
test('static ZIP includes exactly three distinct local files and valid JSON',()=>{
 const r=build({theme:'Meu "gato" 🐈',count:3});const m=JSON.parse(JSON.stringify(r.manifest));
 assert.equal(m.name,'Meu "gato" 🐈');assert.equal(m.stickers.length,3);assert.equal(new Set(m.stickers.map(s=>s.image)).size,3);
 assert.ok(m.stickers.every(s=>/^assets\/figurinha\d{2}\.png$/.test(s.image)&&!s.sound));
 assert.ok(r.prompt.includes(JSON.stringify(r.manifest,null,2)));assert.ok(r.prompt.includes('ZIP real'));
});
test('animated ZIP cannot request a static sheet',()=>{
 const r=build({type:'animated',delivery:'grid',count:30});assert.equal(r.grid,false);assert.equal(r.manifest.type,'animated');
 assert.ok(r.manifest.stickers.every(s=>s.image.endsWith('.webp')));assert.equal(r.manifest.stickers.length,30);assert.ok(r.prompt.length<30000);
});
test('optional sounds are explicit and never implied for the users own voice',()=>{
 assert.ok(build({sound:'ai'}).manifest.stickers.every(s=>s.sound.endsWith('.wav')));
 assert.ok(build({sound:'voice'}).manifest.stickers.every(s=>!s.sound));
 assert.ok(build({sound:'ai'}).prompt.includes('remova o campo sound'));
});
test('sheet uses original cell geometry and explains importing only filled cells',()=>{
 const r=build({delivery:'grid',count:5,sound:'ai'});assert.equal(r.manifest,null);assert.equal(r.rows,2);assert.equal(r.columns,3);
 assert.ok(r.prompt.includes('1536×1024'));assert.ok(r.prompt.includes('nesta grade: 1'));assert.ok(r.steps.some(s=>s.includes('primeiras 5 células')));
 assert.ok(r.prompt.includes('Não gere áudio'));
});
test('count is constrained to importable pack limits',()=>{
 assert.equal(build({count:0}).count,3);assert.equal(build({count:-8}).count,3);assert.equal(build({count:100}).count,30);
 assert.equal(build({count:4.8}).count,4);assert.equal(build({count:'bad'}).count,6);
});
test('missing inputs have useful defaults and overly long text cannot exceed copy limit',()=>{
 const r=build({theme:'x'.repeat(500),style:'y'.repeat(2000),count:30,sound:'ai'});
 assert.equal(r.manifest.name.length,120);assert.ok(r.prompt.length<30000);assert.equal(build().manifest.stickers.length,6);
});
