'use strict';
const imageFieldIds={zoom:'edit-zoom',panX:'edit-x',panY:'edit-y',start:'edit-start',duration:'edit-duration',fps:'edit-fps',quality:'edit-quality',detail:'edit-detail'};
function imageInputs(){
 const values={};
 for(const [key,id] of Object.entries(imageFieldIds))if($(id))values[key]=$(id).value;
 values.compact=!!editor.sticker.settings.compact;
 values.sceneQuality=editor.sticker.settings.sceneQuality||null;
 return values;
}
function renderImageUndo(){
 const button=$('undo-image');
 if(button)button.disabled=!editor.imageHistory?.entries.length;
}
function recordImageChange(){
 const values=imageInputs(),history=editor.imageHistory||(editor.imageHistory={entries:[],current:values});
 if(JSON.stringify(values)!==JSON.stringify(history.current)){
  history.entries.push(history.current);
  if(history.entries.length>20)history.entries.shift();
  history.current=values;
 }
 renderImageUndo();
}
function undoImage(){
 const previous=editor.imageHistory?.entries.pop();
 if(!previous)return;
 for(const [key,id] of Object.entries(imageFieldIds))if($(id)&&previous[key]!==undefined)$(id).value=previous[key];
 editor.sticker.settings.compact=previous.compact;
 if(previous.sceneQuality)editor.sticker.settings.sceneQuality=previous.sceneQuality;else delete editor.sticker.settings.sceneQuality;
 editor.imageHistory.current=previous;
 editor.updateTrim?.(true);framePreview();
 $('edit-fps')?.oninput?.();$('edit-quality')?.oninput?.();renderImageUndo();
}
function applyQuickEditor(){
 $('panel-image').dataset.quick=String(!!editor.quick);
 $('quick-import-actions').hidden=!editor.quick;
 const save=$('save-edit-button'),s=editor.sticker;
 save.innerHTML=icon('check')+' '+tr(editor.quick?'Criar automaticamente':s.draft?'Converter e salvar':'Salvar alterações');
 if(editor.quick)$('estimate-footer').textContent=tr('O Figurr ajusta a imagem para caber no limite do WhatsApp.');
}

