(function(root){
 'use strict';
 const supported=['pt','en','es'];
 const owns=(object,key)=>Object.prototype.hasOwnProperty.call(object,key);
 const normalize=value=>{const code=String(value||'pt').toLowerCase().split(/[-_]/)[0];return supported.includes(code)?code:'pt';};
 let language=normalize(root.FigurrLocale||root.navigator?.language),choice=root.FigurrLanguageChoice||'system';
 function translate(text,locale=language,values={}){
  const original=String(text??''),parts=original.match(/^(\s*)([\s\S]*?)(\s*)$/);
  const key=parts[2],lang=normalize(locale),catalog=root.FigurrMessages?.[lang];
  const translated=lang==='pt'?key:catalog&&owns(catalog,key)?catalog[key]:key;
  // Only explicit UI calls translate text; user names, paths and filenames stay untouched.
  return parts[1]+translated.replace(/\{(\w+)\}/g,(match,key)=>owns(values,key)?String(values[key]):match)+parts[3];
 }
 const api={normalize,translate,t:(text,values)=>translate(text,language,values),get language(){return language;},get choice(){return choice;},get locale(){return language==='pt'?'pt-BR':language;},setLanguage(locale,selected='system'){language=normalize(locale);choice=['system',...supported].includes(selected)?selected:'system';if(root.document)root.document.documentElement.lang=language==='pt'?'pt-BR':language;return language;}};
 root.FigurrI18n=api;api.setLanguage(language,choice);
 if(typeof module!=='undefined'&&module.exports)module.exports=api;
})(typeof globalThis!=='undefined'?globalThis:this);
