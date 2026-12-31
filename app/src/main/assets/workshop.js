// SPDX-License-Identifier: GPL-3.0-only
"use strict";
const W=typeof I18n!=="undefined"?I18n:require("./i18n.js");
const profileLimits={PLA:[180,230,65,210,50],PETG:[210,260,85,235,60],TPU:[200,245,65,230,40]};
const initialProfiles=()=>Object.fromEntries(Object.entries(profileLimits).map(([k,v])=>[k,{n:v[3],b:v[4]}]));
const initialWorkshop=()=>({profiles:initialProfiles(),spools:[],cost:{grams:"",price:"",hours:"",watts:"",energy:"",pieces:1},maintenance:{base:0,prior:0,limit:1000,done:""}});
let workshop=initialWorkshop(),activeTab="cost",editingSpool=null,cameraOn=false,cameraPending=false,cameraId=0,cameraTimer=null,cameraFailures=0;
const money=v=>new Intl.NumberFormat(W.locale(),{style:"currency",currency:"EUR"}).format(v);
const num=(v,d=1)=>Number(v).toLocaleString(W.locale(),{maximumFractionDigits:d});
function costs(g,p,h,w,e,pieces){
  if(![g,p,h,w,e,pieces].every(Number.isFinite)||[g,p,h,w,e].some(v=>v<0)||pieces<1)return null;
  const material=g*p/1000,energy=h*w*e/1000,total=material+energy;
  return {material,energy,total,piece:total/pieces};
}
function activeProfile(k){
  const v=workshop.profiles[k],l=profileLimits[k];
  return v&&Number.isInteger(v.n)&&Number.isInteger(v.b)&&v.n>=l[0]&&v.n<=l[1]&&v.b>=0&&v.b<=l[2]?v:{n:l[3],b:l[4]};
}
function updatePresetLabels(){
  for(const k of Object.keys(profileLimits)){
    const el=document.querySelector('[data-command="'+k+'"] span'),p=activeProfile(k);
    if(el)el.textContent=p.n+W.t(" °C · cama ")+p.b+" °C";
  }
}
function loadWorkshop(){
  workshop=initialWorkshop();editingSpool=null;
  if(native&&config.serial)try{
    const v=JSON.parse(native.getWorkshop());
    if(v&&typeof v==="object"){
      if(v.profiles&&typeof v.profiles==="object")workshop.profiles={...workshop.profiles,...v.profiles};
      if(Array.isArray(v.spools))workshop.spools=v.spools.filter(x=>x&&typeof x.id==="string"&&typeof x.name==="string"&&Number.isFinite(x.g)&&x.g>=0).slice(0,40);
      if(v.cost&&typeof v.cost==="object")workshop.cost={...workshop.cost,...v.cost};
      if(v.maintenance&&typeof v.maintenance==="object")workshop.maintenance={...workshop.maintenance,...v.maintenance};
    }
  }catch(_){}
  updatePresetLabels();if(typeof refreshFilament==="function")refreshFilament();
}
function message(txt,error=false){$("workshopMessage").textContent=W.nativeText(txt);$("workshopMessage").className=error?"error":"";}
function save(next,txt=W.t("Guardado en la tablet.")){
  if(native&&mode!=="demo"&&config.serial){
    try{const error=native.saveWorkshop(JSON.stringify(next));if(error){message(error,true);return false;}}catch(_){message(W.t("No se pudieron guardar los datos."),true);return false;}
  }else if(native){message(W.t("Sal de la demostración y configura la impresora para guardar."),true);return false;}
  workshop=next;if(typeof refreshFilament==="function")refreshFilament();message(native?txt:W.t("Vista previa · cambios solo durante esta sesión."));updatePresetLabels();return true;
}
function currentHistory(){
  if(!native||mode==="demo"||!config.serial)return [];
  try{const rows=JSON.parse(native.getJobHistory());return Array.isArray(rows)?rows.filter(x=>x&&typeof x==="object"):[];}catch(_){return [];}
}
function currentObserved(){if(!native||mode==="demo"||!config.serial)return 0;try{const n=native.observedSeconds();return Number.isFinite(n)&&n>=0?n:0;}catch(_){return 0;}}
function fillCost(){
  for(const k of ["grams","price","hours","watts","energy","pieces"])$("cost"+k[0].toUpperCase()+k.slice(1)).value=workshop.cost[k]??"";
  renderCost();
}
function readCost(){
  const o={};for(const k of ["grams","price","hours","watts","energy","pieces"]){const el=$("cost"+k[0].toUpperCase()+k.slice(1));o[k]=el.value===""||!el.checkValidity()?"":Number(el.value);}
  return o;
}
function renderCost(){
  const o=readCost(),g=o.grams,p=o.price,h=o.hours,w=o.watts,e=o.energy,n=o.pieces;
  const values=[g!==""&&p!==""?g*p/1000:null,h!==""&&w!==""&&e!==""?h*w*e/1000:null];
  const result=costs(g,p,h,w,e,n);
  for(const [id,v] of [["materialCost",values[0]],["energyCost",values[1]],["totalCost",result?.total],["pieceCost",result?.piece]])$(id).textContent=Number.isFinite(v)?money(v):"—";
}
function importCost(){
  let g=null,h=null,source="";
  if(mode==="live"&&liveRaw&&Date.now()-liveSampledAt<=15000&&["printing","pause","paused","completed"].includes(String(liveRaw.status).toLowerCase())){
    g=bounded(liveRaw,"estimatedRightWeight",0.0001,100000);
    const el=bounded(liveRaw,"printDuration",0,1e8),rem=bounded(liveRaw,"estimatedTime",0,1e8);
    if(el!==null&&String(liveRaw.status).toLowerCase()==="completed")h=el/3600;
    else if(el!==null&&rem!==null)h=(el+rem)/3600;
    source=W.t("lectura actual");
  }else{
    const row=currentHistory().find(x=>x.outcome==="completed");
    if(row){g=Number.isFinite(row.estimatedGrams)&&row.estimatedGrams>0?row.estimatedGrams:null;h=Number.isFinite(row.elapsed)&&row.elapsed>=0?row.elapsed/3600:null;source=W.t("última impresión finalizada");}
  }
  if(g===null&&h===null){message(W.t("No hay datos suficientes. Introduce los valores del laminador."),true);return;}
  if(g!==null)$("costGrams").value=Number(g.toFixed(2));
  if(h!==null)$("costHours").value=Number(h.toFixed(3));
  renderCost();message(W.t("Datos de ")+source+W.t(". Revisa y corrige la estimación antes de guardar."));
}
function resetSpoolForm(){
  editingSpool=null;$("spoolForm").reset();$("spoolGrams").value=1000;$("saveSpool").textContent=W.t("Añadir bobina");$("cancelSpool").hidden=true;
}
function editSpool(item){
  editingSpool=item.id;$("spoolName").value=item.name;$("spoolMaterial").value=item.material;$("spoolGrams").value=item.g;$("spoolPrice").value=item.price;$("spoolSlot").value=item.slot;$("saveSpool").textContent=W.t("Guardar bobina");$("cancelSpool").hidden=false;$("spoolName").focus();
}
function consumeSpool(item){
  const raw=prompt(W.t("Gramos utilizados de ")+item.name+W.t(" (restan ")+num(item.g)+" g):","");
  if(raw===null)return;
  const g=Number(raw.trim().replace(",","."));
  if(!raw.trim()||!Number.isFinite(g)||g<=0||g>item.g){message(W.t("Introduce una cantidad positiva que no supere el stock."),true);return;}
  const next={...workshop,spools:workshop.spools.map(x=>x.id===item.id?{...x,g:Number((x.g-g).toFixed(3))}:x)};
  if(save(next,W.t("Consumo registrado."))){resetSpoolForm();renderSpools();}
}
function renderSpools(){
  const list=$("spoolRows");list.replaceChildren();$("spoolCount").textContent=workshop.spools.length+W.t(" bobinas");
  if(!workshop.spools.length){const p=document.createElement("p");p.className="privacy";p.textContent=W.t("Aún no has añadido ninguna bobina.");list.append(p);}
  for(const x of workshop.spools){
    const row=document.createElement("div"),main=document.createElement("div"),title=document.createElement("strong"),sub=document.createElement("small"),actions=document.createElement("div");
    row.className="spool-row";actions.className="spool-actions";title.textContent=x.name;
    sub.textContent=W.t(x.material)+" · "+(x.slot?"IFS "+x.slot:W.t("Reserva"))+" · "+num(x.g)+" g · "+money(x.price)+"/kg"+(x.g<100?W.t(" · stock bajo"):"");
    main.append(title,sub);
    for(const [label,fn] of [[W.t("Usar gramos"),()=>consumeSpool(x)],[W.t("Editar"),()=>editSpool(x)],[W.t("Eliminar"),()=>{if(confirm(W.t("¿Eliminar ")+x.name+W.t(" del inventario?"))&&save({...workshop,spools:workshop.spools.filter(y=>y.id!==x.id)})){resetSpoolForm();renderSpools();}}]]){
      const b=document.createElement("button");b.type="button";b.className="quiet";b.textContent=label;b.addEventListener("click",fn);actions.append(b);
    }
    row.append(main,actions);list.append(row);
  }
}
function stats(items){
  const done=items.filter(x=>x.outcome==="completed"),known=done.filter(x=>Number.isFinite(x.estimatedGrams)&&x.estimatedGrams>0);
  return {done:done.length,canceled:items.filter(x=>x.outcome==="canceled").length,unknown:items.filter(x=>!["completed","canceled"].includes(x.outcome)).length,seconds:items.reduce((a,x)=>a+(Number.isFinite(x.elapsed)&&x.elapsed>=0?x.elapsed:0),0),grams:known.reduce((a,x)=>a+x.estimatedGrams,0),coverage:known.length};
}
function renderStats(){
  const s=stats(currentHistory());$("wsDone").textContent=s.done;$("wsCanceled").textContent=s.canceled;$("wsUnknown").textContent=s.unknown;$("wsHours").textContent=num(s.seconds/3600)+" h";$("wsGrams").textContent=s.coverage?num(s.grams/1000,3)+" kg":"—";$("wsCoverage").textContent=s.coverage+" / "+s.done;
}
function maintenanceHours(m,seconds){return Math.max(0,Number(m.prior)||0)+Math.max(0,seconds-(Number(m.base)||0))/3600;}
function renderMaintenance(fill=false){
  const m=workshop.maintenance,h=maintenanceHours(m,currentObserved()),limit=Number(m.limit)||1000,left=Math.max(0,limit-h);
  $("maintHours").textContent=num(h)+" h";$("maintLeft").textContent=num(left)+" h";$("maintBar").style.width=Math.min(100,h/limit*100)+"%";
  $("maintStatus").textContent=left===0?W.t("Mantenimiento pendiente"):W.t("Dentro del intervalo configurado");$("maintStatus").className="control-status "+(left===0?"pending":"success");
  $("maintDate").textContent=m.done?W.t("Último mantenimiento marcado: ")+new Date(m.done).toLocaleString(W.locale()):W.t("No se ha marcado un mantenimiento en el panel.");
  if(fill){$("maintLimit").value=limit;$("maintPrior").value=m.prior;}
}
function renderProfiles(){
  const list=$("profileRows");list.replaceChildren();
  for(const [k,l] of Object.entries(profileLimits)){
    const row=document.createElement("div"),name=document.createElement("strong");row.className="profile-row";name.textContent=k;row.append(name);
    for(const [part,caption,min,max] of [["n",W.t("Extrusor (°C)"),l[0],l[1]],["b",W.t("Cama (°C)"),0,l[2]]]){
      const label=document.createElement("label"),input=document.createElement("input");label.textContent=caption;input.id="profile"+k+part;input.type="number";input.min=min;input.max=max;input.step=1;input.required=true;input.value=activeProfile(k)[part];label.append(input);row.append(label);
    }list.append(row);
  }
}
function cameraAllowed(){return !!(native&&mode==="live"&&config.serial&&typeof native.requestCamera==="function"&&visible&&$("workshop").open&&activeTab==="camera");}
function stopCamera(){
  cameraOn=false;cameraPending=false;cameraFailures=0;cameraId++;clearTimeout(cameraTimer);
  try{if(native&&typeof native.stopCamera==="function")native.stopCamera();}catch(_){}
  $("toggleCamera").textContent=W.t("Activar vista");$("cameraImage").hidden=true;$("cameraImage").removeAttribute("src");$("cameraStatus").hidden=false;$("cameraStatus").textContent=W.t("Vista detenida.");
}
function cameraTick(){
  if(!cameraOn||!cameraAllowed()){stopCamera();return;}
  if(cameraPending)return;
  const id=++cameraId;
  try{cameraPending=native.requestCamera(id);}catch(_){cameraPending=false;}
  if(!cameraPending){cameraTimer=setTimeout(cameraTick,2000);return;}
  cameraTimer=setTimeout(()=>{if(cameraOn&&cameraId===id){cameraPending=false;cameraFailures++;$("cameraImage").hidden=true;$("cameraStatus").hidden=false;$("cameraStatus").textContent=W.t("Sin respuesta de cámara. Reintentando…");cameraTimer=setTimeout(cameraTick,Math.min(30000,5000*cameraFailures));}},12000);
}
if(typeof window!=="undefined")window.cameraResult=(id,data,error)=>{
  if(id!==cameraId||!cameraOn||!cameraAllowed())return;
  clearTimeout(cameraTimer);cameraPending=false;
  if(error||typeof data!=="string"||!data.startsWith("data:image/jpeg;base64,")){cameraFailures++;$("cameraImage").hidden=true;$("cameraStatus").hidden=false;$("cameraStatus").textContent=W.nativeText(error)||W.t("Imagen no disponible.");}
  else{cameraFailures=0;$("cameraImage").src=data;$("cameraImage").hidden=false;$("cameraStatus").hidden=true;}
  cameraTimer=setTimeout(cameraTick,cameraFailures?Math.min(30000,5000*cameraFailures):2500);
};
function workshopVisibility(on){if(!on&&cameraOn)stopCamera();if(on&&$("workshop").open&&activeTab==="maintenance")renderMaintenance();}
function selectTab(tab){
  if(activeTab==="camera"&&tab!=="camera")stopCamera();activeTab=tab;message("");
  for(const b of document.querySelectorAll("[data-tab]")){b.classList.toggle("active",b.dataset.tab===tab);b.setAttribute("aria-pressed",String(b.dataset.tab===tab));}
  for(const p of document.querySelectorAll("[data-pane]"))p.hidden=p.dataset.pane!==tab;
  if(tab==="check"&&typeof renderFilamentCheck==="function")renderFilamentCheck();
  if(tab==="stats")renderStats();
  if(tab==="maintenance")renderMaintenance(true);
  if(tab==="camera"){$("toggleCamera").disabled=!cameraAllowed();$("openStream").disabled=!cameraAllowed();}
}
function initWorkshop(){
  loadWorkshop();
  $("workshopButton").addEventListener("click",()=>{
    if(native&&mode!=="demo")loadWorkshop();fillCost();resetSpoolForm();renderSpools();renderProfiles();
    $("workshopNote").textContent=native&&mode!=="demo"&&config.serial?W.t("Datos guardados localmente en la tablet"):W.t("Vista de herramientas · configura la impresora para guardar");
    $("workshop").showModal();selectTab(activeTab);
  });
  $("closeWorkshop").addEventListener("click",()=>$("workshop").close());$("workshop").addEventListener("close",()=>{if(cameraOn)stopCamera();});
  for(const b of document.querySelectorAll("[data-tab]"))b.addEventListener("click",()=>selectTab(b.dataset.tab));
  $("costForm").addEventListener("input",renderCost);$("costForm").addEventListener("submit",e=>{e.preventDefault();save({...workshop,cost:readCost()});});
  $("importCost").addEventListener("click",importCost);
  $("cancelSpool").addEventListener("click",resetSpoolForm);
  $("spoolForm").addEventListener("submit",e=>{
    e.preventDefault();const name=$("spoolName").value.trim(),slot=Number($("spoolSlot").value);
    if(!name){message(W.t("Introduce un nombre."),true);return;}
    if(!editingSpool&&workshop.spools.length>=40){message(W.t("Máximo 40 bobinas."),true);return;}
    if(slot&&workshop.spools.some(x=>x.slot===slot&&x.id!==editingSpool)){message(W.t("Esa ranura ya está asignada. Edita antes la bobina anterior."),true);return;}
    const item={id:editingSpool||Date.now().toString(36)+Math.random().toString(36).slice(2,8),name,material:$("spoolMaterial").value,g:Number($("spoolGrams").value),price:Number($("spoolPrice").value),slot};
    const spools=editingSpool?workshop.spools.map(x=>x.id===editingSpool?item:x):[...workshop.spools,item];
    if(save({...workshop,spools})){resetSpoolForm();renderSpools();}
  });
  $("refreshStats").addEventListener("click",renderStats);
  $("maintForm").addEventListener("submit",e=>{e.preventDefault();const maintenance={...workshop.maintenance,limit:Number($("maintLimit").value),prior:Number($("maintPrior").value)};if(save({...workshop,maintenance}))renderMaintenance();});
  $("maintenanceDone").addEventListener("click",()=>{if(mode==="live"&&liveRaw&&["printing","pause","paused","pausing","canceling"].includes(String(liveRaw.status).toLowerCase())){message(W.t("Espera a que termine la impresión antes de reiniciar el contador."),true);return;}if(!confirm(W.t("¿Has realizado el mantenimiento? Se reiniciará el contador de horas desde ahora.")))return;const maintenance={...workshop.maintenance,base:currentObserved(),prior:0,done:new Date().toISOString()};if(save({...workshop,maintenance},W.t("Mantenimiento registrado.")))renderMaintenance(true);});
  $("profilesForm").addEventListener("submit",e=>{e.preventDefault();const profiles={};for(const k of Object.keys(profileLimits))profiles[k]={n:Number($("profile"+k+"n").value),b:Number($("profile"+k+"b").value)};save({...workshop,profiles});});
  $("resetProfiles").addEventListener("click",()=>{if(confirm(W.t("¿Restaurar las temperaturas iniciales?"))&&save({...workshop,profiles:initialProfiles()}))renderProfiles();});
  $("toggleCamera").addEventListener("click",()=>{if(cameraOn){stopCamera();return;}if(!cameraAllowed())return;cameraOn=true;$("toggleCamera").textContent=W.t("Detener vista");$("cameraStatus").textContent=W.t("Buscando cámara…");cameraTick();});
  $("openStream").addEventListener("click",()=>{if(cameraAllowed()&&confirm(W.t("¿Abrir el vídeo local en el navegador?"))){stopCamera();native.openCamera();}});
}
if(typeof window!=="undefined")document.addEventListener("DOMContentLoaded",initWorkshop);
if(typeof module!=="undefined")module.exports={costs,stats,maintenanceHours};
