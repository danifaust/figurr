'use strict';

const ART_LIMITS={layers:12,stamps:4,strokes:64,points:3600,drafts:16,marks:24,markPoints:640};
const artClamp=(n,min,max)=>Math.max(min,Math.min(max,n));
const emptyComposition=()=>({layers:[],strokes:[]});
const artData=()=>editor.sticker.settings.composition??emptyComposition();
const artUI=()=>editor.artUI||(editor.artUI={tool:'move',selected:-1,color:'#7c3aed',width:18,brush:'solid',undo:[],redo:[],drafts:new Set()});
const artCopy=data=>JSON.parse(JSON.stringify(data));
const artAction=(id,label,symbol='')=>`<button type="button" class="button small" data-art="${id}">${symbol?`<span aria-hidden="true">${symbol}</span> `:''}${tr(label)}</button>`;
const artTool=(id,label,symbol)=>`<button type="button" class="art-tool" data-art="tool-${id}" aria-pressed="false"><span aria-hidden="true">${symbol}</span>${tr(label)}</button>`;
const artRange=(id,label,min,max,value,step=1)=>`<label class="art-range"><span>${tr(label)}</span><input type="range" data-art-field="${id}" min="${min}" max="${max}" step="${step}" value="${value}"></label>`;
const artColor=(id,label,color)=>`<label class="art-color"><span>${tr(label)}</span><input type="color" data-art-field="${id}" value="${esc(color)}"></label>`;
const artSelect=(id,label,options,value)=>`<label class="art-field"><span>${tr(label)}</span><select data-art-field="${id}">${options.map(([key,name])=>`<option value="${key}" ${value===key?'selected':''}>${tr(name)}</option>`).join('')}</select></label>`;

const artHasGuides=cutout=>cutout?.marks.some(mark=>mark.kind==='keep')&&cutout.marks.some(mark=>mark.kind==='remove');
const artTiming=(layer,ms)=>!layer.timing||ms>=layer.timing.from&&ms<layer.timing.to;

function artDurationMs(){
 const start=Number($('edit-start')?.value||0);
 const available=Math.round((editor.sticker.info?.durationMs||0)-start*1000);
 return Math.max(10,Math.min(9990,available,Math.round(Number($('edit-duration')?.value||0)*1000)));
}

function artTimingControls(layer){
 if(!editor.sticker.animated)return '';
 const t=layer.timing;
 if(!t)return `<div class="art-actions">${artAction('enable-timing','Definir intervalo no trecho','◷')}</div>`;
 const end=Math.max(artDurationMs(),t.to);
 return `<div class="art-timing">
   <b>${tr('Exibir no intervalo')}</b>
   <output id="art-timing-range">${sec(t.from)} – ${sec(t.to)}</output>
   ${artRange('timing-from','Entrada',0,end-10,t.from,1)}
   ${artRange('timing-to','Saída',10,end,t.to,1)}
   <p class="hint">${tr('Os tempos são relativos ao início do trecho selecionado.')}</p>
   <p id="art-timing-hidden" class="hint" hidden>${tr('Camada fora do intervalo neste quadro.')}</p>
   ${artAction('clear-timing','Exibir no trecho inteiro')}
 </div>`;
}

function artBackgroundTools(model,data){
 return `<div class="art-actions">
   ${artAction('sample',model.sampling?'Cancelar seleção de cor':'Escolher cor no quadro','⌾')}
   ${data.background?artAction('clear-background','Restaurar cor original'):''}
 </div><p class="hint">${tr(model.sampling?'Toque na cor do fundo no quadro.':'Ideal para fundos de cor uniforme. Ajuste a tolerância para incluir tons próximos.')}</p>`+
 (data.background?artColor('background-color','Cor removida',data.background.color)+artRange('tolerance','Tolerância',1,160,data.background.tolerance):'')+
 `<div class="art-subgroup">
   <b>${tr('Recorte guiado')}</b>
   <p class="hint">${tr('Marque partes da pessoa ou objeto com Manter e exemplos do fundo com Remover. Use várias marcas se as cores variarem.')}</p>
   <div class="art-actions art-guide-buttons">
     <button class="button small" data-art="guide-keep" aria-pressed="${model.guide==='keep'}">${tr('Manter')}</button>
     <button class="button small" data-art="guide-remove" aria-pressed="${model.guide==='remove'}">${tr('Remover')}</button>
     ${model.guide?artAction('view-cutout','Ver recorte'):''}
     ${data.cutout?artAction('clear-cutout','Limpar marcas'):''}
   </div>
   ${data.cutout&&!artHasGuides(data.cutout)?`<p class="hint">${tr('Marque o que manter e o que remover para calcular o recorte.')}</p>`:''}
 </div>
 <div class="art-subgroup">
   <b>${tr('Contorno da silhueta')}</b>
   <p class="hint">${tr('Segue a borda da imagem recortada ou transparente.')}</p>
   ${artAction('toggle-outline',data.outline?'Remover contorno':'Adicionar contorno','◇')}
   ${data.outline?artColor('outline-color','Cor do contorno',data.outline.color)+artRange('outline-width','Espessura',2,32,data.outline.width):''}
 </div>`;
}

