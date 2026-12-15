import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';
const assets=new URL('../app/src/main/assets/',import.meta.url);
const read=name=>fs.readFileSync(new URL(name,assets),'utf8');
const catalogs=JSON.parse(read('i18n-data.json'));
function scope(locale){const context={FigurrLocale:locale};vm.runInNewContext(read('i18n-data.js')+'\n'+read('i18n.js')+'\n'+read('ai-prompt.js'),context);return context;}
test('regional Android locales select supported languages and unsupported ones fall back to Portuguese',()=>{
 for(const [input,expected]of [['en-US','en'],['en-GB','en'],['es-MX','es'],['es-ES','es'],['pt-PT','pt'],['pt-BR','pt'],['fr-FR','pt']])assert.equal(scope(input).FigurrI18n.language,expected);
});
test('both translations cover the same messages, and generated JavaScript matches the native catalog',()=>{
 assert.deepEqual(Object.keys(catalogs.en).sort(),Object.keys(catalogs.es).sort());assert.ok(Object.keys(catalogs.en).length>500);
 for(const messages of Object.values(catalogs))for(const value of Object.values(messages))assert.ok(typeof value==='string'&&value.trim());
 assert.equal(read('i18n-data.js'),'/* Generated from i18n-data.json. */\nglobalThis.FigurrMessages='+JSON.stringify(catalogs)+';\n');
});
test('translation preserves boundary whitespace, unknown user text and nonrecursive placeholders',()=>{
 const i=scope('en').FigurrI18n;
 assert.equal(i.t(' Meus pacotes '),' My packs ');assert.equal(i.t('Nome pessoal < & " arquivo.mp4'),'Nome pessoal < & " arquivo.mp4');
 assert.equal(i.t('Só mais {count} figurinhas',{count:2}),'Just 2 more stickers');
 i.setLanguage('es','es');assert.equal(i.t('Salvar alterações'),'Guardar cambios');assert.equal(i.choice,'es');
 i.setLanguage('pt-BR');assert.equal(i.t('Salvar alterações'),'Salvar alterações');
});
test('English and Spanish AI prompts preserve user content and machine-readable file format',()=>{
 for(const [locale,phrase,language]of [['en','Create a pack of','English'],['es','Crea un paquete de','español']]){
  const s=scope(locale);for(const type of ['static','animated'])for(const delivery of ['zip','grid']){
   const result=s.AIStickerPrompt.build({theme:'Meu tema pessoal 🎉',style:'Meu estilo',type,delivery,count:3,sound:'ai'});
   assert.ok(result.prompt.includes(phrase));assert.ok(result.prompt.includes(language));assert.ok(result.prompt.includes('Meu tema pessoal 🎉'));assert.ok(result.prompt.includes('Meu estilo'));
   if(result.manifest){assert.equal(result.manifest.format,'figurinhas-audio');assert.equal(result.manifest.type,type);assert.equal(result.manifest.stickers.length,3);assert.ok(result.prompt.includes(JSON.stringify(result.manifest,null,2)));assert.ok(result.manifest.stickers.every(s=>/^assets\/figurinha\d{2}\.(webp|png)$/.test(s.image)));}
   assert.ok(result.prompt.length<30000);
  }
 }
});
test('the upper-right slogan is removed and local scripts load before the app',()=>{
 const html=read('index.html');assert.ok(!html.includes('class="local"'));assert.ok(!html.includes('Tudo no seu celular'));
 for(const script of ['locale.js','i18n-data.js','i18n.js'])assert.ok(html.indexOf('/'+script)<html.indexOf('/app.js'));
});
test('translations also run in older WebViews without Object.hasOwn',()=>{
 const context={FigurrLocale:'en'};vm.runInNewContext('Object.hasOwn=undefined;\n'+read('i18n-data.js')+'\n'+read('i18n.js'),context);
 assert.equal(context.FigurrI18n.t('Salvar alterações'),'Save changes');
 assert.equal(context.FigurrI18n.t('Só mais {count} figurinhas',{count:2}),'Just 2 more stickers');
});
