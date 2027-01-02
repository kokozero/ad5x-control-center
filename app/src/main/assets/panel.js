// SPDX-License-Identifier: GPL-3.0-only
"use strict";
const L=typeof I18n!=="undefined"?I18n:require("./i18n.js");
const $=id=>document.getElementById(id);
const native=typeof NativePanel!=="undefined"?NativePanel:null;
const statusNames={ready:"Preparada",printing:"Imprimiendo",heating:"Calentando",busy:"Ocupada",pausing:"Pausando",pause:"En pausa",paused:"En pausa",canceling:"Cancelando",cancel:"Cancelada",completed:"Completada",error:"Error",calibrate_doing:"Calibrando",downloading:"Recibiendo archivo",sending:"Enviando datos",unzipping:"Extrayendo archivo"};
const jobStates=new Set(["printing","heating","pausing","pause","paused","canceling","cancel","completed","error","busy"]);
const WINDOW_MS=15*60*1000;
let config={},mode="none",visible=true,timer=null,monitorRunning=false,monitorEnabled=true,history=[],last=null,demoTick=0,staleAt=0,liveRaw=null,liveSampledAt=0,controlBusy=false,controlMessage="",controlLevel="",localControlError="",localControlUntil=0,historySignature="";

function numeric(o,k){
  if(!o || !(k in o) || o[k]===null || o[k]==="" || typeof o[k]==="boolean") return null;
  const n=Number(o[k]); return Number.isFinite(n)?n:null;
}
function bounded(o,k,min,max){const n=numeric(o,k);return n!==null&&n>=min&&n<=max?n:null}
function temp(o,k){return bounded(o,k,0,500)}
function formatTemp(n){return n===null?"—":Math.round(n)+" °C"}
function fmtDuration(value){
  if(value===null||value<0||!Number.isFinite(value))return "—";
  const n=Math.floor(value);return n>=3600?Math.floor(n/3600)+" h "+String(Math.floor(n%3600/60)).padStart(2,"0")+" min":Math.floor(n/60)+" min "+String(n%60).padStart(2,"0")+" s";
}
function slotModels(info){
  const list=info&&Array.isArray(info.slotInfos)?info.slotInfos.filter(x=>x&&typeof x==="object"):[];
  const zeroBased=list.some(x=>numeric(x,"slotId")===0);
  return Array.from({length:4},(_,i)=>{
    const slot=list.find(x=>numeric(x,"slotId")===i+(zeroBased?0:1));
    if(!slot)return {name:"—",state:L.t("Sin datos"),color:null,empty:false};
    const present=slot.hasFilament;
    const known=present===true||present===false||present===1||present===0||present==="true"||present==="false";
    const filled=present===true||present===1||present==="true";
    const c=typeof slot.materialColor==="string"&&/^#[a-fA-F0-9]{6}$/.test(slot.materialColor)?slot.materialColor:null;
    return {name:known&&!filled?"—":(typeof slot.materialName==="string"&&slot.materialName.trim()?slot.materialName:"—"),state:known?(filled?L.t("Cargado"):L.t("Vacío")):L.t("No informado"),color:known&&!filled?null:c,empty:known&&!filled};
  });
}
/* The printer reports its own model ("Creator 5 Pro", "AD5X"…): name the dashboard after it. */
function printerModel(o){
  if(typeof o.model!=="string")return "";
  return o.model.replace(/^\s*flash\s*forge\s*/i,"").replace(/[^\p{L}\p{N} .+-]/gu,"").replace(/\s+/g," ").trim().slice(0,28);
}
function renderModel(model){
  const name=model||"AD5X";
  if($("printerModelName")&&$("printerModelName").textContent!==name)$("printerModelName").textContent=name;
}
/* Multi-toolhead printers (Flashforge Creator 5 Pro): rightTemp mirrors toolhead 1, so read every head from
   nozzleTemps/nozzleTargetTemps and mark the one feeding the job (matlStationInfo.currentSlot, 1-based). */