function artPanel(sticker){
 return `<div class="art-toolbar" aria-label="${tr('Ferramentas de edição')}">
   ${artTool('move','Mover','↔')}${artTool('text','Texto','T')}${artTool('brush','Desenhar','✎')}
   ${artTool('eraser','Borracha','◇')}${artTool('stamp','Carimbo','✦')}${artTool('background','Fundo','◩')}
  </div>
  <div class="art-workspace">
   <div class="art-stage" id="art-stage">
    <canvas id="art-canvas" width="512" height="512" aria-label="${tr('Quadro de edição da figurinha')}"></canvas>
    <form id="art-inline" class="art-inline" hidden>
     <textarea id="art-inline-text" rows="2" maxlength="120" aria-label="${tr('Texto da camada')}" placeholder="${tr('Seu texto')}"></textarea>
     <div class="art-actions">${artAction('cancel-inline','Cancelar')}<button class="button primary small" type="submit">${tr('Aplicar texto')}</button></div>
    </form>
   </div>
  </div>
  <div id="art-frame-status" class="art-frame-status" role="status" hidden></div>
  ${sticker.animated?`<div class="art-transport">
    <button id="art-play" type="button" class="button small" data-art="play" aria-label="${tr('Reproduzir trecho')}">${icon('play')}</button>
    <input id="art-scrub" aria-label="${tr('Ver outro quadro do trecho')}" type="range" min="0" max="1" step=".01" value="0">
    <output id="art-time">0 s</output>
   </div>`:''}
  <div class="art-dock">
   <div class="art-history">
    ${artAction('undo','Desfazer','↶')}${artAction('redo','Refazer','↷')}${artAction('dock','Opções','☷')}
   </div>
   <div id="art-dock-body" class="art-dock-body" hidden>
    <div id="art-tool-options" class="art-options"></div>
    <div id="art-layer-options"></div>
   </div>
  </div>`;
}

function artStateMarkup(){
 const model=artUI(),data=artData(),tools=$('art-tool-options'),layers=$('art-layer-options');
 if(!tools)return;
 $('art-dock-body').hidden=!model.dock;
 const dockButton=$('panel-art').querySelector('[data-art=dock]');
 dockButton.setAttribute('aria-expanded',String(!!model.dock));
 for(const button of $('panel-art').querySelectorAll('.art-tool')){
  button.setAttribute('aria-pressed',String(button.dataset.art===`tool-${model.tool}`));
 }
 for(const id of ['undo','redo'])$('panel-art').querySelector(`[data-art="${id}"]`).disabled=!model[id].length;
 switch(model.tool){
  case 'text':
   tools.innerHTML=`<p class="hint">${tr('Toque na imagem onde quer colocar o texto.')}</p>`+artAction('add-text','Adicionar texto','＋');break;
  case 'brush':
   tools.innerHTML=artColor('color','Cor do traço',model.color)+artRange('width','Espessura',2,100,model.width)+
    artSelect('brush','Pincel',[['solid','Sólido'],['marker','Marca-texto'],['neon','Neon']],model.brush);break;
  case 'eraser':
   tools.innerHTML=artSelect('eraseTarget','Apagar em',[['erase','Rabiscos'],['mask','Imagem de fundo']],model.eraseTarget||'erase')+
    artRange('width','Espessura',2,100,model.width);break;
  case 'stamp':
   tools.innerHTML=`<div class="art-actions">${artAction('pick-stamp','Imagem ou GIF','＋')}${artAction('library','Minhas figurinhas','▦')}</div>
    <p class="hint">${tr(editor.sticker.animated?'GIF e WebP animados se repetem durante o trecho. A edição mostra um quadro do carimbo.':'O pacote é estático. Carimbos animados usam o primeiro quadro.')}</p>`;
   if(model.library){
    const items=state.packs.flatMap(p=>p.stickers.filter(s=>!s.draft).map(s=>[p,s]));
    tools.insertAdjacentHTML('beforeend',items.length?`<div class="art-library">${items.map(([p,s])=>`<button type="button" class="art-library-item" data-art="use-sticker" data-pack="${esc(p.id)}" data-sticker="${esc(s.id)}" aria-label="${esc(s.label||s.originalName)}"><img loading="lazy" src="${asset(p,s.image)}" alt=""><span>${esc(s.label||s.originalName)}</span></button>`).join('')}</div>`:`<p class="hint">${tr('Salve uma figurinha para usá-la como carimbo.')}</p>`);
   }
   break;
  case 'background':
   tools.innerHTML=artBackgroundTools(model,data);
   break;
  default:
   tools.innerHTML=`<p class="hint">${tr('Toque numa camada para selecionar. Arraste para mover.')}</p>`;
 }
 const selected=data.layers[model.selected];
 if(!data.layers.length){layers.innerHTML='';return;}
 const label=(layer,i)=>layer.kind==='text'?layer.text.replace(/\n/g,' '):tr('Carimbo')+' '+(i+1);
 layers.innerHTML=`<div class="art-layer-box">
  <div class="art-layer-list" aria-label="${tr('Camadas')}">${data.layers.map((layer,i)=>`<button type="button" class="button small" data-art="select" data-index="${i}" aria-pressed="${i===model.selected}">${esc(label(layer,i))}</button>`).reverse().join('')}</div>
  ${selected?`<div class="art-layer-controls">
    ${selected.kind==='text'?`<label class="art-field"><span>${tr('Texto da camada')}</span><textarea data-art-field="text" maxlength="120" rows="2">${esc(selected.text)}</textarea></label>
     <div class="art-field-row">${artSelect('font','Fonte',[['sans','Sem serifa'],['serif','Com serifa'],['mono','Monoespaçada']],selected.font)}${artSelect('effect','Efeito',[['plain','Simples'],['outline','Contorno'],['shadow','Sombra'],['banner','Faixa']],selected.effect)}</div>
     ${artColor('layer-color','Cor do texto',selected.color)}`:''}
    ${artRange('size','Tamanho',selected.kind==='text'?16:24,selected.kind==='text'?128:512,selected.size)}
    ${artRange('angle','Rotação',-180,180,selected.angle)}
    ${artRange('alpha','Opacidade',.1,1,selected.alpha,.01)}
    ${artTimingControls(selected)}
    <div class="art-actions">
      ${artAction('forward','Trazer à frente','↑')}${artAction('backward','Enviar para trás','↓')}
      ${artAction('duplicate','Duplicar','⧉')}${artAction('remove','Excluir camada','×')}
    </div>
   </div>`:''}
 </div>`;
}

