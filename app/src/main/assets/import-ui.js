'use strict';

function compatiblePacks(animated,count,excluding=''){
 return state.packs.filter(pack=>pack.id!==excluding&&pack.animated===animated&&pack.stickers.length+count<=30);
}

function destinationOptions(animated,count,preferred,extraNew=true,excluding=''){
 const packs=compatiblePacks(animated,count,excluding);
 const options=packs.map(pack=>`<option value="${esc(pack.id)}" ${pack.id===preferred?'selected':''}>${esc(pack.name)} · ${pack.stickers.length}/30</option>`);
 if(extraNew&&state.packs.length<10){
  options.push(`<option value="new" ${preferred==='new'?'selected':''}>${tr('Criar novo pacote')}</option>`);
 }
 return options.join('');
}

function showImportReview(batch){
 const groups=[];
 for(const [type,animated] of [['static',false],['animated',true]]){
  const files=batch.media.filter(file=>(file.kind!=='image')===animated);
  if(!files.length)continue;
  const packs=compatiblePacks(animated,files.length);
  const preferred=[batch.preferredPack,state.recentImport?.[type]].find(id=>packs.some(pack=>pack.id===id));
  const fallback=packs.length===1?packs[0].id:packs.length?'':'new';
  groups.push({type,animated,files,preferred:preferred||fallback});
 }
 importReview={...batch,groups};
 const sections=groups.map(({type,animated,files,preferred})=>{
  const options=destinationOptions(animated,files.length,preferred);
  const suggestedName=animated?tr('Minhas figurinhas animadas'):tr('Minhas figurinhas');
  return `<section class="import-group">
   <h3>${animated?tr('Animadas'):tr('Estáticas')} <span class="count">${files.length}</span></h3>
   <ul class="import-media">${files.map(file=>`<li>
    <span class="import-thumb">${file.thumbnail?`<img src="${esc(file.thumbnail)}" alt="">`:icon(file.kind==='video'?'film':'image')}</span>
    <span title="${esc(file.name)}">${esc(file.name)}</span>
   </li>`).join('')}</ul>
   <label class="label" for="destination-${type}">${tr('Adicionar ao pacote')}</label>
   <select id="destination-${type}" ${options?'':'disabled'}>
    ${options?(preferred?'':`<option value="" selected disabled>${tr('Escolha um pacote')}</option>`)+options:
    `<option value="">${tr('Nenhum pacote tem espaço para esta seleção')}</option>`}
   </select>
   <div id="destination-name-row-${type}">
    <label class="label" for="destination-name-${type}">${tr('Nome do pacote')}</label>
    <input id="destination-name-${type}" maxlength="128" value="${esc(suggestedName)}">
   </div>
  </section>`;
 }).join('');
 modal(`${sheetHead(tr('Adicionar figurinhas'))}
  ${groups.length>1?`<p class="hint">${tr('Estáticas e animadas ficam em pacotes separados. Escolha um destino para cada grupo.')}</p>`:''}
  ${sections}
  ${batch.sounds?`<p class="hint">${tr('Arquivos de áudio com o mesmo nome serão associados às figurinhas.')}</p>`:''}
  <div class="editor-footer"><p id="import-destination-hint" role="status"></p>
  <button class="button primary full" id="confirm-import" data-action="confirm-import"></button></div>`,'import-review-sheet');
 for(const {type} of groups){
  $('destination-'+type).onchange=updateImportReview;
  $('destination-name-'+type).oninput=updateImportReview;
 }
 updateImportReview();
}

function updateImportReview(){
 if(!importReview)return;
 let newCount=0,valid=true;
 const destinations={};
 for(const {type} of importReview.groups){
  const value=$('destination-'+type).value;
  const create=value==='new',name=$('destination-name-'+type).value.trim();
  $('destination-name-row-'+type).hidden=!create;
  if(create)newCount++;
  valid=valid&&Boolean(value)&&(!create||Boolean(name));
  destinations[type]=create?{name}:{packId:value};
 }
 const overLimit=state.packs.length+newCount>10;
 $('import-destination-hint').textContent=overLimit?tr('A biblioteca comporta até 10 pacotes. Escolha um pacote existente.'):'';
 const button=$('confirm-import'),count=importReview.media.length;
 const single=Object.values(destinations)[0];
 const pack=state.packs.find(p=>p.id===single.packId);
 if(importReview.groups.length===1&&pack){
  button.textContent=tr(count===1?'Adicionar 1 figurinha a {pack}':'Adicionar {count} figurinhas a {pack}',{count,pack:pack.name});
 }else if(importReview.groups.length===1&&single.name!==undefined){
  button.textContent=tr('Criar pacote e adicionar');
 }else button.textContent=tr(count===1?'Adicionar 1 figurinha':'Adicionar {count} figurinhas',{count});
 button.disabled=!valid||overLimit||state.busy||Boolean(importReview.saving);
 importReview.destinations=destinations;
}

function openTransfer(id,from){
 const pack=current(),sticker=pack?.stickers.find(item=>item.id===id);
 if(!sticker)return;
 const options=destinationOptions(pack.animated,1,'',false,pack.id);
 transferContext={packId:pack.id,stickerId:id,from};
 modal(`${sheetHead(tr('Mover para outro pacote'))}
  <p class="hint">${esc(sticker.label||sticker.originalName)} · ${esc(pack.name)}</p>
  ${options?`<label class="label" for="transfer-pack">${tr('Pacote de destino')}</label>
  <select id="transfer-pack">${options}</select>
  <button class="button primary full spaced" data-action="confirm-transfer">${tr('Mover figurinha')}</button>`:
  `<p class="hint">${tr('Crie ou libere espaço em outro pacote do mesmo tipo para mover esta figurinha.')}</p>`}`);
}
