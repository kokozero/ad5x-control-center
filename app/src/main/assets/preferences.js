// SPDX-License-Identifier: GPL-3.0-only
"use strict";
const DEFAULT_APPEARANCE=Object.freeze({accent:"mint",swap:false,graph:true,slots:true});
function validAppearance(data){
  const x=data&&typeof data==="object"?data:{};
  return {accent:["mint","cyan","violet"].includes(x.accent)?x.accent:"mint",swap:x.swap===true,graph:x.graph!==false,slots:x.slots!==false};
}
let appearanceSettings={...DEFAULT_APPEARANCE},preferencesActive=true,updateState={};
function showAppearance(persist){
  appearanceSettings=validAppearance(appearanceSettings);
  const a=appearanceSettings;
  document.body.dataset.accent=a.accent;document.body.dataset.swap=String(a.swap);
  document.body.dataset.graph=String(a.graph);document.body.dataset.slots=String(a.slots);
  $("swapColumns").checked=a.swap;$("showGraph").checked=a.graph;$("showSlots").checked=a.slots;
  for(const btn of document.querySelectorAll(".accent-option[data-accent]"))btn.setAttribute("aria-pressed",String(btn.dataset.accent===a.accent));
  $("graphHeading").textContent=I18n.t(a.graph?"Temperaturas":"Ventilación");
  if(persist&&native&&typeof native.saveAppearance==="function")try{native.saveAppearance(a.accent,a.swap,a.graph,a.slots);}catch(_){}
  if(a.graph)requestAnimationFrame(()=>drawChart());
}
function updateSupported(){return native&&typeof native.getUpdateState==="function"&&typeof native.checkUpdates==="function";}
const installTexts={DOWNLOADING:["Descargando actualización…","pending"],INSTALLING:["Instalando actualización…","pending"],CONFIRM:["Confirma la instalación en la pantalla de Android.","pending"],PRINTING:["No se actualiza durante una impresión. Espera a que termine.","pending"],PERMISSION:["Permite que Nexo instale aplicaciones y vuelve a pulsar «Actualizar ahora».","pending"],FAILED:["No se pudo instalar la actualización. Puedes descargarla desde GitHub.","error"],INVALID:["El archivo descargado no coincide con el oficial. No se ha instalado.","error"]};
function renderUpdateState(){
  const supported=updateSupported();
  if(supported)try{updateState=JSON.parse(native.getUpdateState())||{};}catch(_){updateState={status:"error"};}
  $("autoUpdates").checked=updateState.enabled===true;
  $("autoUpdates").disabled=!supported;
  $("checkNow").disabled=!supported||updateState.busy===true||updateState.retryAllowed===false;
  $("openReleases").disabled=!supported;
  const available=updateState.status==="available"&&typeof updateState.tag==="string"&&/^v\d+\.\d+\.\d+(?:-(?:ce|beta)\.\d+)?$/.test(updateState.tag);
  const canInstall=supported&&typeof native.installUpdate==="function",step=canInstall&&available?installTexts[updateState.install]:null;
  $("autoInstall").disabled=!canInstall;$("autoInstall").checked=updateState.autoInstall===true;
  $("installNow").hidden=!canInstall||!available;$("installNow").disabled=["DOWNLOADING","INSTALLING"].includes(updateState.install);
  $("updatesButton").textContent=available&&updateState.enabled?I18n.t("Actualización disponible"):I18n.t("Actualizaciones");
  $("updatesButton").classList.toggle("available",available&&updateState.enabled===true);
  let title=I18n.t("No se han buscado actualizaciones."),level="";
  if(!supported)title=I18n.t("Comprobación de actualizaciones disponible en Android.");
  else if(updateState.busy){title=I18n.t("Buscando actualizaciones…");level="pending";}
  else if(step)[title,level]=[I18n.t(step[0]),step[1]];
  else if(available){title=I18n.t("Actualización disponible")+" · "+updateState.tag;level="success";}
  else if(updateState.status==="current")title=I18n.t("No se ha encontrado una versión posterior compatible.");
  else if(updateState.status==="none")title=I18n.t("No se han encontrado publicaciones compatibles con APK.");
  else if(updateState.status==="error"){title=I18n.t("No se ha podido consultar GitHub. Puedes reintentarlo.");level="error";}
  $("updateStatus").textContent=title;$("updateStatus").className="control-status "+level;
  $("lastUpdateCheck").textContent=Number.isFinite(updateState.checkedAt)&&updateState.checkedAt>0
    ?I18n.t("Última consulta: ")+new Date(updateState.checkedAt).toLocaleString(I18n.locale()):"";
}
function tryUpdateCheck(manual){
  if(!preferencesActive||!updateSupported())return;
  try{native.checkUpdates(!!manual);}catch(_){}
  renderUpdateState();
}
function preferencesVisibility(active){
  preferencesActive=!!active;
  if(active){renderUpdateState();if(updateState.enabled)tryUpdateCheck(false);}
}
function initPreferences(){
  $("helpButton").addEventListener("click",()=>{
    $("helpError").hidden=true;
    $("helpDialog").showModal();
  });
  $("closeHelp").addEventListener("click",()=>$("helpDialog").close());
  for(const button of document.querySelectorAll("#helpDialog [data-help]")){
    button.addEventListener("click",()=>{
      $("helpError").hidden=true;
      try{native.communityAction(button.dataset.help);}
      catch(_){$("helpError").hidden=false;}
    });
  }
  if(native&&typeof native.getAppearance==="function")try{appearanceSettings=validAppearance(JSON.parse(native.getAppearance()));}catch(_){}
  showAppearance(false);
  $("appearanceButton").addEventListener("click",()=>$("appearanceDialog").showModal());
  for(const id of ["closeAppearance","doneAppearance"])$(id).addEventListener("click",()=>$("appearanceDialog").close());
  for(const btn of document.querySelectorAll(".accent-option[data-accent]"))btn.addEventListener("click",()=>{appearanceSettings.accent=btn.dataset.accent;showAppearance(true);});
  for(const [id,key] of [["swapColumns","swap"],["showGraph","graph"],["showSlots","slots"]])
    $(id).addEventListener("change",()=>{appearanceSettings[key]=$(id).checked;showAppearance(true);});
  $("resetAppearance").addEventListener("click",()=>{appearanceSettings={...DEFAULT_APPEARANCE};showAppearance(true);});
  $("updatesButton").addEventListener("click",()=>{renderUpdateState();$("updatesDialog").showModal();});
  $("closeUpdates").addEventListener("click",()=>$("updatesDialog").close());
  $("autoUpdates").addEventListener("change",()=>{
    if(!updateSupported())return;
    native.setAutoUpdates($("autoUpdates").checked);renderUpdateState();
    if(updateState.enabled)tryUpdateCheck(false);
  });
  $("autoInstall").addEventListener("change",()=>{
    if(!updateSupported())return;
    native.setAutoInstall($("autoInstall").checked);renderUpdateState();if(updateState.enabled)tryUpdateCheck(false);
  });
  $("installNow").addEventListener("click",()=>{try{native.installUpdate();}catch(_){}renderUpdateState();});
  $("checkNow").addEventListener("click",()=>tryUpdateCheck(true));
  $("openReleases").addEventListener("click",()=>{if(updateSupported())native.openReleases();});
  window.addEventListener("ad5xlang",()=>{showAppearance(false);renderUpdateState();});
  renderUpdateState();if(updateState.enabled)tryUpdateCheck(false);
  // Automatic network requests are gated in the native layer (24 h). Never poll in the background.
  setInterval(()=>{if(preferencesActive&&updateSupported()){renderUpdateState();}},2500);
  setInterval(()=>{if(preferencesActive&&updateState.enabled)tryUpdateCheck(false);},15*60*1000);
}
if(typeof window!=="undefined")document.addEventListener("DOMContentLoaded",initPreferences);
if(typeof module!=="undefined")module.exports={validAppearance,DEFAULT_APPEARANCE};