function artRemember(previous){
 const model=artUI();
 model.undo.push(previous);if(model.undo.length>20)model.undo.shift();
 model.redo.length=0;
}
function artUpdate(data){
 editor.sticker.settings.composition=data;
 editor.artDraw?.();
}
function artCommit(data){
 artRemember(artCopy(artData()));
 artUpdate(data);artStateMarkup();renderSizeEstimate();
}
function artLayerRoom(kind){
 const data=artData(),model=artUI();
 if(data.layers.length<ART_LIMITS.layers&&(kind!=='stamp'||data.layers.filter(l=>l.kind==='stamp').length<ART_LIMITS.stamps))return true;
 model.sampling=false;
 toast(tr('Use até 12 camadas, com até 4 carimbos.'));
 return false;
}
function artAddLayer(layer){
 if(!artLayerRoom(layer.kind))return false;
 const data=artCopy(artData()),model=artUI();
 data.layers.push(layer);model.selected=data.layers.length-1;model.tool='move';model.library=false;model.dock=true;
 artCommit(data);
 return true;
}
function artAcceptStamp(event){
 if(!editor||event.packId!==editor.packId||event.stickerId!==editor.sticker.id){
  post({action:'discardStamp',asset:event.asset});return;
 }
 const added=artAddLayer({kind:'stamp',asset:event.asset,x:256,y:256,size:180,angle:0,alpha:1});
 if(added)artUI().drafts.add(event.asset);
 else post({action:'discardStamp',asset:event.asset});
}
function artDiscardDrafts(){for(const asset of editor?.artUI?.drafts||[])post({action:'discardStamp',asset});}
function artFieldValue(input){
 const value=input.value,field=input.dataset.artField;
 if(field==='text')return value.replace(/\r/g,'').split('\n').slice(0,4).join('\n').slice(0,120);
 return input.type==='range'?Number(value):value;
}
function artControl(input){
 const field=input.dataset.artField,model=artUI(),value=artFieldValue(input);
 if(['color','width','brush','eraseTarget'].includes(field)){model[field]=value;return;}
 const data=artCopy(artData()),item=data.layers[model.selected];
 if(field==='tolerance')data.background.tolerance=value;
 else if(field==='background-color')data.background.color=value;
 else if(field==='outline-width')data.outline.width=value;
 else if(field==='outline-color')data.outline.color=value;
 else if(field==='timing-from'&&item?.timing)item.timing.from=Math.min(value,item.timing.to-10);
 else if(field==='timing-to'&&item?.timing)item.timing.to=Math.max(value,item.timing.from+10);
 else if(item)item[field==='layer-color'?'color':field]=field==='text'?(value.trim()?value:tr('Seu texto')):value;
 else return;
 if(field.startsWith('timing-')&&item?.timing){
  input.value=field==='timing-from'?item.timing.from:item.timing.to;
  $('art-timing-range').textContent=sec(item.timing.from)+' – '+sec(item.timing.to);
 }
 if(JSON.stringify(data)===JSON.stringify(artData()))return;
 if(!model.fieldBefore)model.fieldBefore=artCopy(artData());
 artUpdate(data);
}
function artCommitControl(input){
 const model=artUI();
 artControl(input);
 if(model.fieldBefore){artRemember(model.fieldBefore);model.fieldBefore=null;renderSizeEstimate();}
 if(input.dataset.artField==='text'){
  input.value=artData().layers[model.selected]?.text||'';
  const label=$('art-layer-options').querySelector('[aria-pressed=true]');
  if(label)label.textContent=input.value.replace(/\n/g,' ');
 }
 for(const id of ['undo','redo'])$('panel-art').querySelector(`[data-art="${id}"]`).disabled=!model[id].length;
}
function artButton(button){
 const action=button.dataset.art,model=artUI(),data=artCopy(artData());
 if(action==='play'){editor.toggleArtPlayback?.();return;}
 if(action==='cancel-inline'){editor.closeCanvasText?.();return;}
 editor.stopArtPlayback?.();
 if(action.startsWith('tool-')){
  model.tool=action.slice(5);model.sampling=false;model.guide=null;model.dock=model.tool!=='move';
  if($('art-dock-body'))$('art-dock-body').scrollTop=0;
  if(!['move','text','stamp'].includes(model.tool))model.selected=-1;
 }else if(action==='dock')model.dock=!model.dock;
 else if(action==='undo'||action==='redo'){
  const next=model[action].pop();if(!next)return;
  model[action==='undo'?'redo':'undo'].push(data);model.selected=-1;artUpdate(next);renderSizeEstimate();
 }else if(action==='add-text'){
  editor.beginCanvasText?.(256,256);return;
 }else if(action==='pick-stamp'||action==='use-sticker'){
  if(!artLayerRoom('stamp'))return;
  if(model.drafts.size>=ART_LIMITS.drafts){toast(tr('Salve a figurinha antes de adicionar mais carimbos.'));return;}
  const target={packId:editor.packId,stickerId:editor.sticker.id};
  post(action==='pick-stamp'?{action:'import',mode:'stamp',...target}:{action:'useStickerStamp',...target,fromPack:button.dataset.pack,fromSticker:button.dataset.sticker});
  return;
 }else if(action==='library')model.library=!model.library;
 else if(action==='sample'){model.sampling=!model.sampling;model.guide=null;}
 else if(action==='guide-keep'||action==='guide-remove'){
  model.sampling=false;model.guide=action==='guide-keep'?'keep':'remove';
  if(data.cutout)editor.showGuideFrame?.(data.cutout.referenceMs);
 }else if(action==='view-cutout')model.guide=null;
 else if(action==='clear-cutout'){delete data.cutout;model.guide=null;artCommit(data);return;}
 else if(action==='toggle-outline'){
  model.guide=null;model.sampling=false;
  if(data.outline)delete data.outline;else data.outline={color:'#ffffff',width:10};
  artCommit(data);return;
 }
 else if(action==='clear-background'){delete data.background;model.sampling=false;artCommit(data);return;}
 else if(action==='select'){model.selected=Number(button.dataset.index);model.tool='move';model.guide=null;model.sampling=false;model.dock=true;}
 else{
  const index=model.selected,layer=data.layers[index];if(!layer)return;
  if(action==='enable-timing')layer.timing={from:0,to:artDurationMs()};
  else if(action==='clear-timing')delete layer.timing;
  else if(action==='duplicate'){
   if(!artLayerRoom(layer.kind))return;
   const duplicate={...layer,x:artClamp(layer.x+20,0,512),y:artClamp(layer.y+20,0,512)};
   data.layers.splice(index+1,0,duplicate);model.selected=index+1;
  }else if(action==='remove'){data.layers.splice(index,1);model.selected=Math.min(index,data.layers.length-1);}
  else{
   const next=index+(action==='forward'?1:-1);if(next<0||next>=data.layers.length)return;
   [data.layers[index],data.layers[next]]=[data.layers[next],data.layers[index]];model.selected=next;
  }
  artCommit(data);return;
 }
 artStateMarkup();editor.artDraw?.();
}

