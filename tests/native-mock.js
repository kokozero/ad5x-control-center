// SPDX-License-Identifier: GPL-3.0-only
let snapshotState="printing",connected=true,sends=0,accepted=false;
const start=Date.now()-400000;
let points=Array.from({length:25},(_,i)=>({t:start+i*15000,n:210+2*Math.sin(i/2),b:58}));
const mockData={pid:"0026",status:"printing",printFileName:"prueba.gcode",printProgress:0.42,estimatedTime:1800,estimatedRightWeight:83.5,printDuration:2400,printLayer:10,targetPrintLayer:30,rightTemp:210,rightTargetTemp:215,platTemp:58,platTargetTemp:60,printSpeedAdjust:100,coolingFanSpeed:45,firmwareVersion:"TEST",matlStationInfo:{slotInfos:[{slotId:1,hasFilament:true,materialName:"PETG",materialColor:"#35bd95"},{slotId:2,hasFilament:false},{slotId:3,hasFilament:false},{slotId:4,hasFilament:false}]}};
const sample=()=>points.push({t:Date.now(),n:210,b:58});sample();
const historyMock=[{name:"Soporte Samsung.3mf",outcome:"completed",endedAt:Date.now()-1234567,elapsed:4300,estimatedGrams:80},{name:"Pieza prueba.3mf",outcome:"canceled",endedAt:Date.now()-4567890,elapsed:1250},{name:"Tapa.3mf",outcome:"unknown",endedAt:Date.now()-9876543,elapsed:2310}];
window.NativePanel={
getConfig:()=>JSON.stringify({name:"AD5X prueba",ip:"192.168.1.50",serial:"SNTEST",hasPin:true,serialLocked:true,awake:true,alerts:true}),
saveConfig:()=>"",forgetConfig:()=>{},
getSnapshot:()=>JSON.stringify({enabled:true,running:true,latest:connected?{...mockData,status:snapshotState}:null,error:connected?"":"Sin conexión (simulado)",sampledAt:Date.now(),lastGoodAt:Date.now(),history:points,controlBusy:false,controlMessage:accepted?"Pausar · confirmado por lectura de estado.":"",controlLevel:accepted?"success":""}),
setMonitoring:()=>{},getJobHistory:()=>JSON.stringify(historyMock),
sendControl:(sn,a,file,duration,at)=>{sends++;if(sn!=="SNTEST"||a!=="PAUSE"||file!=="prueba.gcode"||duration!==2400)return "Datos inválidos";accepted=true;snapshotState="pause";return ""}
};
let testLang=location.hash.includes("en")?"en":"es",testView="normal";
Object.assign(window.NativePanel,{getUiLanguage:()=>testLang,setUiLanguage:v=>{testLang=v;},getDashboardMode:()=>testView,setDashboardMode:v=>{testView=v;}});
let savedWorkshop={cost:{grams:85,price:20,hours:2.5,watts:150,energy:.25,pieces:1},spools:[{id:"a",name:"PLA blanco",material:"PLA",g:820,price:19,slot:1},{id:"b",name:"PETG verde",material:"PETG",g:450,price:23,slot:3}]};
Object.assign(window.NativePanel,{getWorkshop:()=>JSON.stringify(savedWorkshop),saveWorkshop:s=>{savedWorkshop=JSON.parse(s);return "";},observedSeconds:()=>7780,requestCamera:()=>false,openCamera:()=>{}});
window.confirm=()=>true;
document.addEventListener("DOMContentLoaded",()=>setTimeout(()=>{
 const tab=location.hash.slice(1)||"cost";
 if(tab.startsWith("dashboard"))return;
 if(tab.startsWith("big")){savedWorkshop.spools[0].g=50;loadWorkshop();$("instrumentButton").click();return;}
 if(tab.startsWith("check")){savedWorkshop.spools[0].g=50;loadWorkshop();$("workshopButton").click();selectTab("check");planAmounts=["100","","",""];renderFilamentCheck();return;}
 if(tab==="controls"){document.getElementById("controlsButton").click();return;}
 document.getElementById("workshopButton").click();
 document.querySelector('[data-tab="'+tab+'"]').click();
},150));

// CE 0.6: fake preferences and release responses, never a real network request.
let testAppearance={accent:"mint",swap:false,graph:true,slots:true}, testAutoUpdates=false, testUpdateChecks=0, testManualChecks=0, testOpenReleases=0, testUpdateStatus="idle";
Object.assign(window.NativePanel,{
  getAppearance:()=>JSON.stringify(testAppearance),
  saveAppearance:(accent,swap,graph,slots)=>{testAppearance={accent,swap,graph,slots};},
  getUpdateState:()=>JSON.stringify({enabled:testAutoUpdates,status:testUpdateStatus,busy:false,current:"v0.8.0-beta.1",tag:testUpdateStatus==="available"?"v0.9.0-ce.1":"",retryAllowed:true,checkedAt:testUpdateChecks?Date.now():0}),
  setAutoUpdates:on=>{testAutoUpdates=on;},
  checkUpdates:manual=>{if(!manual&&!testAutoUpdates)return false;testUpdateChecks++;if(manual)testManualChecks++;testUpdateStatus="available";return true;},
  openReleases:()=>{testOpenReleases++;}
});