function imageEditorPanel(s,o,info){
 const video=info.kind==='video',animated=s.animated;
 return `<div class="editor-frame" id="frame-stage" aria-label="${tr("Enquadramento: arraste para mover e use dois dedos para zoom")}">${video?`<video id="edit-media" playsinline preload="metadata" src="${source(s.source)}"></video>`:`<img id="edit-media" draggable="false" src="${source(s.source)}" alt="${tr("Original da figurinha")}">`}<span class="frame-label">512 × 512</span><div class="frame-tools"><button type="button" id="undo-image" data-action="undo-image" aria-label="${tr('Desfazer alterações da imagem')}" title="${tr('Desfazer alterações da imagem')}" disabled>↶</button><button type="button" data-action="frame-minus" aria-label="${tr("Diminuir zoom")}">−</button><button type="button" data-action="frame-plus" aria-label="${tr("Aumentar zoom")}">+</button><button type="button" data-action="reset-frame" aria-label="${tr("Centralizar e redefinir zoom")}">↺</button></div></div><div id="quick-import-actions" hidden><p class="hint">${tr('Use até os primeiros 10 segundos com enquadramento e qualidade automáticos.')}</p><button class="button full" data-action="manual-video">${tr('Editar corte e ajustes')}</button></div><p class="gesture-hint">${tr("Arraste a imagem para enquadrar · dois dedos para zoom")}</p>${video?`<div class="clip-player"><div class="clip-transport"><button class="button small" id="clip-play" data-action="play-cut">${icon('play')}${tr(" Ouvir e ver corte")}</button><output id="clip-clock">${(0).toLocaleString(FigurrI18n.locale,{minimumFractionDigits:2})} s</output></div><div class="clip-ruler" id="clip-ruler" aria-label="${tr("Linha do tempo do vídeo")}"><div class="clip-selection" id="clip-selection" data-trim="window" aria-label="${tr("Mover trecho selecionado")}"></div><button class="trim-handle start" id="trim-in" data-trim="start" role="slider" aria-label="${tr("Início do corte")}" aria-valuemin="0" aria-valuemax="${info.durationMs/1000}">❮</button><button class="trim-handle end" id="trim-out" data-trim="end" role="slider" aria-label="${tr("Fim do corte")}" aria-valuemin="0" aria-valuemax="${info.durationMs/1000}">❯</button><div class="clip-playhead" id="clip-playhead"></div></div><div class="clip-ticks"><span>0 s</span><span>${sec(info.durationMs)}</span></div><div class="clip-marks"><button class="text" data-action="mark-in">${tr("Início aqui")}</button><strong id="clip-summary"></strong><button class="text" data-action="mark-out">${tr("Fim aqui")}</button></div><p class="hint">${tr("Arraste as pontas para cortar ou o trecho púrpura para movê-lo. Toque fora do trecho para buscar no vídeo. ")}${s.soundSource||editor.pendingSound?tr('O som escolhido tem corte independente na aba Áudio.'):tr('O áudio original acompanha o corte.')}</p></div>`:''}<div id="conversion-notice"></div><div class="image-tuning"><div class="control-heading"><label for="edit-zoom">Zoom</label><output id="edit-zoom-value"></output></div><input id="edit-zoom" type="range" min="0.5" max="3" step="0.01" value="${o.zoom||1}"><div class="field-row"><div><label class="label" for="edit-x">Horizontal</label><input id="edit-x" type="range" min="-100" max="100" step="0.1" value="${o.panX||0}"></div><div><label class="label" for="edit-y">Vertical</label><input id="edit-y" type="range" min="-100" max="100" step="0.1" value="${o.panY||0}"></div></div>${animated?`<div class="section-divider"></div><h3>${tr("Trecho selecionado")}</h3><div class="field-row"><div><label class="label" for="edit-start">${tr("Começa em (s)")}</label><input id="edit-start" type="number" min="0" step="0.01" value="${o.start||0}"></div><div><label class="label" for="edit-duration">${tr("Duração (s)")}</label><input id="edit-duration" type="number" min="0.5" max="10" step="0.01" value="${o.duration||5}"></div></div><label class="label" for="trim-start-slider">${tr("Deslocar o início")}</label><input id="trim-start-slider" type="range" min="0" max="${Math.max(0,(info.durationMs||10000)/1000-.5)}" step="0.01"><label class="label" for="trim-duration-slider">${tr("Ajustar duração")}</label><input id="trim-duration-slider" type="range" min="0.5" max="10" step="0.01"><div class="fit-tools" id="fit-tools"><button class="button full" id="auto-fit-button" data-action="auto-fit">${tr("Ajustar para caber em 512 KB")}</button></div><details class="disclosure" id="encoding-options"><summary>${tr("Ajustes avançados")}</summary><label class="label" for="edit-fps">${tr("Taxa de quadros: ")}<span id="edit-fps-value"></span></label><input id="edit-fps" type="range" min="1" max="30" value="${o.fps||12}"><label class="label" for="edit-quality">${tr("Qualidade da imagem: ")}<span id="edit-quality-value"></span></label><input id="edit-quality" type="range" min="20" max="90" step="1" value="${o.imageQuality||50}"><label class="label" for="edit-detail">${tr("Detalhe antes de ampliar para 512 px")}</label><select id="edit-detail">${[512,448,384,320,256,192,128].map(n=>`<option value="${n}" ${(o.detailSize||512)===n?'selected':''}>${n===512?tr('Original · 512 px'):n+' px → 512 px'}</option>`).join('')}</select><p class="hint">${tr("Uma conversão com os valores escolhidos, em 512×512. Menos FPS e um trecho menor também reduzem o tempo de conversão.")}</p></details><div id="size-estimate" class="size-estimate" aria-live="polite"></div>`:''}</div>`;
}
function bindFrameGestures(){
 const stage=$('frame-stage'),pointers=new Map();let anchor;
 const frame=()=>({zoom:Number($('edit-zoom').value),panX:Number($('edit-x').value),panY:Number($('edit-y').value)});
 function sample(){const pts=[...pointers.values()],r=stage.getBoundingClientRect();return {x:pts.reduce((s,p)=>s+p.x,0)/pts.length-r.left-r.width/2,y:pts.reduce((s,p)=>s+p.y,0)/pts.length-r.top-r.height/2,distance:pts.length>1?Math.hypot(pts[1].x-pts[0].x,pts[1].y-pts[0].y):0,width:r.width};}
 function rebase(){anchor=pointers.size?{...sample(),frame:frame()}:null;}
 stage.addEventListener('pointerdown',e=>{if(editor.quick||e.target.closest('button'))return;e.preventDefault();pointers.set(e.pointerId,{x:e.clientX,y:e.clientY});stage.setPointerCapture(e.pointerId);rebase();});
 stage.addEventListener('pointermove',e=>{if(!pointers.has(e.pointerId))return;e.preventDefault();pointers.set(e.pointerId,{x:e.clientX,y:e.clientY});const now=sample(),value=StickerEditor.gesture(anchor.frame,anchor,now,anchor.distance?now.distance/anchor.distance:1,now.width);setFrame(value);});
 for(const type of ['pointerup','pointercancel','lostpointercapture'])stage.addEventListener(type,e=>{if(pointers.delete(e.pointerId)&&!pointers.size)recordImageChange();rebase();});
 stage.addEventListener('dblclick',e=>{if(!editor.quick&&!e.target.closest('button')){e.preventDefault();setFrame({zoom:1,panX:0,panY:0});recordImageChange();}});
}
function setFrame(value){$('edit-zoom').value=value.zoom;$('edit-x').value=value.panX;$('edit-y').value=value.panY;framePreview();}
function changeFrameZoom(amount){setFrame({zoom:StickerEditor.clamp(Number($('edit-zoom').value)+amount,.5,3),panX:Number($('edit-x').value),panY:Number($('edit-y').value)});recordImageChange();}
function bindClipEditor(info){
 if(!$('edit-start'))return;
 const total=Math.max(.5,(info.durationMs||10000)/1000),video=info.kind==='video'?$('edit-media'):null,ruler=$('clip-ruler');
 const get=()=>StickerEditor.trim($('edit-start').value,$('edit-duration').value,total);
 let playback;
 const seek=time=>playback?.preview(StickerEditor.clamp(time,0,total-.001));
 function update(selection,preview){const t=selection||get();$('edit-start').value=t.start.toFixed(2);$('edit-duration').value=t.duration.toFixed(2);$('trim-start-slider').value=t.start;$('trim-start-slider').max=Math.max(0,total-t.duration);$('trim-duration-slider').value=t.duration;$('trim-duration-slider').max=Math.min(10,total-t.start);
  if(ruler){$('clip-selection').style.left=t.start/total*100+'%';$('clip-selection').style.width=t.duration/total*100+'%';$('trim-in').style.left=t.start/total*100+'%';$('trim-out').style.left=t.end/total*100+'%';for(const [id,value] of [['trim-in',t.start],['trim-out',t.end]]){$(id).setAttribute('aria-valuenow',value.toFixed(2));$(id).setAttribute('aria-valuetext',value.toFixed(2)+tr(' segundos'));}$('clip-summary').textContent=t.start.toLocaleString(FigurrI18n.locale,{minimumFractionDigits:2,maximumFractionDigits:2})+' → '+t.end.toLocaleString(FigurrI18n.locale,{minimumFractionDigits:2,maximumFractionDigits:2})+' s';}
  if(preview!==undefined)seek(preview);renderSizeEstimate();
 }
 editor.updateTrim=(preview=false)=>update(undefined,preview?get().start:undefined);
 for(const id of ['edit-start','edit-duration','trim-start-slider','trim-duration-slider'])$(id).addEventListener(id.startsWith('trim-')?'input':'change',()=>{if(id==='trim-start-slider')$('edit-start').value=$(id).value;if(id==='trim-duration-slider')$('edit-duration').value=$(id).value;const t=get();update(t,id.includes('duration')?t.end-.01:t.start);if(!id.startsWith('trim-'))recordImageChange();});
 for(const id of ['trim-start-slider','trim-duration-slider'])$(id).addEventListener('change',recordImageChange);
 if(!video){update();return;}
 let drag;
 const time=e=>StickerEditor.clamp((e.clientX-ruler.getBoundingClientRect().left)/ruler.clientWidth*total,0,total);
 ruler.addEventListener('pointerdown',e=>{e.preventDefault();video.pause();const kind=e.target.closest('[data-trim]')?.dataset.trim||'seek';drag={kind,time:time(e),selection:get()};ruler.setPointerCapture(e.pointerId);if(kind==='seek')seek(time(e));});
 ruler.addEventListener('pointermove',e=>{if(!drag)return;e.preventDefault();const at=time(e),before=drag.selection;if(drag.kind==='seek')seek(at);else if(drag.kind==='window'){const next=StickerEditor.trim(before.start+at-drag.time,before.duration,total);update(next,next.start);}else{const next=StickerEditor.edge(drag.kind,at,before,total);update(next,drag.kind==='start'?next.start:next.end-.01);}});
 for(const type of ['pointerup','pointercancel','lostpointercapture'])ruler.addEventListener(type,()=>{if(drag?.kind!=='seek')recordImageChange();drag=null;playback.flush();});
 for(const [id,kind] of [['trim-in','start'],['trim-out','end']])$(id).addEventListener('keydown',e=>{if(!['ArrowLeft','ArrowRight'].includes(e.key))return;e.preventDefault();const before=get(),at=(kind==='start'?before.start:before.end)+(e.key==='ArrowLeft'?-.1:.1);const next=StickerEditor.edge(kind,at,before,total);update(next,kind==='start'?next.start:next.end-.01);recordImageChange();});
 let transportState='';
 playback=ClipPlayback.create(video,{selection:get,failed:toast,changed:status=>{
  $('clip-clock').textContent=video.currentTime.toLocaleString(FigurrI18n.locale,{minimumFractionDigits:2,maximumFractionDigits:2})+' s';$('clip-playhead').style.left=StickerEditor.clamp(video.currentTime/total*100,0,100)+'%';
  const next=JSON.stringify([status.playing,status.pending,status.error]);if(next!==transportState){transportState=next;$('clip-play').innerHTML=icon(status.playing?'stop':'play')+(status.playing?(status.pending?tr(' Preparando corte…'):tr(' Pausar')):(status.error?tr(' Recarregar e reproduzir'):tr(' Ouvir e ver corte')));}
 }});editor.videoPlayback=playback;
 editor.playCut=()=>{video.muted=!$('edit-sound').checked||!!(editor.sticker.soundSource||editor.pendingSound);playback.play();};
 editor.markCut=kind=>{const next=StickerEditor.mark(kind,video.currentTime,get(),total);update(next);recordImageChange();};
 update();playback.preview(get().start,true);
}