function artStroke(ctx,stroke){
 const {kind,width,points,color,effect}=stroke;
 if(!points.length)return;
 ctx.save();
 ctx.lineCap=ctx.lineJoin='round';
 ctx.globalCompositeOperation=kind==='draw'?'source-over':'destination-out';
 ctx.strokeStyle=ctx.fillStyle=color||'#000000';
 function paint(size,opacity){
  ctx.globalAlpha=opacity;ctx.lineWidth=size;ctx.beginPath();
  if(points.length===2){ctx.arc(points[0],points[1],size/2,0,2*Math.PI);ctx.fill();return;}
  ctx.moveTo(points[0],points[1]);
  for(let i=2;i<points.length;i+=2)ctx.lineTo(points[i],points[i+1]);
  ctx.stroke();
 }
 if(effect==='neon')paint(width*2,65/255);
 paint(width,effect==='marker'?100/255:1);
 ctx.restore();
}
function artKeyPixels(image,color,tolerance){
 const [r,g,b]=[1,3,5].map(start=>parseInt(color.slice(start,start+2),16));
 const pixels=image.data;
 for(let i=0;i<pixels.length;i+=4){
  if(!pixels[i+3])continue;
  const distance=Math.max(Math.abs(pixels[i]-r),Math.abs(pixels[i+1]-g),Math.abs(pixels[i+2]-b));
  if(distance<tolerance+24)pixels[i+3]=Math.trunc(pixels[i+3]*Math.max(0,distance-tolerance)/24);
 }
}

