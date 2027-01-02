// SPDX-License-Identifier: GPL-3.0-only
"use strict";
const I=typeof I18n!=="undefined"?I18n:require("./i18n.js");
const bi=(es,en)=>I.pair(es,en);
const dec=v=>Number(v).toLocaleString(I.locale(),{maximumFractionDigits:1});
let instrumentMode=false, checkedRaw=null, checkedAt=0, planAmounts=["","","",""],planJob=0;
function finiteField(o,k,min,max){
  if(!o||o[k]===null||o[k]===undefined||typeof o[k]==="boolean"||(typeof o[k]==="string"&&!o[k].trim()))return null;
  const n=Number(o[k]);return Number.isFinite(n)&&n>=min&&n<=max?n:null;
}
function isRecent(t,now){return Number.isFinite(t)&&t>0&&t<=now&&now-t<=15000;}
function finishEstimate(raw,sampledAt,now=Date.now()){
  // Never extrapolate a stale/paused/missing estimate. The firmware reports remaining seconds.
  if(!raw||String(raw.status).toLowerCase()!=="printing"||!isRecent(sampledAt,now))return null;
  if(typeof raw.printFileName!=="string"||!raw.printFileName.trim())return null;
  const remaining=finiteField(raw,"estimatedTime",1,1e8);
  if(remaining===null)return null;
  const result=sampledAt+remaining*1000;
  return result>=now&&Number.isFinite(result)?result:null;
}
function finishLabel(stamp,now=Date.now()){
  if(stamp===null||!Number.isFinite(stamp))return "—";
  const d=new Date(stamp),today=new Date(now),tomorrow=new Date(now);
  tomorrow.setDate(tomorrow.getDate()+1);
  const hh=d.toLocaleTimeString(I.locale(),{hour:"2-digit",minute:"2-digit",hour12:false});
  if(d.toDateString()===today.toDateString())return hh;
  if(d.toDateString()===tomorrow.toDateString())return bi("Mañana ","Tomorrow ")+hh;
  return d.toLocaleDateString(I.locale(),{day:"numeric",month:"short"})+" "+hh;
}
function loadedSlots(raw){
  const infos=raw&&raw.matlStationInfo&&Array.isArray(raw.matlStationInfo.slotInfos)?raw.matlStationInfo.slotInfos:null;
  if(!infos)return null;
  const rows=infos.filter(x=>x&&typeof x==="object");
  const zeroBased=rows.some(x=>finiteField(x,"slotId",0,4)===0);
  let loaded=[];
  for(let i=1;i<=4;i++){
    const slot=rows.filter(x=>finiteField(x,"slotId",0,4)===i-(zeroBased?1:0));
    if(slot.length!==1)return null;
    const present=slot[0].hasFilament;
    if(present===true||present===1||present==="true"||present==="1")loaded.push(i);
    else if(!(present===false||present===0||present==="false"||present==="0"))return null;
  }
  return loaded.length?loaded:null;
}
function stockForSlot(spools,slot){
  if(!Array.isArray(spools))return null;
  const matches=spools.filter(s=>s&&s.slot===slot&&Number.isFinite(s.g)&&s.g>=0&&s.g<=10000);
  return matches.length===1?matches[0]:null;
}
function autoFilament(raw,spools,sampledAt,now=Date.now()){
  if(!raw||!isRecent(sampledAt,now)||!["printing","pause","paused"].includes(String(raw.status).toLowerCase())||typeof raw.printFileName!=="string"||!raw.printFileName.trim())
    return {status:"idle"};
  const estimate=finiteField(raw,"estimatedRightWeight",0.0001,100000);
  if(estimate===null)return {status:"noestimate"};
  const loaded=loadedSlots(raw);
  if(!loaded)return {status:"unknown",estimate};
  const items=loaded.map(slot=>stockForSlot(spools,slot));
  if(items.some(s=>!s))return {status:"incomplete",estimate};
  const stock=items.reduce((sum,s)=>sum+s.g,0);
  return {status:stock<estimate?"low":"total",estimate,stock,loaded};
}
function checkPlan(amounts,spools){
  let rows=[],low=false,unknown=false,invalid=false;
  for(let i=0;i<4;i++){
    const raw=amounts[i];
    if(raw===null||raw===undefined||String(raw).trim()==="")continue;
    const need=Number(raw);
    if(!Number.isFinite(need)||need<0||need>100000){invalid=true;continue;}
    if(need===0)continue;
    const spool=stockForSlot(spools,i+1);
    const status=!spool?"unknown":spool.g<need?"low":"ok";
    if(status==="unknown")unknown=true;if(status==="low")low=true;
    rows.push({slot:i+1,need,stock:spool?spool.g:null,status});
  }
  return {status:invalid?"invalid":low?"low":unknown?"unknown":rows.length?"ok":"empty",rows};
}
function describeAuto(result){
  switch(result.status){
    case "low":return {level:"warning",short:bi("Revisar stock de filamento","Check filament stock"),detail:bi("Stock IFS registrado: ","Recorded IFS stock: ")+dec(result.stock)+" g < "+dec(result.estimate)+bi(" g estimados para el trabajo completo."," g estimated for the entire job.")};
    case "total":return {level:"neutral",short:bi("Sin déficit total detectado","No total deficit detected"),detail:dec(result.stock)+" g / "+dec(result.estimate)+bi(" g estimados · confirma cada color."," g estimated · check each colour.")};
    case "incomplete":return {level:"neutral",short:bi("Inventario IFS incompleto","Incomplete IFS inventory"),detail:bi("Asigna las bobinas cargadas en Taller → Bobinas. Estimación del trabajo: ","Assign loaded spools in Workshop → Spools. Job estimate: ")+dec(result.estimate)+" g."};
    case "unknown":return {level:"neutral",short:bi("IFS no confirmado","IFS not confirmed"),detail:bi("No hay información completa de todas las ranuras. Estimación del trabajo: ","Information for all slots is incomplete. Job estimate: ")+dec(result.estimate)+" g."};
    case "noestimate":return {level:"neutral",short:bi("Sin estimación del firmware","No firmware estimate"),detail:bi("Comprueba los gramos del laminador por ranura.","Check slicer grams per slot.")};
    case "pending":return {level:"neutral",short:I.t("Descuento pendiente de confirmar"),detail:I.t("Revísalo en Taller → Bobinas.")};
    default:return {level:"neutral",short:bi("Comprobar filamento","Check filament"),detail:bi("Comprueba los gramos por ranura antes de imprimir.","Check grams per slot before printing.")};
  }
}
const pendingUsage=()=>mode==="live"&&typeof workshop!=="undefined"&&workshop.usage.pending.length>0;
/* Typed amounts are saved with their job, so they still count if the panel is closed before it ends. */
function storePlan(){
  if(!native||mode!=="live"||!workshopReady)return;
  const job=liveJob?liveJob.observedAt:0,empty=planAmounts.every(v=>String(v).trim()==="");
  save({...workshop,plan:empty&&!job?null:{amounts:planAmounts.map(String),job,at:Date.now()}},"");
}
function restorePlan(){planJob=0;planAmounts=workshop.plan?[...workshop.plan.amounts]:["","","",""];if($("workshop").open&&activeTab==="check")renderFilamentCheck();}
/* Fills the empty slots once per job with the grams the printer reports; never replaces what was typed. */
function prefillPlan(job){
  const tools=job&&job.usage&&Array.isArray(job.usage.tools)?job.usage.tools:null,rows=tools?jobPlan(job,workshop.spools,null).rows:[];
  $("checkPrinter").textContent=tools?I.t("Gramos por color según la impresora: ")+rows.map(r=>r.tool+" · "+(r.material?r.material+" ":"")+r.g.toLocaleString(I.locale(),{maximumFractionDigits:2})+" g → "+(r.slot?"IFS "+r.slot:I.t("sin ranura confirmada"))).join("; "):job&&job.usage&&(job.usage.asked>=3||!job.usage.ad5x)?I.t("La impresora no ha dado los gramos por color de este trabajo."):"";
  if(!tools||planJob===job.observedAt)return;
  planJob=job.observedAt;
  if(workshop.plan&&workshop.plan.job===planJob)return;
  for(const r of rows)if(r.slot&&rows.filter(x=>x.slot===r.slot).length===1&&String(planAmounts[r.slot-1]).trim()==="")planAmounts[r.slot-1]=String(r.g);
  if($("workshop").open&&activeTab==="check")renderFilamentCheck();
}
function refreshFilament(){
  if(!document.getElementById("filamentStatus"))return;
  // Demo must never expose or compare actual spool inventory against simulated firmware readings.
  const spools=typeof workshop!=="undefined"&&mode==="live"?workshop.spools:[];
  let result=mode==="live"?autoFilament(checkedRaw,spools,checkedAt):{status:"idle"};
  if(result.status==="idle"&&pendingUsage())result={status:"pending"};
  const output=describeAuto(result);
  $("filamentStatus").textContent=output.level==="warning"?output.short+" · "+dec(result.stock)+"/"+dec(result.estimate)+" g":output.short;
  $("filamentStatus").className="filament-status "+output.level;
  $("filamentStatus").title=output.detail;$("filamentStatus").dataset.tab=result.status==="pending"?"spools":"check";
  $("bigStock").className="card instrument-stock "+output.level;
  $("bigStockMessage").textContent=output.short;
  $("bigStockDetail").textContent=output.detail;
  $("checkAuto").textContent=output.short+" — "+output.detail;
  $("checkAuto").className="check-summary "+output.level;
  if($("workshop").open&&activeTab==="check")renderPlanResult();
}
function renderPlanResult(){
  const spools=typeof workshop!=="undefined"&&mode==="live"?workshop.spools:[];
  const r=checkPlan(planAmounts,spools);
  const messages={
    empty:bi("Introduce los gramos previstos en al menos una ranura.","Enter planned grams for at least one slot."),
    invalid:bi("Introduce cantidades válidas entre 0 y 100 000 g.","Enter valid amounts between 0 and 100,000 g."),
    low:bi("Aviso: al menos una bobina tiene menos gramos registrados de los necesarios.","Warning: at least one spool has less recorded stock than required."),
    unknown:bi("Faltan datos de inventario para las ranuras indicadas.","Inventory data is missing for the specified slots."),
    ok:bi("Según el inventario registrado, las ranuras indicadas cubren tu estimación. Confirma el stock real.","According to recorded inventory, the specified slots cover your estimate. Verify actual stock.")
  };
  $("checkResult").textContent=messages[r.status];$("checkResult").className="control-status "+(r.status==="low"?"pending":r.status==="ok"?"success":r.status==="invalid"?"error":"");
  for(let i=1;i<=4;i++){
    const spool=stockForSlot(spools,i),row=r.rows.find(x=>x.slot===i),el=$("checkStock"+i),res=$("checkSlotResult"+i);
    if(!el||!res)continue;
    el.textContent=spool?spool.name+" · "+dec(spool.g)+" g":bi("Sin bobina asignada","No spool assigned");
    res.textContent=!row?"—":row.status==="low"?bi("Faltan ","Short by ")+dec(row.need-row.stock)+" g":row.status==="ok"?bi("Margen ","Margin ")+dec(row.stock-row.need)+" g":bi("Stock desconocido","Stock unknown");
    res.className="check-slot-result "+(row?row.status:"");
  }
}
function renderFilamentCheck(){
  const box=$("checkRows");box.replaceChildren();
  for(let i=1;i<=4;i++){
    const row=document.createElement("div"),name=document.createElement("strong"),stock=document.createElement("small"),label=document.createElement("label"),input=document.createElement("input"),res=document.createElement("span");
    row.className="check-slot";name.textContent="IFS "+i;stock.id="checkStock"+i;
    label.textContent=bi("Gramos previstos","Planned grams");input.type="number";input.min=0;input.max=100000;input.step="any";input.inputMode="decimal";input.value=planAmounts[i-1];
    input.addEventListener("input",()=>{planAmounts[i-1]=input.validity.badInput?"invalid":input.value;storePlan();renderPlanResult();});
    input.setAttribute("aria-label",bi("Gramos previstos IFS ","Planned grams IFS ")+i);
    res.id="checkSlotResult"+i;label.append(input);row.append(name,stock,label,res);box.append(row);
  }
  refreshFilament();renderPlanResult();
}
function resetFilamentCheck(){planAmounts=["","","",""];if(typeof document!=="undefined"&&$("workshop").open&&activeTab==="check")renderFilamentCheck();}
function refreshInstruments(raw,x,sampledAt){
  checkedRaw=raw;checkedAt=sampledAt;
  const finish=finishEstimate(raw,sampledAt);
  const finishText=finishLabel(finish);
  $("finishTime").textContent=finishText;$("bigFinish").textContent=finishText;
  $("bigFinishNote").textContent=finish!==null?bi("Según la última estimación de la impresora","From the latest printer estimate"):x&&["pause","paused","pausing"].includes(x.state)?bi("En pausa · sin hora de fin","Paused · no finish time"):bi("Solo con una impresión en curso","Only while printing");
  const pairs=[["jobState","bigState"],["fileName","bigFile"],["progress","bigProgress"],["remaining","bigRemaining"],["layer","bigLayer"],["speed","bigSpeed"],["nozzle","bigNozzle"],["nozzleTarget","bigNozzleTarget"],["bed","bigBed"],["bedTarget","bigBedTarget"]];
  for(const [a,b] of pairs)$(b).textContent=$(a).textContent;
  $("bigState").className=$("jobState").className;
  $("bigBar").style.width=$("bar").style.width;
  const progress=$("track").getAttribute("aria-valuenow");
  if(progress!==null)$("bigTrack").setAttribute("aria-valuenow",progress);else $("bigTrack").removeAttribute("aria-valuenow");
  refreshFilament();
}
function setInstrumentMode(on,persist=true){
  instrumentMode=!!on;
  document.body.classList.toggle("instruments",instrumentMode);
  document.querySelector(".dashboard").hidden=instrumentMode;$("instrumentView").hidden=!instrumentMode;
  $("instrumentButton").textContent=I.t(instrumentMode?"Vista normal":"Vista grande");
  $("instrumentButton").setAttribute("aria-pressed",String(instrumentMode));
  if(persist&&native&&typeof native.setDashboardMode==="function")try{native.setDashboardMode(instrumentMode?"instrument":"normal");}catch(_){}
  if(!instrumentMode)requestAnimationFrame(drawChart);
}
function initInstruments(){
  let stored="normal";try{if(native&&typeof native.getDashboardMode==="function")stored=native.getDashboardMode();}catch(_){}
  setInstrumentMode(stored==="instrument",false);
  $("instrumentButton").addEventListener("click",()=>setInstrumentMode(!instrumentMode));
  $("languageButton").addEventListener("change",e=>I.set(e.target.value));
  $("filamentStatus").addEventListener("click",()=>{const tab=$("filamentStatus").dataset.tab;$("workshopButton").click();selectTab(tab);});
  $("clearCheck").addEventListener("click",()=>{resetFilamentCheck();storePlan();});
  window.addEventListener("ad5xlang",()=>{setInstrumentMode(instrumentMode,false);refreshFilament();});
  refreshFilament();
}
if(typeof window!=="undefined")document.addEventListener("DOMContentLoaded",initInstruments);
if(typeof module!=="undefined")module.exports={finishEstimate,finishLabel,autoFilament,checkPlan,loadedSlots,stockForSlot,finiteField};
