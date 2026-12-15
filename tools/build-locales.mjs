import fs from 'node:fs';
const root=new URL('../app/src/main/assets/',import.meta.url);
const data=JSON.parse(fs.readFileSync(new URL('i18n-data.json',root),'utf8'));
fs.writeFileSync(new URL('i18n-data.js',root),'/* Generated from i18n-data.json. */\nglobalThis.FigurrMessages='+JSON.stringify(data)+';\n');