function bindArtEditor(){
 const owner=editor,panel=$('panel-art'),canvas=$('art-canvas'),media=$('edit-media'),scrub=$('art-scrub');
 const ctx=canvas.getContext('2d');
 const buffer=()=>{const layer=document.createElement('canvas');layer.width=layer.height=512;return layer.getContext('2d',{willReadFrequently:true});};
 const base=buffer(),keyed=buffer(),ink=buffer(),images=new Map();
 let raf=0,baseKey=null,backgroundKey=null,hitBoxes=[],scrubTime=null,preview=null,previewTimer,lastPlayedFrame=null;
 const stage=$('art-stage'),workspace=stage.parentElement,form=$('art-inline'),field=$('art-inline-text');
 const sizeObserver=new ResizeObserver(()=>{
  const size=Math.floor(Math.min(workspace.clientWidth,workspace.clientHeight,340));
  if(size>0)stage.style.setProperty('--art-size',size+'px');
  if(inlineText)positionInline();
 });
 sizeObserver.observe(workspace);
 let inlineText=null,playing=false,playRaf=0,playStart=0,playClock=0,playBegan=false,sound=null,soundEnd=0;
 const playButton=$('art-play'),mediaIsVideo=media.tagName==='VIDEO';
 function transport(){
  if(!playButton)return;
  const label=playing?tr('Pausar'):tr('Reproduzir trecho');
  playButton.setAttribute('aria-label',label);playButton.title=label;
  playButton.innerHTML=icon(playing?'stop':'play');
 }
 function stopPlaying(){
  if(!playing)return;
  playing=false;cancelAnimationFrame(playRaf);
  if(mediaIsVideo)owner.videoPlayback?.pause();
  sound?.pause();sound=null;
  transport();schedule();
 }
 function playbackTick(){
  if(!playing||panel.hidden||editor!==owner){stopPlaying();return;}
  if(mediaIsVideo){
   if(!media.seeking&&media.readyState>=2&&!media.paused){
    playBegan=true;scrubTime=media.currentTime;
   }
   if(media.ended||playBegan&&media.paused||performance.now()-playClock>8500&&!playBegan){stopPlaying();return;}
  }else scrubTime=playStart+(performance.now()-playClock)/1000;
  const end=playStart+artDurationMs()/1000;
  if(scrubTime>=end){scrubTime=Math.max(playStart,end-.001);stopPlaying();return;}
  if(sound&&sound.currentTime>=soundEnd){sound.pause();sound=null;}
  scrub.value=scrubTime;schedule();
  playRaf=requestAnimationFrame(playbackTick);
 }
 owner.stopArtPlayback=stopPlaying;
 owner.toggleArtPlayback=()=>{
  if(playing){stopPlaying();return;}
  owner.closeCanvasText();
  artUI().guide=null;artUI().sampling=false;artStateMarkup();
  owner.cancelArtPreview();
  const settings=readEditor();
  playStart=settings.start||0;scrubTime=playStart;
  playClock=performance.now();playBegan=false;playing=true;
  if(!settings.mute&&(owner.pendingSound||owner.sticker.soundSource)){
   sound=$('edit-audio');
   if(sound){
    const start=settings.soundStart||0;soundEnd=start+(settings.soundDuration||artDurationMs()/1000);
    try{sound.currentTime=start;void sound.play().catch(()=>{});}catch{}
   }
  }
  if(mediaIsVideo)owner.playCut?.();
  transport();playRaf=requestAnimationFrame(playbackTick);
 };
 owner.closeCanvasText=()=>{inlineText=null;form.hidden=true;panel.classList.remove('art-typing');field.blur();};
 function positionInline(){
  const {x,y}=inlineText;
  form.style.left=Math.max(2,Math.min(stage.clientWidth-form.offsetWidth-2,x*stage.clientWidth/512-form.offsetWidth/2))+'px';
  form.style.top=Math.max(2,Math.min(stage.clientHeight-form.offsetHeight-2,y*stage.clientHeight/512-form.offsetHeight/2))+'px';
 }
 owner.beginCanvasText=(x,y,index=null)=>{
  const layer=artData().layers[index];
  if(!layer&&!artLayerRoom('text'))return;
  inlineText={x,y,index};
  field.value=layer?.text||'';
  panel.classList.add('art-typing');form.hidden=false;positionInline();
  field.focus();field.select();
 };
 owner.applyCanvasText=()=>{
  if(!inlineText)return;
  const {x,y,index}=inlineText,value=field.value.trim().split('\n').slice(0,4).join('\n').slice(0,120);
  owner.closeCanvasText();
  if(!value)return;
  if(index===null){
   artAddLayer({kind:'text',text:value,x,y,size:55,angle:0,alpha:1,color:'#ffffff',font:'sans',effect:'outline'});
  }else{
   const data=artCopy(artData());
   if(data.layers[index]?.kind!=='text')return;
   artUI().selected=index;artUI().dock=true;
   if(data.layers[index].text===value){artStateMarkup();schedule();return;}
   data.layers[index].text=value;artCommit(data);
  }
 };
 form.addEventListener('submit',event=>{event.preventDefault();owner.applyCanvasText();});
 field.addEventListener('keydown',event=>{
  if(event.key==='Escape'){event.preventDefault();owner.closeCanvasText();}
  if(event.key==='Enter'&&!event.shiftKey){event.preventDefault();owner.applyCanvasText();}
 });
 owner.disposeArt=()=>{
  stopPlaying();owner.cancelArtPreview?.();owner.closeCanvasText();sizeObserver.disconnect();cancelAnimationFrame(raf);
 };
 function sourceRect(){
  const w=media.videoWidth||media.naturalWidth||owner.sticker.info?.width;
  const h=media.videoHeight||media.naturalHeight||owner.sticker.info?.height;
  if(!w||!h)return null;
  const zoom=Number($('edit-zoom').value),scale=Math.min(512/w,512/h)*zoom;
  const width=w*scale,height=h*scale;
  return {width,height,x:(512-width)/2+Number($('edit-x').value)*2.56,
   y:(512-height)/2+Number($('edit-y').value)*2.56};
 }
 function timeMs(){return Math.round((scrubTime||0)*1000);}
 function sourcePoint(x,y){
  const rect=sourceRect();
  if(!rect||x<rect.x||x>rect.x+rect.width||y<rect.y||y>rect.y+rect.height)return null;
  return [Math.round((x-rect.x)*512/rect.width),Math.round((y-rect.y)*512/rect.height)];
 }
 function drawGuides(ctx,marks){
  const rect=sourceRect();if(!rect)return;
  for(const mark of marks){
   const points=mark.points.map((value,index)=>index%2?rect.y+value*rect.height/512:rect.x+value*rect.width/512);
   artStroke(ctx,{kind:'draw',width:10,points,effect:'solid',color:mark.kind==='keep'?'#32c98b':'#ef4e79'});
  }
 }
 function setFrameStatus(label){
  const node=$('art-frame-status'),text=label?tr(label):'';
  if(node.textContent!==text)node.textContent=text;
  node.hidden=!label;
 }
 function requestBase(data,bare){
  const full=playing&&data.layers.some(layer=>layer.kind==='stamp');
  const need=full||owner.sticker.info?.kind==='animation'||!bare&&(data.outline||artHasGuides(data.cutout));
  if(!need)return null;
  const options={start:Number($('edit-start')?.value||0),zoom:Number($('edit-zoom').value),
   panX:Number($('edit-x').value),panY:Number($('edit-y').value)};
  if(!bare){
   const comp={layers:[],strokes:data.strokes.filter(stroke=>stroke.kind==='mask')};
   for(const field of ['background','cutout','outline'])if(data[field])comp[field]=data[field];
   options.composition=comp;
  }
  if(full)options.composition={...data};
  const time=playing?Math.max(Math.round(options.start*1000),Math.floor(timeMs()/140)*140):timeMs();
  const key=JSON.stringify([options,time,full]);
  if(preview?.key===key)return preview;
  if(playing&&preview?.status==='pending')return preview;
  clearTimeout(previewTimer);
  const current=preview={key,full,token:'art-'+Date.now()+'-'+Math.random().toString(36).slice(2),status:'pending'};
  previewTimer=setTimeout(()=>{
   if(editor===owner&&!panel.hidden&&canvas.isConnected&&preview===current){
    post({action:'artPreview',token:current.token,packId:owner.packId,stickerId:owner.sticker.id,time,renderLayers:full,settings:options});
   }
  },playing?0:130);
  return current;
 }
 owner.artPreviewEvent=event=>{
  if(preview?.token!==event.token)return;
  const current=preview;
  if(!event.ready){current.status='failed';schedule();return;}
  const image=new Image();
  image.onload=()=>{
   if(preview!==current)return;
   current.image=image;current.status='ready';
   if(playing)lastPlayedFrame=current;
   schedule();
  };
  image.onerror=()=>{if(preview===current){current.status='failed';schedule();}};
  image.src='/art-preview/'+encodeURIComponent(event.token);
 };
 owner.cancelArtPreview=()=>{
  clearTimeout(previewTimer);
  if(preview)post({action:'cancelArtPreview'});
  preview=null;lastPlayedFrame=null;
 };
 function drawBase(){
  const w=media.videoWidth||media.naturalWidth,h=media.videoHeight||media.naturalHeight;
  const zoom=Number($('edit-zoom').value),x=Number($('edit-x').value),y=Number($('edit-y').value);
  const key=JSON.stringify([w,h,media.currentTime,zoom,x,y]);
  if(key===baseKey)return;
  baseKey=key;backgroundKey=null;
  base.clearRect(0,0,512,512);
  if(w&&h&&(media.tagName!=='VIDEO'||media.readyState>=2)){
   const rect=sourceRect();
   base.drawImage(media,rect.x,rect.y,rect.width,rect.height);
  }
 }
 function drawLayer(layer,output){
  const {x,y,angle,size,alpha}=layer;
  let width=size,height=size,boxX=0,boxY=0;
  output.save();
  output.translate(x,y);output.rotate(angle*Math.PI/180);output.globalAlpha=alpha;
  if(layer.kind==='stamp'){
   let image=images.get(layer.asset);
   if(!image){
    image=new Image();image.addEventListener('load',schedule);image.src='/stamp/'+encodeURIComponent(layer.asset);
    images.set(layer.asset,image);
   }
   if(image.naturalWidth){
    const scale=size/Math.max(image.naturalWidth,image.naturalHeight);
    width=image.naturalWidth*scale;height=image.naturalHeight*scale;
    output.drawImage(image,-width/2,-height/2,width,height);
   }
  }else{
   const font=layer.font==='mono'?'monospace':layer.font==='serif'?'serif':'sans-serif';
   output.font=`bold ${size}px ${font}`;output.textAlign='center';output.lineJoin='round';
   const lines=layer.text.split('\n'),maxWidth=Math.max(1,...lines.map(line=>output.measureText(line).width));
   const scale=Math.min(1,480/maxWidth);output.scale(scale,1);
   width=maxWidth*scale;height=lines.length*size*1.22;boxX=layer.effect==='banner'?size*.2:0;boxY=4;
   lines.forEach((line,index)=>{
    const y=(index-(lines.length-1)/2)*size*1.22,baseline=y+size*.34;
    if(layer.effect==='banner'&&line){
     const w=output.measureText(line).width/2+size*.20,r=size*.18;
     output.globalAlpha=alpha*.86;output.fillStyle='#201637';output.beginPath();
     output.moveTo(-w+r,y-size*.57);
     output.arcTo(w,y-size*.57,w,y+size*.61,r);output.arcTo(w,y+size*.61,-w,y+size*.61,r);
     output.arcTo(-w,y+size*.61,-w,y-size*.57,r);output.arcTo(-w,y-size*.57,w,y-size*.57,r);
     output.closePath();output.fill();
    }
    output.globalAlpha=alpha*.88;output.fillStyle=output.strokeStyle='#000000';
    if(layer.effect==='outline'){output.lineWidth=size*.12;output.strokeText(line,0,baseline);}
    else if(layer.effect==='shadow')output.fillText(line,size*.06,baseline+size*.09);
    output.globalAlpha=alpha;output.fillStyle=layer.color;output.fillText(line,0,baseline);
   });
  }
  output.restore();
  return {width:Math.max(28,width+boxX*2),height:Math.max(28,height+boxY*2)};
 }
 function render(){
  raf=0;
  if(editor!==owner||panel.hidden||!canvas.isConnected)return;
  const model=artUI(),data=artData(),stroke=owner.artGesture?.stroke;
  drawBase();
  ctx.clearRect(0,0,512,512);
  const guiding=!!model.guide;
  const native=requestBase(data,guiding||model.sampling);
  const displayed=playing?lastPlayedFrame||native:native;
  const nativeImage=displayed?.image;
  if($('art-time'))$('art-time').textContent=sec(Math.max(0,timeMs()-Math.round(Number($('edit-start')?.value||0)*1000)));
  setFrameStatus(native?.status==='failed'?'Prévia indisponível para este quadro.':
   native?.status==='pending'&&!playing?'Atualizando a prévia…':guiding?'Quadro de referência do recorte':'');
  if(nativeImage)ctx.drawImage(nativeImage,0,0);
  else if(!data.background||model.sampling||guiding)ctx.drawImage(base.canvas,0,0);
  else{
   const key=JSON.stringify(data.background);
   if(key!==backgroundKey){
    const pixels=base.getImageData(0,0,512,512);
    artKeyPixels(pixels,data.background.color,data.background.tolerance);
    keyed.putImageData(pixels,0,0);backgroundKey=key;
   }
   ctx.drawImage(keyed.canvas,0,0);
  }
  if(model.sampling||nativeImage&&displayed.full)return;
  if(guiding){
   const marks=data.cutout?.marks||[],active=owner.artGesture?.mark;
   drawGuides(ctx,active?[...marks,active]:marks);
   return;
  }
  const strokes=stroke?[...data.strokes,stroke]:data.strokes;
  const visibleMasks=nativeImage?(stroke?[stroke]:[]):strokes;
  for(const stroke of visibleMasks)if(stroke.kind==='mask')artStroke(ctx,stroke);
  const elapsed=Math.max(0,timeMs()-Math.round(Number($('edit-start')?.value||0)*1000));
  hitBoxes=data.layers.map(layer=>artTiming(layer,elapsed)?drawLayer(layer,ctx):null);
  const hiddenTiming=$('art-timing-hidden');
  if(hiddenTiming)hiddenTiming.hidden=!!hitBoxes[model.selected];
  if(strokes.length){
   ink.clearRect(0,0,512,512);
   for(const stroke of strokes)if(stroke.kind!=='mask')artStroke(ink,stroke);
   ctx.drawImage(ink.canvas,0,0);
  }
  const layer=data.layers[model.selected],box=hitBoxes[model.selected];
  if(!playing&&layer&&box&&['move','stamp','text'].includes(model.tool)){
   ctx.save();ctx.translate(layer.x,layer.y);ctx.rotate(layer.angle*Math.PI/180);
   ctx.setLineDash([7,5]);ctx.strokeStyle='#ffffff';ctx.lineWidth=3;ctx.shadowColor='#351570';ctx.shadowBlur=4;
   ctx.strokeRect(-box.width/2-5,-box.height/2-5,box.width+10,box.height+10);ctx.restore();
  }
 }
 function schedule(){if(!raf)raf=requestAnimationFrame(render);}
 function point(event){
  const bounds=canvas.getBoundingClientRect();
  return [artClamp(Math.round((event.clientX-bounds.left)*512/bounds.width),0,512),artClamp(Math.round((event.clientY-bounds.top)*512/bounds.height),0,512)];
 }
 function selectAt(x,y,data){
  for(let index=data.layers.length-1;index>=0;index--){
   const l=data.layers[index],box=hitBoxes[index];if(!box)continue;
   const angle=l.angle*Math.PI/180,dx=x-l.x,dy=y-l.y;
   if(Math.abs(dx*Math.cos(angle)+dy*Math.sin(angle))<=box.width/2+10&&Math.abs(dy*Math.cos(angle)-dx*Math.sin(angle))<=box.height/2+10)return index;
  }
  return -1;
 }
 canvas.addEventListener('pointerdown',event=>{
  if(owner.artGesture||event.button!==0||inlineText)return;
  event.preventDefault();owner.stopArtPlayback?.();
  const [x,y]=point(event),model=artUI(),data=artData();
  if(model.tool==='text'){
   const hit=selectAt(x,y,data),layer=data.layers[hit];
   if(layer?.kind==='text')owner.beginCanvasText(layer.x,layer.y,hit);else owner.beginCanvasText(x,y);
   return;
  }
  if(model.sampling){
   drawBase();
   if(media.seeking||owner.sticker.info?.kind==='animation'&&!preview?.image)return;
   const sampling=owner.sticker.info?.kind==='animation'?ctx:base;
   const pixel=sampling.getImageData(Math.min(x,511),Math.min(y,511),1,1).data;
   if(!pixel[3]){toast(tr('Escolha um ponto dentro da imagem.'));return;}
   const color='#'+[pixel[0],pixel[1],pixel[2]].map(n=>n.toString(16).padStart(2,'0')).join('');
   model.sampling=false;artCommit({...data,background:{color,tolerance:data.background?.tolerance??34}});return;
  }
  const gesture={pointer:event.pointerId,x,y};
  if(model.guide){
   if(media.seeking||owner.sticker.info?.kind==='animation'&&!preview?.image)return;
   const normalized=sourcePoint(x,y);
   if(!normalized){toast(tr('Escolha um ponto dentro da imagem.'));return;}
   const marks=data.cutout?.marks||[],count=marks.reduce((sum,mark)=>sum+mark.points.length/2,0);
   if(marks.length>=ART_LIMITS.marks||count>=ART_LIMITS.markPoints){
    toast(tr('Limite de marcas atingido. Desfaça marcas para continuar.'));return;
   }
   gesture.remaining=ART_LIMITS.markPoints-count-1;
   gesture.mark={kind:model.guide,points:normalized};
   gesture.referenceMs=data.cutout?.referenceMs??timeMs();
  }else if(model.tool==='brush'||model.tool==='eraser'){
   const count=data.strokes.reduce((sum,stroke)=>sum+stroke.points.length/2,0);
   if(data.strokes.length>=ART_LIMITS.strokes||count>=ART_LIMITS.points){toast(tr('Limite de traços atingido. Desfaça os últimos traços para continuar.'));return;}
   gesture.remaining=ART_LIMITS.points-count-1;
   gesture.stroke={kind:model.tool==='brush'?'draw':model.eraseTarget||'erase',width:model.width,points:[x,y]};
   if(model.tool==='brush')Object.assign(gesture.stroke,{color:model.color,effect:model.brush});
  }else if(model.tool==='background')return;
  else{
   model.selected=selectAt(x,y,data);if(model.selected>=0)model.dock=true;artStateMarkup();
   if(model.selected<0){schedule();return;}
   gesture.index=model.selected;gesture.before=artCopy(data);
  }
  canvas.setPointerCapture(event.pointerId);owner.artGesture=gesture;schedule();
 });
 canvas.addEventListener('pointermove',event=>{
  const gesture=owner.artGesture;if(!gesture||gesture.pointer!==event.pointerId)return;
  const [x,y]=point(event);
  if(gesture.mark){
   const next=sourcePoint(x,y),points=gesture.mark.points,last=points.length;
   if(next&&gesture.remaining>0&&Math.hypot(next[0]-points[last-2],next[1]-points[last-1])>=8){
    points.push(...next);gesture.remaining--;
   }
  }else if(gesture.stroke){
   const points=gesture.stroke.points,last=points.length;
   if(gesture.remaining>0&&Math.hypot(x-points[last-2],y-points[last-1])>=3){
    points.push(x,y);gesture.remaining--;
   }
  }else{
   const data=artCopy(gesture.before),layer=data.layers[gesture.index];
   layer.x=artClamp(layer.x+x-gesture.x,0,512);
   layer.y=artClamp(layer.y+y-gesture.y,0,512);
   artUpdate(data);
  }
  schedule();
 });
 function end(event,cancelled){
  const gesture=owner.artGesture;if(!gesture||gesture.pointer!==event.pointerId)return;
  owner.artGesture=null;
  if(gesture.mark&&!cancelled){
   const data=artData(),marks=data.cutout?.marks||[];
   artCommit({...data,cutout:{referenceMs:gesture.referenceMs,marks:[...marks,gesture.mark]}});return;
  }
  if(gesture.stroke&&!cancelled){
   const data=artData();artCommit({...data,strokes:[...data.strokes,gesture.stroke]});return;
  }
  if(gesture.before){
   if(cancelled)artUpdate(gesture.before);
   else if(JSON.stringify(gesture.before)!==JSON.stringify(artData()))artRemember(gesture.before);
  }
  artStateMarkup();schedule();renderSizeEstimate();
 }
 canvas.addEventListener('pointerup',event=>end(event,false));
 canvas.addEventListener('pointercancel',event=>end(event,true));
 canvas.addEventListener('lostpointercapture',event=>end(event,true));
 panel.addEventListener('click',event=>{const button=event.target.closest('[data-art]');if(button)artButton(button);});
 panel.addEventListener('input',event=>{if(event.target.dataset.artField)artControl(event.target);});
 panel.addEventListener('change',event=>{if(event.target.dataset.artField)artCommitControl(event.target);});
 for(const name of ['load','loadeddata','seeked','pause']){
  media.addEventListener(name,()=>{baseKey=null;schedule();});
 }
 function scrubTo(time){
  scrubTime=time;
  if(media.tagName==='VIDEO'&&media.readyState>=1){
   try{media.currentTime=Math.min(Math.max(0,media.duration-.001),time);}catch{}
  }
  schedule();
 }
 if(scrub){
  scrub.addEventListener('input',()=>{
   stopPlaying();
   if(artUI().guide||artUI().sampling){artUI().guide=null;artUI().sampling=false;artStateMarkup();}
   scrubTo(Number(scrub.value));
  });
  media.addEventListener('loadedmetadata',()=>{if(!panel.hidden&&scrubTime!==null)scrubTo(scrubTime);});
 }
 owner.showGuideFrame=reference=>{
  if(scrub)scrub.value=reference/1000;
  scrubTo(reference/1000);
 };
 owner.artDraw=schedule;
 owner.showArt=()=>{
  if(scrub){
   const settings=readEditor(),start=settings.start||0;
   scrub.min=start;scrub.max=(Math.round(start*1000)+artDurationMs()-1)/1000;
   scrub.value=start;
   const guide=artUI().guide&&artData().cutout;
   if(guide)owner.showGuideFrame(guide.referenceMs);else scrubTo(start);
  }
  artStateMarkup();schedule();
 };
 if(!panel.hidden)owner.showArt();
}