function renderSizeEstimate(){
 const box=$('size-estimate');if(!box||!editor||!$('edit-fps'))return;
 const original=state.packs.find(p=>p.id===editor.packId)?.stickers.find(s=>s.id===editor.sticker.id)||editor.sticker;
 const o=readEditor(),s=editor.sticker,external=!!(s.soundSource||editor.pendingSound),hasSound=external||s.info?.hasAudio,audioKey=StickerSize.audioKey(s,o,editor.pendingSound);
 if(editor.analysis?.phase==='running'&&(StickerSize.key(o)!==StickerSize.key(editor.analysis.settings)||audioKey!==editor.analysis.audioKey))cancelSizeAnalysis();
 const probes=[...(original.sizeProbes||[]),...(editor.probe?[editor.probe]:[])];
 const result=StickerSize.estimate(original,o,{samples:original.sizeSamples||[],probes,audioKey,detail:editor.previewDetail??.1,hasSound,soundDuration:external?Math.min(o.soundDuration||10,(editor.pendingSound?.durationMs||10000)/1000):o.duration});
 if(!result)return;editor.needsAnalysis=!['probe','measured'].includes(result.image.basis)||(!!result.audio&&result.audio.basis!=='measured');editor.idleAnalysis?.update(StickerSize.key(o)+'|'+audioKey);const image=result.image,range=n=>fileSize(n.min)+' – '+fileSize(n.max),labels={'likely-fits':image.basis==='measured'?tr('Imagem dentro dos 512 KB'):tr('Tende a caber em 512 KB'),'likely-large':image.basis==='measured'?tr('Acima de 512 KB'):tr('Provavelmente acima de 512 KB'),uncertain:tr('Próximo do limite: a margem pode ultrapassar 512 KB')};
 const measured=image.basis==='measured',refined=image.basis==='probe',summary=measured?fileSize(image.expected)+tr(' · medido'):refined?'~'+fileSize(image.expected)+' (±'+Math.round(image.margin*100)+'%)':'~'+fileSize(image.expected)+tr(' · prévia rápida');
 const audio=result.audio?(result.audio.basis==='measured'?fileSize(result.audio.expected)+tr(' · medido'):range(result.audio)):tr('Sem áudio');
 const footer=$('estimate-footer');if(footer&&!editor.quick)footer.textContent=tr('Imagem: ')+summary+(result.audio?tr(' · áudio: ')+fileSize(result.audio.expected):'')+(o.detailSize&&o.detailSize!==512?tr(' · detalhe ')+o.detailSize+' → 512 px':'');
 const phase=editor.analysis?.phase,working=['running','cancelling'].includes(phase),label=measured?tr('Tamanho já medido'):refined?tr('Amostras reais do trecho'):tr('Estimativa rápida');
 const save=$('save-edit-button');if(save)save.disabled=!!editor.saving||(working&&editor.analysis.kind==='fit');
 const fitButton=$('auto-fit-button');if(fitButton){fitButton.classList.toggle('primary',!!editor.issue||image.status==='likely-large');fitButton.disabled=working&&editor.analysis.kind==='fit';fitButton.textContent=fitButton.disabled?tr('Ajustando…'):tr('Ajustar para caber em 512 KB');}
 box.classList.toggle('estimate-warning',image.status!=='likely-fits');box.innerHTML=`<div class="estimate-title"><b>${label}</b><span>${refined?image.sampledFrames+'/'+image.totalFrames+tr(' quadros'):'512 × 512'}</span></div><p>${tr("Imagem: ")}<strong>${summary}</strong></p><p class="estimate-status">${labels[image.status]}</p>${StickerSize.sceneKey(o)?`<p><strong>${tr('Qualidade adaptada por cena')}</strong></p>`:''}<p>${tr("Áudio separado: ")}<strong>${audio}</strong></p>${!refined&&!measured?("<small>"+tr("A prévia rápida tem baixa precisão. Faixa inicial: "))+range(image)+(tr(". A análise começa automaticamente após uma pausa nos ajustes.")+"</small>"):refined?("<small>"+tr("Margem da amostragem, sem garantia absoluta. Mudanças de cena podem alterar o resultado.")+"</small>"):''}<div class="estimate-actions">${editor.fit&&StickerSize.key(editor.fit.settings)===StickerSize.key(o)?("<button class=\"button small\" data-action=\"preview-fit\">"+tr("Ver resultado ajustado")+"</button>"):''}${working?'<button class="text" data-action="cancel-size-analysis" '+(phase==='cancelling'?'disabled':'')+(">"+tr("Cancelar")+"</button>"):''}</div><small role="status">${working?esc(phase==='cancelling'?tr('Cancelando…'):editor.analysis.message||tr('Analisando pequenas amostras…')):phase==='failed'?esc(editor.analysis.message):tr('O ajuste mantém o corte, compara qualidade fixa e por cena e tenta preservar o FPS antes de reduzi-lo. Confira a prévia antes de salvar.')}</small>`;
}
function refineSize(fit=false){
 if(!editor||state.busy)return;if(recording&&['requesting','recording','processing'].includes(recording.phase)){toast(tr('Finalize a gravação antes de analisar.'));return;}
 const settings=readEditor(),token='probe-'+Date.now()+'-'+Math.random().toString(36).slice(2),audioKey=StickerSize.audioKey(editor.sticker,settings,editor.pendingSound);
 editor.analysis={token,kind:fit?'fit':'probe',phase:'running',settings,audioKey};renderSizeEstimate();const request={action:fit?'autoFit':'analyzeSize',token,packId:editor.packId,stickerId:editor.sticker.id,settings,audioKey};if(editor.pendingSound)request.pendingSound=editor.pendingSound.source;post(request);
}
function cancelSizeAnalysis(){if(editor?.analysis?.phase!=='running')return;const token=editor.analysis.token;editor.analysis.phase='cancelling';post({action:'cancelSizeAnalysis',token});}