function multiToolhead(o){
  return !!o&&(numeric(o,"nozzleCnt")>1||(Array.isArray(o.nozzleTemps)&&o.nozzleTemps.length>1)||/creator\s*5\s*pro/i.test(printerModel(o)));
}
/* Keep in step with ControlPolicy.controllable: commands are only verified on the AD5X (pid 0x26). */
function controllable(o){
  if(!o||multiToolhead(o))return false;
  const pid=o.pid===null||o.pid===undefined?"":String(o.pid).trim();
  if(pid)return typeof o.pid==="number"?o.pid===38:/^(0x)?0*26$/i.test(pid);
  const model=typeof o.model==="string"?o.model.trim():"";
  if(model)return /^(flash\s*forge\s*)?(ad5x|adventurer\s*5x)$/i.test(model);
  return !!o.matlStationInfo&&typeof o.matlStationInfo==="object"&&!Array.isArray(o.matlStationInfo);
}
function toolheads(o){
  const count=bounded(o,"nozzleCnt",2,8);
  if(count===null||!Number.isInteger(count)||!Array.isArray(o.nozzleTemps))return null;
  const targets=Array.isArray(o.nozzleTargetTemps)?o.nozzleTargetTemps:[];
  const current=o.matlStationInfo&&typeof o.matlStationInfo==="object"?bounded(o.matlStationInfo,"currentSlot",1,count):null;
  return Array.from({length:Math.min(count,o.nozzleTemps.length)},(_,i)=>({id:i+1,t:temp(o.nozzleTemps,i),target:temp(targets,i),active:current===i+1}));
}
function normalize(o){
  const state=typeof o.status==="string"?o.status.toLowerCase():"";
  const named=typeof o.printFileName==="string"&&o.printFileName.trim()!=="";
  const job=jobStates.has(state)&&(named||["printing","pause","paused","pausing","canceling","completed","cancel"].includes(state));
  const progress=job?bounded(o,"printProgress",0,1):null;
  const x={state,job,progress,filename:job?(named?o.printFileName:L.t("Archivo no informado")):L.t("Sin impresión activa"),
    remaining:job&&state!=="completed"&&state!=="cancel"?bounded(o,"estimatedTime",0,1e8):null,
    elapsed:job?bounded(o,"printDuration",0,1e8):null,
    layer:job?bounded(o,"printLayer",0,1e7):null,layers:job?bounded(o,"targetPrintLayer",1,1e7):null,
    nozzle:temp(o,"rightTemp"),nozzleTarget:temp(o,"rightTargetTemp"),bed:temp(o,"platTemp"),bedTarget:temp(o,"platTargetTemp"),
    speed:bounded(o,"printSpeedAdjust",0,500),fan:bounded(o,"coolingFanSpeed",0,100),
    error:typeof o.errorCode==="string"?o.errorCode.trim():"",firmware:typeof o.firmwareVersion==="string"?o.firmwareVersion:"",slots:slotModels(o.matlStationInfo)};
  x.model=printerModel(o);
  x.heads=toolheads(o);
  const head=x.heads&&x.heads.find(h=>h.active);
  if(head){x.nozzle=head.t;x.nozzleTarget=head.target;}
  else if(multiToolhead(o)){x.nozzle=null;x.nozzleTarget=null;}
  x.activeHead=head?head.id:null;
  return x;
}
function renderHeads(x){
  const box=$("heads"),active=$("nozzleHead");
  if(!box||!active)return;
  active.textContent=x.activeHead?" T"+x.activeHead:"";
  if(!x.heads){box.hidden=true;box.textContent="";return;}
  box.hidden=false;box.textContent="";
  for(const h of x.heads){
    const chip=document.createElement("span");
    chip.className="head"+(h.active?" active":"")+(h.target>0?" hot":"");
    chip.textContent="T"+h.id+" "+(h.t===null?"—":Math.round(h.t)+"°")+(h.target>0?" → "+Math.round(h.target)+"°":"");
    box.appendChild(chip);
  }
}
function setConnection(kind,text,message,level=""){
  $("connection").className="connection "+kind;
  $("connectionText").textContent=text;
  $("banner").textContent=message;
  $("banner").className="banner "+level;
}
function renderEmpty(){
  liveRaw=null;liveSampledAt=0;refreshControls();
  for(const id of ["remaining","elapsed","layer","speed","nozzle","nozzleTarget","bed","bedTarget"])$(id).textContent="—";
  renderModel("");renderHeads({heads:null,activeHead:null});
  $("fileName").textContent=L.t("Sin datos");
  $("jobState").textContent="—";$("jobState").className="state";
  $("progress").textContent="—";$("bar").style.width="0%";$("track").removeAttribute("aria-valuenow");
  $("fan").textContent=L.t("Ventilador —");$("firmware").textContent=L.t("Firmware ")+"—";
  $("updated").textContent=L.t("Sin lecturas recibidas");
  renderSlots(slotModels(null));
  drawChart();if(typeof refreshInstruments==="function")refreshInstruments(null,null,0);
}
function renderSlots(slots){
  Array.from($("slots").children).forEach((el,i)=>{
    const s=slots[i];el.className="slot"+(s.empty?" empty":"");
    const spool=el.querySelector(".spool");spool.style.setProperty("--filament",s.color||"#687984");
    el.querySelector("span").textContent=s.name;el.querySelector("small").textContent=s.state;
  });
}
function addPoint(x){
  const now=Date.now();
  history.push({t:now,n:x.nozzle,b:x.bed});
  history=history.filter(p=>now-p.t<=WINDOW_MS).slice(-400);
}
function display(raw,sampledAt=Date.now()){
  const x=normalize(raw);last=x;staleAt=sampledAt;
  const statusText=L.t(statusNames[x.state]||x.state||"Desconocido");
  const state=$("jobState");state.textContent=statusText;state.className="state"+(x.state==="printing"||x.state==="completed"?" good":x.state==="error"?" bad":"");
  $("fileName").textContent=x.filename;
  $("progress").textContent=x.progress===null?"—":Math.round(x.progress*100)+" %";
  $("bar").style.width=(x.progress===null?0:x.progress*100)+"%";
  if(x.progress===null)$("track").removeAttribute("aria-valuenow");else $("track").setAttribute("aria-valuenow",String(Math.round(x.progress*100)));
  $("remaining").textContent=fmtDuration(x.remaining);$("elapsed").textContent=fmtDuration(x.elapsed);
  $("layer").textContent=x.layer===null||x.layers===null?"—":Math.round(x.layer)+" / "+Math.round(x.layers);
  $("speed").textContent=x.speed===null?"—":Math.round(x.speed)+" %";
  renderModel(mode==="demo"?"":x.model);renderHeads(x);
  $("nozzle").textContent=formatTemp(x.nozzle);$("nozzleTarget").textContent=formatTemp(x.nozzleTarget);
  $("bed").textContent=formatTemp(x.bed);$("bedTarget").textContent=formatTemp(x.bedTarget);
  $("fan").textContent=L.t("Ventilador ")+(x.fan===null?"—":Math.round(x.fan)+" %");
  $("firmware").textContent=L.t("Firmware ")+(mode==="demo"?L.t("simulado"):x.firmware||"—");
  $("updated").textContent=(mode==="demo"?L.t("Simulación"):L.t("Última lectura"))+" · "+new Date(staleAt).toLocaleTimeString(L.locale());
  renderSlots(x.slots);if(mode==="demo")addPoint(x);drawChart();
  if(mode==="demo")setConnection("demo",L.t("Simulación"),L.t("Demostración: datos ficticios. El monitor real sigue separado y no usa estos datos."),"warning");
  else if(x.state==="error"||(x.error&&!["0","0000","E0000"].includes(x.error)))setConnection("online",L.t("Conectada"),L.t("Aviso de la impresora: ")+(x.error||L.t("estado de error"))+L.t(". Consulta su pantalla."),"error");
  else setConnection("online",L.t("Conectada"),L.t("Monitorización local · activa en segundo plano"));
  if(typeof refreshInstruments==="function")refreshInstruments(raw,x,sampledAt);
}
function drawChart(){
  const c=$("chart");const rect=c.getBoundingClientRect();const w=rect.width,h=rect.height;
  if(w<1||h<1)return;
  const ratio=Math.min(window.devicePixelRatio||1,2);c.width=Math.round(w*ratio);c.height=Math.round(h*ratio);
  const g=c.getContext("2d");g.scale(ratio,ratio);
  const l=41,r=8,top=10,bottom=22,plotW=Math.max(1,w-l-r),plotH=Math.max(1,h-top-bottom);
  const now=Date.now(),start=now-WINDOW_MS;
  const points=history.filter(p=>p.t>=start&&p.t<=now);
  let ymax=300;for(const p of points){for(const v of [p.n,p.b])if(v!==null&&v>ymax)ymax=Math.ceil(v/100)*100;}
  g.font="10px system-ui";g.textBaseline="middle";g.strokeStyle="#344854";g.fillStyle="#a2b3bf";g.lineWidth=1;
  for(let i=0;i<=3;i++){
    const y=top+plotH*(1-i/3);g.beginPath();g.moveTo(l,y);g.lineTo(w-r,y);g.stroke();g.textAlign="right";g.fillText(Math.round(ymax*i/3)+"°",l-5,y);
  }
  g.textAlign="left";g.fillText("−15 min",l,h-8);g.textAlign="center";g.fillText(L.t("−7,5 min"),l+plotW/2,h-8);g.textAlign="right";g.fillText(L.t("Ahora"),w-r,h-8);
  const xx=p=>l+(p.t-start)/WINDOW_MS*plotW,yy=v=>top+plotH*(1-v/ymax);
  for(const [key,color] of [["n","#ffc37f"],["b","#85c9ff"]]){
    g.strokeStyle=color;g.fillStyle=color;g.lineWidth=2;let prev=null;
    for(const p of points){
      if(p[key]===null){prev=null;continue;}
      if(prev&&p.t-prev.t<20000){g.beginPath();g.moveTo(xx(prev),yy(prev[key]));g.lineTo(xx(p),yy(p[key]));g.stroke();}
      prev=p;
    }
    const p=points[points.length-1];if(p&&p[key]!==null){g.beginPath();g.arc(xx(p),yy(p[key]),2.8,0,Math.PI*2);g.fill();}
  }
  const n=points.filter(p=>p.n!==null||p.b!==null).length;
  $("graphNote").textContent=n?n+L.t(" lecturas en los últimos 15 min"):L.t("Esperando las primeras lecturas");
}
function stop(){if(timer!==null){clearTimeout(timer);timer=null;}}
function resetData(){history=[];last=null;staleAt=0;controlBusy=false;controlMessage="";controlLevel="";localControlError="";localControlUntil=0;renderEmpty();}
function schedule(ms){
  if(timer!==null)clearTimeout(timer);
  if(!visible||mode==="none")return;
  timer=setTimeout(()=>{timer=null;poll();},ms);
}
function makeDemo(t){
  return {status:"printing",printFileName:"Soporte_tablet.3mf",printProgress:Math.min(.97,.68+t*.0006),estimatedTime:Math.max(60,5040-t*3),printDuration:2700+t*3,printLayer:Math.min(190,Math.floor(128+t*.1)),targetPrintLayer:190,rightTemp:220+2*Math.sin(t/3),rightTargetTemp:220,platTemp:60+.75*Math.sin(t/5),platTargetTemp:60,coolingFanSpeed:100,printSpeedAdjust:100,matlStationInfo:{slotInfos:[{slotId:1,hasFilament:true,materialName:"PLA",materialColor:"#eeeeee"},{slotId:2,hasFilament:true,materialName:"PLA",materialColor:"#e96061"},{slotId:3,hasFilament:true,materialName:"PETG",materialColor:"#508fdf"},{slotId:4,hasFilament:false}]}};
}
// The native service owns sampling and the rolling history. WebView polls only
// the in-memory snapshot; it never creates or duplicates real graph samples.
function cleanHistory(points,now=Date.now()){
  if(!Array.isArray(points))return [];
  const value=v=>typeof v==="number"&&Number.isFinite(v)&&v>=0&&v<=500?v:null;
  return points.filter(p=>p&&typeof p.t==="number"&&Number.isFinite(p.t)&&p.t>=now-WINDOW_MS&&p.t<=now)
    .map(p=>({t:p.t,n:value(p.n),b:value(p.b)})).sort((a,b)=>a.t-b.t).slice(-400);
}
function freshSnapshot(s,now=Date.now()){
  return !!(s&&s.running&&s.latest&&typeof s.latest==="object"&&Number.isFinite(s.sampledAt)&&s.sampledAt>0&&s.sampledAt<=now&&now-s.sampledAt<=15000);
}
let editingPrinter="",fleetSignature="",fleetRowsSignature="";
function fleetText(es,en){const translated=L.t(es);return L.get()!=="es"&&translated===es?en:translated;}
function renderFleet(){
  if(!native||!$("fleet")||typeof native.getPrinters!=="function")return;
  $("fleet").hidden=false;
  $("printerSelectLabel").textContent=fleetText("Impresora","Printer");
  $("printerNameLabel").textContent=fleetText("Nombre de la impresora","Printer name");
  $("addPrinter").textContent="+ "+fleetText("Añadir impresora","Add printer");
  let printers=[];try{printers=JSON.parse(native.getPrinters());}catch(_){}
  if(!Array.isArray(printers))return;
  const select=$("printerSelect"),selection=config.serial||"";
  const sig=JSON.stringify(printers.map(p=>[p.serial,p.name]))+selection+L.get();
  if(sig!==fleetSignature){
    fleetSignature=sig;select.replaceChildren();
    for(const p of printers){const opt=document.createElement("option");opt.value=p.serial;opt.textContent=p.name;select.append(opt);}
    select.value=selection;select.disabled=!printers.length;
  }
  const rows=$("fleetRows");
  const rowSig=JSON.stringify(printers.map(p=>{const s=p.state||{},d=freshSnapshot(s)?normalize(s.latest):null;return [p.serial,p.name,p.ip,s.enabled,s.error,d&&d.state,d&&d.progress,d&&Math.round(d.nozzle),d&&Math.round(d.bed)];}))+selection+L.get();
  if(rowSig===fleetRowsSignature)return;fleetRowsSignature=rowSig;rows.replaceChildren();
  for(const p of printers){
    const s=p.state||{},fresh=freshSnapshot(s),d=fresh?normalize(s.latest):null;
    const card=document.createElement("button"),title=document.createElement("strong"),status=document.createElement("small");
    card.type="button";card.className="fleet-card"+(p.serial===selection?" selected":"");card.setAttribute("aria-pressed",String(p.serial===selection));
    title.textContent=p.name;
    status.textContent=d?L.t(statusNames[d.state]||d.state||"Desconocido"):s.enabled===false?L.t("Monitor detenido"):s.error?L.t("Sin conexión"):L.t("Conectando");
    card.append(title,status);
    if(d){
      const detail=document.createElement("small");detail.textContent=(d.progress===null?"":Math.round(d.progress*100)+" % · ")+formatTemp(d.nozzle)+" / "+formatTemp(d.bed);card.append(detail);
      if(d.progress!==null){const bar=document.createElement("progress");bar.max=100;bar.value=d.progress*100;card.append(bar);}
    }
    card.addEventListener("click",()=>choosePrinter(p.serial));rows.append(card);
  }
}
function reloadPrinter(){
  if(typeof stopCamera==="function")stopCamera();
  for(const id of ["controls","jobHistory","workshop"])if($(id).open)$(id).close();
  try{config=JSON.parse(native.getConfig());}catch(_){config={};}
  historySignature="";fleetSignature="";fleetRowsSignature="";
  if(typeof resetFilamentCheck==="function")resetFilamentCheck();
  if(typeof loadWorkshop==="function")loadWorkshop();
  if(config.serial)live();else goNone();
  renderFleet();
}
function choosePrinter(sn){
  if(!native||!sn)return;
  if(native.selectPrinter(sn))reloadPrinter();
}
function poll(){
  if(!visible||mode==="none")return;
  renderFleet();
  if(mode==="demo"){display(makeDemo(demoTick++));refreshControls();schedule(3000);return;}
  try{applySnapshot(JSON.parse(native.getSnapshot(config.serial||"")));}
  catch(_){showError(L.t("No se pudo leer el estado del monitor."));}
  if(typeof settleWorkshop==="function")settleWorkshop();
  if($("jobHistory").open)renderHistory();
  schedule(1500);
}
function applySnapshot(s){
  if(!s||typeof s!=="object")throw new Error(L.t("Respuesta vacía"));
  history=cleanHistory(s.history);
  staleAt=Number.isFinite(s.lastGoodAt)?s.lastGoodAt:0;
  monitorRunning=s.running===true;monitorEnabled=s.enabled!==false;
  controlBusy=s.controlBusy===true;controlMessage=typeof s.controlMessage==="string"?s.controlMessage:"";controlLevel=typeof s.controlLevel==="string"?s.controlLevel:"";
  if(localControlError&&Date.now()<localControlUntil&&!controlBusy){controlMessage=localControlError;controlLevel="error";}
  $("monitorButton").hidden=false;
  $("monitorButton").textContent=s.enabled!==false?fleetText("Detener todos","Stop all"):fleetText("Iniciar todos","Start all");
  if(freshSnapshot(s)){liveRaw=s.latest;liveSampledAt=s.sampledAt;display(s.latest,s.sampledAt);refreshControls();return;}
  last=null;renderEmpty();
  if(staleAt>0)$("updated").textContent=L.t("Última lectura · ")+new Date(staleAt).toLocaleTimeString(L.locale());
  if(s.error){showError(s.error,monitorRunning);return;}
  if(s.enabled===false){
    setConnection("",L.t("Monitor detenido"),L.t("Monitor detenido. Pulsa Iniciar monitor para volver a registrar temperaturas."),"warning");
  }else if(monitorRunning){
    setConnection("",L.t("Conectando"),L.t("Esperando una lectura reciente de la impresora…"));
  }else{
    setConnection("",L.t("Monitor inactivo"),L.t("Inicia el monitor para registrar temperaturas también en segundo plano."),"warning");
  }
}
function showError(msg,retrying=false){
  last=null;renderEmpty();
  if(staleAt>0)$("updated").textContent=L.t("Última lectura · ")+new Date(staleAt).toLocaleTimeString(L.locale());
  setConnection("offline",L.t("Sin conexión"),L.nativeText(msg)+(retrying?L.t(" Reintentando…"):""),"error");
}
function live(){
  stop();resetData();mode="live";$("monitorButton").hidden=false;$("demoButton").textContent=L.t("Demostración");poll();
}
function startDemo(){
  stop();resetData();mode="demo";$("monitorButton").hidden=true;demoTick=0;
  const now=Date.now();
  for(let i=40;i>=1;i--){const t=40-i;history.push({t:now-i*12000,n:220+2*Math.sin(t/3),b:60+.75*Math.sin(t/5)});}
  $("demoButton").textContent=native?L.t("Salir de demo"):L.t("Reiniciar demo");poll();
}
function goNone(){
  stop();mode="none";resetData();$("monitorButton").hidden=true;$("demoButton").textContent=L.t("Demostración");
  setConnection("",L.t("Sin configurar"),L.t("Configura la conexión a tu impresora o explora la demostración."));
}
if(typeof window!=="undefined")window.panelVisibility=function(active){
  visible=!!active;if(typeof preferencesVisibility==="function")preferencesVisibility(visible);if(typeof workshopVisibility==="function")workshopVisibility(visible);if(!visible){stop();return;}
  if(mode!=="none")poll();
  if($("jobHistory").open)renderHistory();
};
function openSettings(add=false){
  if(!native)return;
  try{config=JSON.parse(native.getConfig());}catch(_){config={};}
  const fresh=add===true;editingPrinter=fresh?"":config.serial||"";
  $("settings").querySelector("h2").textContent=editingPrinter?L.t("Conectar impresora"):fleetText("Añadir impresora","Add printer");
  $("printerName").value=fresh?"":config.name||"AD5X";$("ip").value=fresh?"":config.ip||"";$("serial").value=fresh?"":config.serial||"";$("serial").readOnly=!!editingPrinter&&config.serialLocked===true;$("pin").value="";const saved=!fresh&&!!config.hasPin;$("pin").required=!saved;$("pin").placeholder=L.t(saved?"PIN guardado. Escríbelo solo para cambiarlo.":"Código de vinculación");$("forgetConfig").hidden=!editingPrinter;
  $("pin").type="password";$("showPin").textContent=L.t("Ver");$("awake").checked=config.awake!==false;$("alerts").checked=config.alerts!==false;$("vpnOnly").checked=config.vpnOnly===true;$("tabletIp").value=config.tabletIp||"";
  $("formError").textContent="";$("settings").showModal();
}
const controlLabels={PAUSE:"Pausar la impresión",RESUME:"Reanudar la impresión",CANCEL:"Cancelar la impresión",PLA:"Precalentar PLA (extrusor 210 °C y cama 50 °C)",PETG:"Precalentar PETG (extrusor 235 °C y cama 60 °C)",TPU:"Precalentar TPU (extrusor 230 °C y cama 40 °C)",COOL:"Apagar los calentadores"};
function commandAllowed(action,d,vpnOnly=config.vpnOnly===true){
  if(vpnOnly&&action!=="PAUSE")return false; // keep in step with ControlPolicy.remote
  if(!controllable(d))return false;
  const s=typeof d.status==="string"?d.status.toLowerCase():"";
  const name=typeof d.printFileName==="string"?d.printFileName.trim():"";
  const p=s==="pause"||s==="paused";
  const err=typeof d.errorCode==="string"?d.errorCode.trim():"";
  if((action==="RESUME"||["PLA","PETG","TPU","SPEED","FAN"].includes(action))&&err&&!["0","0000","E0000"].includes(err))return false;
  if(action==="SPEED"||action==="FAN")return !!name&&s==="printing";
  if(action==="PAUSE")return !!name&&s==="printing";
  if(action==="RESUME")return !!name&&p;
  if(action==="CANCEL")return !!name&&(s==="printing"||p);
  if(["PLA","PETG","TPU"].includes(action))return s==="ready";
  if(action==="COOL")return s==="ready"||(s==="heating"&&!name&&numeric(d,"printProgress")===0&&numeric(d,"printDuration")===0);
  return false;
}
function refreshControls(){
  if(typeof document==="undefined"||!$("controlsButton"))return;
  $("controlsButton").disabled=!native||mode==="none"||mode==="demo";
  const ready=!!(native&&mode==="live"&&liveRaw&&Date.now()-liveSampledAt<=15000);
  $("controlDevice").textContent=ready?((config.name||config.serial)+" · "+L.t(statusNames[String(liveRaw.status).toLowerCase()]||"Estado desconocido"))+(liveRaw.printFileName?" · "+liveRaw.printFileName:""):L.t("Sin lectura reciente · acciones bloqueadas");
  for(const btn of document.querySelectorAll("[data-command]"))btn.disabled=!ready||controlBusy||!commandAllowed(btn.dataset.command,liveRaw);
  if($("currentSpeed"))$("currentSpeed").textContent=ready&&numeric(liveRaw,"printSpeedAdjust")!==null?numeric(liveRaw,"printSpeedAdjust")+" %":"—";
  if($("currentFan"))$("currentFan").textContent=ready&&numeric(liveRaw,"coolingFanSpeed")!==null?numeric(liveRaw,"coolingFanSpeed")+" %":"—";
  if(typeof updatePresetLabels==="function")updatePresetLabels();
  const el=$("controlStatus");
  el.textContent=L.nativeText(controlMessage)||(ready&&!controllable(liveRaw)?L.t("Solo monitorización: los controles de este modelo aún no están verificados. Usa la pantalla de la impresora."):ready&&config.vpnOnly===true?L.t("Solo por VPN: desde este dispositivo solo se puede pausar. Reanuda o cancela desde casa."):ready?L.t("Selecciona una acción."):L.t("Conecta el monitor para habilitar las acciones."));
  el.className="control-status "+(["pending","success","error"].includes(controlLevel)?controlLevel:"");
}
function sendCommand(a){
  if(!native||mode!=="live"||controlBusy||!liveRaw||Date.now()-liveSampledAt>15000||!commandAllowed(a,liveRaw))return;
  const raw=liveRaw,shownAt=liveSampledAt,name=typeof raw.printFileName==="string"?raw.printFileName.trim():"",elapsed=numeric(raw,"printDuration");
  let actual=a,label=L.t(controlLabels[a]);
  if(a==="SPEED"||a==="FAN"){
    const input=$(a==="SPEED"?"speedInput":"fanInput"),v=Number(input.value);
    if(!input.value||!input.checkValidity()||!Number.isInteger(v)){input.reportValidity();return;}
    actual=a+":"+v;label=(a==="SPEED"?L.t("Ajustar velocidad"):L.t("Ajustar ventilador de capa"))+L.t(" a ")+v+" %";
  }else if(["PLA","PETG","TPU"].includes(a)&&typeof activeProfile==="function"){
    const p=activeProfile(a);actual=a+":"+p.n+":"+p.b;label=L.t("Precalentar ")+a+L.t(" (extrusor ")+p.n+L.t(" °C y cama ")+p.b+" °C)";
  }
  const target=config.serial||"";let prompt=(config.name||target)+" · "+label+"?";
  if(["PAUSE","RESUME","CANCEL","SPEED","FAN"].includes(a))prompt+=("\n"+L.t("Trabajo: "))+name+(a==="CANCEL"?("\n"+L.t("La impresión se perderá.")):"")+(config.vpnOnly===true?"\n"+L.t("Estás fuera de casa: tendrás que reanudarla o cancelarla allí. Tras la pausa, la impresora puede seguir caliente."):"");
  else if(a!=="COOL")prompt+=("\n"+L.t("Comprueba las temperaturas de tu filamento y permanece junto a la impresora. Apaga los calentadores cuando termines."));
  if(!confirm(prompt))return;
  try{
    const error=native.sendControl(target,actual,name,elapsed===null?-1:elapsed,shownAt);
    if(error){localControlError=controlMessage=error;localControlUntil=Date.now()+10000;controlLevel="error";refreshControls();}
    else{localControlError="";localControlUntil=0;controlBusy=true;controlMessage=L.t("Comprobando estado y enviando orden…");controlLevel="pending";refreshControls();poll();}
  }catch(_){localControlError=controlMessage=L.t("No se pudo confirmar la solicitud. Comprueba el estado de la impresora.");localControlUntil=Date.now()+10000;controlLevel="error";refreshControls();}
}
function renderHistory(){
  let items=[];
  if(native&&mode!=="demo")try{items=JSON.parse(native.getJobHistory());}catch(_){}
  if(!Array.isArray(items))items=[];
  const signature=L.get()+mode+JSON.stringify(items);if(signature===historySignature)return;historySignature=signature;
  const doc=document,container=$("historyRows");container.replaceChildren();
  $("statDone").textContent=items.filter(x=>x&&x.outcome==="completed").length;
  $("statCanceled").textContent=items.filter(x=>x&&x.outcome==="canceled").length;
  $("statUnknown").textContent=items.filter(x=>x&&x.outcome==="unknown").length;
  if(!items.length){const empty=doc.createElement("div");empty.className="history-empty";empty.textContent=mode==="demo"?L.t("El modo demostración no registra trabajos reales."):L.t("Aún no se han registrado trabajos finalizados.");container.append(empty);return;}
  for(const item of items.slice(0,200)){
    if(!item||typeof item!=="object")continue;
    const div=doc.createElement("div"),name=doc.createElement("strong"),status=doc.createElement("span"),date=doc.createElement("small"),duration=doc.createElement("small");
    div.className="history-item";name.textContent=item.name||L.t("Archivo no informado");
    const outcome=["completed","canceled"].includes(item.outcome)?item.outcome:"unknown";
    status.className="outcome "+outcome;status.textContent=outcome==="completed"?L.t("Finalizada"):outcome==="canceled"?L.t("Cancelada"):L.t("Sin confirmar");
    date.textContent=Number.isFinite(item.endedAt)?new Date(item.endedAt).toLocaleString(L.locale()):L.t("Fecha no informada");
    duration.textContent=numeric(item,"elapsed")===null?L.t("Duración —"):fmtDuration(numeric(item,"elapsed"));
    div.append(name,status,date,duration);container.append(div);
  }
}
function init(){
  $("aboutButton").addEventListener("click",()=>$("aboutDialog").showModal());
  $("closeAbout").addEventListener("click",()=>$("aboutDialog").close());
  $("settingsButton").addEventListener("click",()=>openSettings(false));
  $("addPrinter").addEventListener("click",()=>openSettings(true));$("printerSelect").addEventListener("change",()=>choosePrinter($("printerSelect").value));
  $("controlsButton").addEventListener("click",()=>{
    if(liveRaw){for(const [id,key,min,max] of [["speedInput","printSpeedAdjust",50,150],["fanInput","coolingFanSpeed",0,100]]){const n=numeric(liveRaw,key);if(n!==null&&n>=min&&n<=max)$(id).value=Math.round(n);}}
    refreshControls();$("controls").showModal();
  });
  $("closeControls").addEventListener("click",()=>$("controls").close());
  for(const btn of document.querySelectorAll("[data-command]"))btn.addEventListener("click",()=>sendCommand(btn.dataset.command));
  $("historyButton").addEventListener("click",()=>{renderHistory();$("jobHistory").showModal();});
  $("closeHistory").addEventListener("click",()=>$("jobHistory").close());
  $("monitorButton").addEventListener("click",()=>{if(mode==="live"&&native){try{native.setMonitoring(!monitorEnabled);poll();}catch(_){showError(L.t("No se pudo cambiar el estado del monitor."));}}});
  $("closeSettings").addEventListener("click",()=>$("settings").close());
  $("showPin").addEventListener("click",()=>{const p=$("pin");p.type=p.type==="password"?"text":"password";$("showPin").textContent=p.type==="password"?L.t("Ver"):L.t("Ocultar");});
  $("serial").addEventListener("change",()=>{$("serial").value=$("serial").value.trim().toUpperCase();});
  $("configForm").addEventListener("submit",e=>{
    e.preventDefault();if(!native)return;
    const ip=$("ip").value.trim(),serial=$("serial").value.trim(),pin=$("pin").value.trim(),awake=$("awake").checked,alerts=$("alerts").checked;
    let err;try{err=native.saveConfig(editingPrinter,$("printerName").value.trim(),ip,serial,pin,awake,alerts,$("vpnOnly").checked,$("tabletIp").value.trim());}catch(_){err=L.t("No se pudo guardar la configuración.");}
    if(err){$("formError").textContent=L.nativeText(err);return;}
     $("pin").value="";$("settings").close();reloadPrinter();
  });
  $("forgetConfig").addEventListener("click",()=>{if(!native||!editingPrinter)return;if(!confirm(fleetText("¿Eliminar esta impresora? ","Remove this printer? ")+$("printerName").value))return;if(!native.forgetConfig(editingPrinter))return;$("pin").value="";$("settings").close();reloadPrinter();});
  $("demoButton").addEventListener("click",()=>{if(mode==="demo"&&native){if(config.serial)live();else goNone();}else startDemo();});
  window.addEventListener("resize",drawChart);
  window.addEventListener("ad5xlang",()=>{
    $("demoButton").textContent=L.t(mode==="demo"?(native?"Salir de demo":"Reiniciar demo"):"Demostración");
    if(mode==="none")goNone();else poll();renderFleet();
    if($("jobHistory").open)renderHistory();
    if(!native){$("settingsButton").title=L.t("La conexión real solo funciona dentro de la aplicación Android");$("subtitle").textContent=L.t("Vista previa en navegador · solo simulación");}
  });
  if(native){
    try{config=JSON.parse(native.getConfig());}catch(_){config={};}
    if(config.serial)live();else goNone();renderFleet();
  }else{
    $("settingsButton").disabled=true;$("settingsButton").title=L.t("La conexión real solo funciona dentro de la aplicación Android");
    $("subtitle").textContent=L.t("Vista previa en navegador · solo simulación");startDemo();
  }
}
if(typeof window!=="undefined")document.addEventListener("DOMContentLoaded",init);
if(typeof module!=="undefined")module.exports={normalize,slotModels,numeric,formatTemp,fmtDuration,makeDemo,cleanHistory,freshSnapshot,commandAllowed};
