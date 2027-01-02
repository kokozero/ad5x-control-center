// SPDX-License-Identifier: GPL-3.0-only
"use strict";
const W=typeof I18n!=="undefined"?I18n:require("./i18n.js");
const profileLimits={PLA:[180,230,65,210,50],PETG:[210,260,85,235,60],TPU:[200,245,65,230,40]};
const initialProfiles=()=>Object.fromEntries(Object.entries(profileLimits).map(([k,v])=>[k,{n:v[3],b:v[4]}]));
const initialWorkshop=()=>({profiles:initialProfiles(),spools:[],cost:{grams:"",price:"",hours:"",watts:"",energy:"",pieces:1},maintenance:{base:0,prior:0,limit:1000,done:""},usage:{jobs:[],pending:[],last:null},plan:null});
let workshop=initialWorkshop(),activeTab="cost",editingSpool=null,editingGrams=null,workshopReady=false,settledLast=0,liveJob=null,cameraOn=false,cameraPending=false,cameraId=0,cameraTimer=null,cameraFailures=0;
const money=v=>new Intl.NumberFormat(W.locale(),{style:"currency",currency:"EUR"}).format(v);
const num=(v,d=1)=>Number(v).toLocaleString(W.locale(),{maximumFractionDigits:d});
function costs(g,p,h,w,e,pieces){
  if(![g,p,h,w,e,pieces].every(Number.isFinite)||[g,p,h,w,e].some(v=>v<0)||pieces<1)return null;
  const material=g*p/1000,energy=h*w*e/1000,total=material+energy;
  return {material,energy,total,piece:total/pieces};
}
const round3=v=>Number(v.toFixed(3));
const positive=v=>Number.isFinite(v)&&v>0?v:0;
const near=(a,b)=>Math.abs(a-b)<=Math.max(.5,b*.02);
const sameMaterial=(a,b)=>{a=String(a||"").toUpperCase();b=String(b||"").toUpperCase();return !a||!b||a==="OTRO"||b==="OTRO"||a.includes(b)||b.includes(a);};
/* Grams and physical slot for each colour of a job. "sure" is only true when amounts and spools leave no doubt. */
function jobPlan(job,spools,typed){
  const u=job.usage||{},est=positive(job.estimatedGrams),slots=Array.isArray(u.slots)?u.slots:[],start=Array.isArray(u.spools)?u.spools:[],tools=Array.isArray(u.tools)?u.tools:[];
  const seen=[1,2,3,4].filter(s=>u.seen&1<<s),options=[];
  const toolSlot=t=>{
    if(u.ifs===false)return 0;
    if(t.s)return t.s;
    if(tools.length===1&&seen.length===1)return seen[0];
    const like=x=>!!t.c&&!!t.m&&x.c===t.c&&x.m.toUpperCase()===t.m.toUpperCase(),found=slots.filter(like);
    return found.length===1&&tools.filter(like).length===1?found[0].s:0;
  };
  if(tools.length){
    const sum=tools.reduce((a,t)=>a+t.g,0),totals=[positive(u.total),est].filter(Boolean);
    options.push({rows:tools.map(t=>({g:t.g,slot:toolSlot(t),tool:t.t,material:t.m})),known:totals.length>0&&totals.every(x=>near(sum,x))});
  }
  const amounts=Array.isArray(typed)?typed.map(v=>String(v).trim()===""?0:Number(v)):[];
  if(amounts.some(v=>v>0)&&amounts.every(v=>Number.isFinite(v)&&v>=0))
    options.push({rows:amounts.map((g,i)=>({g,slot:i+1})).filter(r=>r.g>0),known:est>0&&near(amounts.reduce((a,v)=>a+v,0),est)});
  if(!tools.length&&u.ad5x&&est&&slots.length===1&&seen.length===1&&seen[0]===slots[0].s)options.push({rows:[{g:est,slot:seen[0]}],known:true});
  for(const o of options){
    for(const r of o.rows){
      const was=start.filter(s=>s.slot===r.slot),now=was.length===1?spools.find(s=>s.id===was[0].id):null,loaded=slots.find(s=>s.s===r.slot);
      // Same spool since the job started, not refilled, and the same material the printer and the file report.
      r.spool=r.slot&&now&&loaded&&!(u.changed&1<<r.slot)&&now.slot===r.slot&&now.name===was[0].name&&now.material===was[0].material&&now.g<=was[0].g
        &&sameMaterial(now.material,loaded.m)&&sameMaterial(r.material,loaded.m)&&o.rows.filter(x=>x.slot===r.slot).length===1?now.id:"";
    }
    o.sure=o.known&&o.rows.every(r=>r.spool)&&seen.every(s=>o.rows.some(r=>r.slot===s));
  }
  return options.find(o=>o.sure)||options[0]||{rows:[],known:false,sure:false};
}
/* Takes the grams without going below zero and reports what was missing. */
function takeGrams(spools,rows){
  const taken=[];
  for(const r of rows){
    const s=spools.find(x=>x.id===r.spool);if(!s||!positive(r.g))continue;
    const g=Math.min(s.g,r.g);taken.push({spool:s.id,name:s.name,g:round3(g),short:round3(r.g-g)});
    spools=spools.map(x=>x.id===s.id?{...x,g:round3(Math.max(0,x.g-g))}:x);
  }
  return {spools,taken};
}
/* Settles finished jobs, oldest first. Stock and the list of settled jobs are saved together, so a job is charged once. */
function settleJobs(w,history){
  const rows=history.filter(x=>x.usage&&Number.isFinite(x.observedAt)&&!w.usage.jobs.includes(x.observedAt)).sort((a,b)=>a.observedAt-b.observedAt);
  if(!rows.length)return w;
  let spools=w.spools,plan=w.plan,{pending,last}=w.usage;const jobs=[...w.usage.jobs];
  for(const x of rows){
    const id=x.observedAt,p=jobPlan(x,spools,plan&&(plan.job?plan.job===id:plan.at<=id)?plan.amounts:null),done=x.outcome==="completed";
    if(plan&&(plan.job||plan.at)<=id)plan=null;
    jobs.push(id);
    if(!spools.length)continue;
    const f=done?1:Number.isFinite(x.progress)?Math.min(1,Math.max(0,x.progress)):1;
    const item={id,name:String(x.name||"").slice(0,120),reason:!done?(x.outcome==="canceled"?"canceled":"unknown"):p.known?"spool":"grams",total:round3(positive(x.estimatedGrams)*f),rows:p.rows.map(r=>({spool:r.spool,g:round3(r.g*f)}))};
    if(done&&p.sure){const t=takeGrams(spools,item.rows);spools=t.spools;last={...item,taken:t.taken};}
    else pending=[item,...pending].slice(0,30);
  }
  return {...w,spools,plan,usage:{jobs:jobs.sort((a,b)=>a-b).slice(-250),pending,last}};
}
function undoLast(w){
  const {taken,...item}=w.usage.last;
  const spools=w.spools.map(x=>({...x,g:round3(taken.filter(t=>t.spool===x.id).reduce((a,t)=>a+t.g,x.g))}));
  return {...w,spools,usage:{...w.usage,last:null,pending:[{...item,reason:"undone"},...w.usage.pending]}};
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
  workshop=initialWorkshop();editingSpool=null;workshopReady=false;settledLast=0;liveJob=null;
  if(native&&config.serial)try{
    const v=JSON.parse(native.getWorkshop());
    if(v&&typeof v==="object"){
      if(v.profiles&&typeof v.profiles==="object")workshop.profiles={...workshop.profiles,...v.profiles};
      if(Array.isArray(v.spools))workshop.spools=v.spools.filter(x=>x&&typeof x.id==="string"&&typeof x.name==="string"&&Number.isFinite(x.g)&&x.g>=0).slice(0,40);
      if(v.cost&&typeof v.cost==="object")workshop.cost={...workshop.cost,...v.cost};
      if(v.maintenance&&typeof v.maintenance==="object")workshop.maintenance={...workshop.maintenance,...v.maintenance};
      if(v.usage&&Array.isArray(v.usage.jobs)){
        const ok=x=>x&&Number.isFinite(x.id)&&Array.isArray(x.rows);
        workshop.usage={jobs:v.usage.jobs.filter(Number.isFinite),pending:Array.isArray(v.usage.pending)?v.usage.pending.filter(ok):[],last:ok(v.usage.last)&&Array.isArray(v.usage.last.taken)?v.usage.last:null};
      }
      if(v.plan&&Array.isArray(v.plan.amounts)&&v.plan.amounts.length===4)workshop.plan=v.plan;
      workshopReady=true; // never settle automatically over data that could not be read
    }
  }catch(_){}
  if(typeof restorePlan==="function")restorePlan();
  updatePresetLabels();if(typeof refreshFilament==="function")refreshFilament();
}
function message(txt,error=false){$("workshopMessage").textContent=W.nativeText(txt);$("workshopMessage").className=error?"error":"";}
function save(next,txt=W.t("Guardado en la tablet.")){
  if(native&&mode!=="demo"&&config.serial){
    try{const error=native.saveWorkshop(JSON.stringify(next));if(error){message(error,true);return false;}}catch(_){message(W.t("No se pudieron guardar los datos."),true);return false;}
  }else if(native){message(W.t("Sal de la demostración y configura la impresora para guardar."),true);return false;}
  workshop=next;if(typeof refreshFilament==="function")refreshFilament();message(native?txt:W.t("Vista previa · cambios solo durante esta sesión."));updatePresetLabels();return true;
}
/* Called on every refresh of the real printer; never in the demo. */
function settleWorkshop(){
  if(!native||mode!=="live"||!workshopReady||typeof native.getPrintJob!=="function")return;
  let info;try{info=JSON.parse(native.getPrintJob());}catch(_){return;}
  liveJob=info.active||null;
  if(info.last&&info.last!==settledLast){
    settledLast=info.last;
    const next=settleJobs(workshop,currentHistory());
    if(next!==workshop&&save(next,next.usage.last!==workshop.usage.last?W.t("Filamento descontado."):"")){restorePlan();if($("workshop").open)renderSpools();}
  }
  if(typeof prefillPlan==="function")prefillPlan(liveJob);
}
function usageText(taken){
  return taken.map(t=>t.name+" −"+num(t.g,2)+" g"+(t.short>0?" ("+W.t("No alcanzaba: faltaban ")+num(t.short,2)+" g)":"")).join(" · ");
}
function renderUsage(){
  const box=$("usageRows"),{last,pending}=workshop.usage;box.replaceChildren();
  const add=(parent,tag,text,cls)=>{const el=document.createElement(tag);if(text)el.textContent=text;if(cls)el.className=cls;parent.append(el);return el;};
  const button=(parent,text,fn)=>{const b=add(parent,"button",W.t(text),"quiet");b.type=fn?"button":"submit";if(fn)b.addEventListener("click",fn);};
  if(last){
    const row=add(box,"div","","spool-row"),main=add(row,"div"),actions=add(row,"div","","spool-actions");
    add(main,"strong",W.t("Último descuento: ")+last.name);add(main,"small",usageText(last.taken));
    button(actions,"Deshacer",()=>{if(confirm(W.t("¿Devolver estos gramos a las bobinas?")+"\n"+usageText(last.taken))&&save(undoLast(workshop)))renderSpools();});
  }
  const reasons={canceled:"Impresión cancelada. Cantidad aproximada según el progreso; corrígela si hace falta.",unknown:"Resultado sin confirmar. Cantidad aproximada según el progreso; corrígela si hace falta.",grams:"Faltan los gramos por color o no cuadran con el total.",spool:"No se sabe con seguridad a qué bobina corresponde.",undone:"Descuento deshecho. Corrige los gramos o descártalo."};
  for(const item of pending){
    const form=add(box,"form","","spool-row usage-item"),main=add(form,"div"),rows=add(form,"div","","field-grid two"),actions=add(form,"div","","spool-actions");
    add(main,"strong",W.t("Descuento pendiente de confirmar")+" · "+item.name);
    add(main,"small",W.t(reasons[item.reason]||reasons.grams)+(item.total?" "+W.t("Total estimado: ")+num(item.total,2)+" g":""));
    const inputs=(item.rows.length?item.rows:[{spool:"",g:item.total||""},{},{},{}]).map(r=>{
      const select=add(rows,"select"),input=add(rows,"input");
      add(select,"option",W.t("No descontar")).value="";
      for(const s of workshop.spools)add(select,"option",(s.slot?"IFS "+s.slot+" · ":"")+s.name+" · "+num(s.g)+" g").value=s.id;
      select.value=workshop.spools.some(s=>s.id===r.spool)?r.spool:"";select.setAttribute("aria-label",W.t("Bobina"));
      input.type="number";input.min=0;input.max=100000;input.step="any";input.inputMode="decimal";input.value=r.g??"";input.setAttribute("aria-label",W.t("Filamento (g)"));
      return [select,input];
    });
    const close=(spools,last,txt)=>{if(save({...workshop,spools,usage:{...workshop.usage,last,pending:workshop.usage.pending.filter(x=>x.id!==item.id)}},txt))renderSpools();};
    button(actions,"Descontar");button(actions,"Descartar",()=>close(workshop.spools,workshop.usage.last,W.t("Descuento descartado.")));
    form.addEventListener("submit",e=>{
      e.preventDefault();
      const chosen=inputs.map(([s,i])=>({spool:s.value,g:Number(i.value)})),t=takeGrams(workshop.spools,chosen);
      if(!t.taken.length){message(W.t("Elige al menos una bobina y sus gramos."),true);return;}
      close(t.spools,{...item,rows:chosen,taken:t.taken},W.t("Filamento descontado."));
    });
  }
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
  editingSpool=null;editingGrams=null;$("spoolForm").reset();$("spoolGrams").value=1000;$("saveSpool").textContent=W.t("Añadir bobina");$("cancelSpool").hidden=true;
}
function editSpool(item){
  editingSpool=item.id;$("spoolName").value=item.name;$("spoolMaterial").value=item.material;$("spoolGrams").value=item.g;editingGrams=$("spoolGrams").value;$("spoolPrice").value=item.price;$("spoolSlot").value=item.slot;$("saveSpool").textContent=W.t("Guardar bobina");$("cancelSpool").hidden=false;$("spoolName").focus();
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
  renderUsage();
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
const watchTexts={OFF:"Vigilancia en espera: no hay ninguna impresión en curso.",WAITING:"En espera: empieza a los 5 minutos de impresión y se detiene en pausa.",NO_IMAGE:"Sin imagen de la cámara: no se está vigilando.",IGNORED:"Avisos ignorados hasta que termine esta impresión.",UNPLUGGED:"Conecta el dispositivo al cargador para vigilar.",HOT:"Dispositivo demasiado caliente: vigilancia detenida.",UNSUPPORTED:"La IA no funciona en este dispositivo."};
function watchText(w){return w.status==="WATCHING"&&Number.isFinite(w.risk)?W.t("Vigilando · riesgo ")+Math.round(w.risk*100)+" %":W.t(watchTexts[w.status]||watchTexts.WAITING);}
function remoteText(w){return !w.printing?W.t(watchTexts.OFF):w.status==="UNREACHABLE"?W.t("La tablet no responde."):w.status==="OFF"?W.t("La tablet no está vigilando. Actívalo allí en Taller → Cámara."):watchText(w);}
let watchTimer=null;
function renderWatch(){
  clearTimeout(watchTimer);if(activeTab!=="camera"||!$("workshop").open)return;
  let w={};if(native&&mode==="live"&&typeof native.getWatch==="function")try{w=JSON.parse(native.getWatch());}catch(_){}
  const ready=typeof w.on==="boolean",remote=w.remote===true,here=ready&&!remote&&config.vpnOnly!==true;
  $("watchToggle").disabled=!here;$("watchToggle").checked=here&&w.on;
  $("watchStatus").hidden=!ready||(here&&!w.on);
  $("watchStatus").textContent=remote?W.t("Tablet: ")+remoteText(w):here?watchText(w.status==="OFF"&&["printing","pause","paused"].includes(String(liveRaw?.status).toLowerCase())?{status:"WAITING"}:w):W.t("No disponible con la opción Solo por VPN.");
  $("watchStatus").className="control-status"+(w.status==="WATCHING"&&w.risk<.75?" success":"");
  $("watchIgnore").hidden=!(remote?w.printing&&w.status!=="IGNORED":here&&w.on&&["WATCHING","NO_IMAGE"].includes(w.status));
  $("shareToggle").disabled=!here;$("shareToggle").checked=here&&w.share===true;
  const at=Array.isArray(w.addresses)?w.addresses:[];
  $("shareAddress").hidden=!here||!at.length;$("shareAddress").textContent=W.t("Escribe esta IP en los ajustes del móvil: ")+at.join(" · ");
  if(ready&&visible)watchTimer=setTimeout(renderWatch,5000);
}
function workshopVisibility(on){if(on)renderWatch();if(!on&&cameraOn)stopCamera();if(on&&$("workshop").open&&activeTab==="maintenance")renderMaintenance();}
function selectTab(tab){
  if(activeTab==="camera"&&tab!=="camera")stopCamera();activeTab=tab;message("");
  for(const b of document.querySelectorAll("[data-tab]")){b.classList.toggle("active",b.dataset.tab===tab);b.setAttribute("aria-pressed",String(b.dataset.tab===tab));}
  for(const p of document.querySelectorAll("[data-pane]"))p.hidden=p.dataset.pane!==tab;
  if(tab==="check"&&typeof renderFilamentCheck==="function")renderFilamentCheck();
  if(tab==="stats")renderStats();
  if(tab==="maintenance")renderMaintenance(true);
  if(tab==="camera"){$("toggleCamera").disabled=!cameraAllowed();$("openStream").disabled=!cameraAllowed()||config.vpnOnly===true;}
  renderWatch();
}
function initWorkshop(){
  loadWorkshop();
  $("workshopButton").addEventListener("click",()=>{
    if(native&&mode!=="demo"){loadWorkshop();settleWorkshop();}fillCost();resetSpoolForm();renderSpools();renderProfiles();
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
    const before=workshop.spools.find(x=>x.id===editingSpool),typed=$("spoolGrams").value;
    const item={id:editingSpool||Date.now().toString(36)+Math.random().toString(36).slice(2,8),name,material:$("spoolMaterial").value,g:before&&typed===editingGrams?before.g:Number(typed),price:Number($("spoolPrice").value),slot};
    const spools=editingSpool?workshop.spools.map(x=>x.id===editingSpool?item:x):[...workshop.spools,item];
    if(save({...workshop,spools})){resetSpoolForm();renderSpools();}
  });
  $("refreshStats").addEventListener("click",renderStats);
  $("maintForm").addEventListener("submit",e=>{e.preventDefault();const maintenance={...workshop.maintenance,limit:Number($("maintLimit").value),prior:Number($("maintPrior").value)};if(save({...workshop,maintenance}))renderMaintenance();});
  $("maintenanceDone").addEventListener("click",()=>{if(mode==="live"&&liveRaw&&["printing","pause","paused","pausing","canceling"].includes(String(liveRaw.status).toLowerCase())){message(W.t("Espera a que termine la impresión antes de reiniciar el contador."),true);return;}if(!confirm(W.t("¿Has realizado el mantenimiento? Se reiniciará el contador de horas desde ahora.")))return;const maintenance={...workshop.maintenance,base:currentObserved(),prior:0,done:new Date().toISOString()};if(save({...workshop,maintenance},W.t("Mantenimiento registrado.")))renderMaintenance(true);});
  $("profilesForm").addEventListener("submit",e=>{e.preventDefault();const profiles={};for(const k of Object.keys(profileLimits))profiles[k]={n:Number($("profile"+k+"n").value),b:Number($("profile"+k+"b").value)};save({...workshop,profiles});});
  $("resetProfiles").addEventListener("click",()=>{if(confirm(W.t("¿Restaurar las temperaturas iniciales?"))&&save({...workshop,profiles:initialProfiles()}))renderProfiles();});
  $("watchToggle").addEventListener("change",()=>{try{native.setWatch($("watchToggle").checked);}catch(_){}renderWatch();});
  $("shareToggle").addEventListener("change",()=>{try{native.setShareWatch($("shareToggle").checked);}catch(_){}renderWatch();});
  $("watchIgnore").addEventListener("click",()=>{try{native.ignoreWatch();}catch(_){}renderWatch();});
  $("toggleCamera").addEventListener("click",()=>{if(cameraOn){stopCamera();return;}if(!cameraAllowed())return;cameraOn=true;$("toggleCamera").textContent=W.t("Detener vista");$("cameraStatus").textContent=W.t("Buscando cámara…");cameraTick();});
  $("openStream").addEventListener("click",()=>{if(cameraAllowed()&&confirm(W.t("¿Abrir el vídeo local en el navegador?"))){stopCamera();native.openCamera();}});
}
if(typeof window!=="undefined")document.addEventListener("DOMContentLoaded",initWorkshop);
if(typeof module!=="undefined")module.exports={costs,stats,maintenanceHours,jobPlan,settleJobs,undoLast,initialWorkshop};