function autoFit(){
 if(!editor||state.busy)return;
 if(recording&&['requesting','recording','processing'].includes(recording.phase)){toast(tr('Finalize a gravação antes de ajustar.'));return;}
 $('edit-media')?.pause?.();editor.pendingFit=true;
 if(['running','cancelling'].includes(editor.analysis?.phase)){cancelSizeAnalysis();renderSizeEstimate();return;}
 editor.pendingFit=false;refineSize(true);
}
function analysisComplete(event){
 const analysis=editor.analysis,unchanged=StickerSize.key(readEditor())===StickerSize.key(analysis.settings)&&StickerSize.audioKey(editor.sticker,readEditor(),editor.pendingSound)===analysis.audioKey;
 editor.analysis={...analysis,phase:analysis.phase==='cancelling'&&event.phase==='running'?'cancelling':event.phase,message:event.message};
 if(event.result&&unchanged)editor.probe=event.result;
 if(event.fit&&unchanged&&analysis.phase!=='cancelling'){
  stashEditor();delete editor.sticker.settings.sceneQuality;editor.sticker.settings={...editor.sticker.settings,...event.fit.settings};editor.fit=event.fit;editor.issue=null;drawEditor();toast(tr('Verificado: ')+fileSize(event.fit.bytes)+' · '+event.fit.settings.fps+tr(' FPS · detalhe ')+event.fit.settings.detailSize+tr(' px. Confira a prévia.'));
 }
 if(['done','failed','cancelled'].includes(event.phase)&&editor.pendingFit){editor.pendingFit=false;refineSize(true);}
 renderSizeEstimate();
}
function previewFit(){
 if(!editor?.fit)return;stashEditor();editor.idleAnalysis?.stop();editor.videoPlayback?.destroy();pauseSheetMedia();editor.fitPreview=true;
 modal(`${sheetHead(tr('Resultado ajustado'))}<div class="preview-stage"><canvas id="preview-canvas" aria-label="${tr("Animação ajustada pausada")}"></canvas></div><button class="button full" id="preview-play" data-action="play-sticker-preview" disabled>${tr("Carregando prévia…")}</button><output id="preview-status" role="status"></output><p class="hint">${tr("Imagem verificada: ")}${fileSize(editor.fit.bytes)} · 512 × 512 · ${editor.fit.settings.fps}${tr(" FPS · qualidade ")}${editor.fit.settings.imageQuality}${StickerSize.sceneKey(editor.fit.settings)?' · '+tr('Qualidade adaptada por cena'):''}${tr(" · detalhe ")}${editor.fit.settings.detailSize} px.</p><p class="hint">${tr("Esta prévia mostra a animação. O corte e o áudio escolhido foram preservados; o áudio é associado ao salvar.")}</p><button class="button primary full" data-action="back-fit">${tr("Voltar ao editor")}</button>`);
 bindStickerPreview('/fit/'+editor.fit.preview,Math.min(9.99,editor.fit.settings.duration));
}
function bindSizeEstimate(){
 const owner=editor;editor.idleAnalysis?.stop();editor.idleAnalysis=IdleAnalysis.create({blocked:()=>editor!==owner||document.hidden||state.busy||editor.quick||editor.fitPreview||editor.tab==='art'||['running','cancelling'].includes(editor.analysis?.phase)||!!editor.pendingFit||!!(recording&&['requesting','recording','processing'].includes(recording.phase))||($('edit-media')?.tagName==='VIDEO'&&(!$('edit-media').paused||$('edit-media').seeking)),run:()=>{if(owner.needsAnalysis)refineSize();}});

 for(const id of ['edit-zoom','edit-x','edit-y','edit-fps','edit-quality','edit-detail','edit-bitrate','edit-sound','edit-normalize','sound-start','sound-duration'])$(id)?.addEventListener('input',renderSizeEstimate);
 const media=$('edit-media');const sample=()=>{if(!editor||editor.tab==='art'||media!==$('edit-media')||(media.tagName==='VIDEO'&&(!media.paused||media.seeking)))return;const detail=StickerSize.detail(media);if(detail!==null)editor.previewDetail=detail;renderSizeEstimate();};
 for(const event of ['loadeddata','seeked','load','pause'])media.addEventListener(event,sample);media.addEventListener('play',()=>{if(editor?.analysis?.phase==='running'){cancelSizeAnalysis();editor.idleAnalysis?.retry();}});renderSizeEstimate();
}
