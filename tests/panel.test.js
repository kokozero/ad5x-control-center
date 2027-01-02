// SPDX-License-Identifier: GPL-3.0-only
"use strict";
const assert=require("node:assert/strict");
const {normalize,slotModels,fmtDuration,makeDemo}=require("../app/src/main/assets/panel.js");
let x=normalize(makeDemo(0));
assert.equal(x.progress,0.68);
assert.equal(x.remaining,5040);
assert.equal(x.slots[3].state,"Vacío");
x=normalize({status:"printing",printFileName:"a.gcode",estimatedTime:1800,printDuration:2000,printProgress:.42,rightTemp:200,platTemp:60,matlStationInfo:{slotInfos:[{slotId:1,materialName:"PLA",materialColor:"#FF0000",hasFilament:true}]}});
assert.equal(x.remaining,1800);
assert.equal(x.elapsed,2000);
assert.equal(x.progress,.42);
assert.equal(x.nozzle,200);
assert.equal(x.slots[0].name,"PLA");
assert.equal(x.slots[1].state,"Sin datos");
x=normalize({status:"ready",printProgress:1,printFileName:"old",rightTemp:0,platTemp:null});
assert.equal(x.progress,null);
assert.equal(x.nozzle,0);
assert.equal(x.bed,null);
x=normalize({status:"printing",printProgress:.5});
assert.equal(x.filename,"Archivo no informado");
assert.equal(x.progress,.5);
assert.equal(slotModels({slotInfos:[{slotId:0,hasFilament:true,materialName:"PETG"}]})[0].name,"PETG");
assert.equal(fmtDuration(1800),"30 min 00 s");
assert.equal(fmtDuration(null),"—");
console.log("Pruebas de campos, progreso, tiempos, IFS y datos ausentes: OK");
const {cleanHistory,freshSnapshot}=require("../app/src/main/assets/panel.js");
const now=1000000;
const series=cleanHistory([
  {t:now-16*60000,n:215,b:60},
  {t:now-20000,n:210,b:58},{t:now-10000,n:null,b:null},
  {t:now-3000,n:212,b:59},{t:now+1,n:200,b:60}
],now);
assert.equal(series.length,3);
assert.deepEqual(series[1],{t:now-10000,n:null,b:null});
assert.equal(freshSnapshot({running:true,latest:{status:"printing"},sampledAt:now-3000},now),true);
assert.equal(freshSnapshot({running:true,latest:{status:"printing"},sampledAt:now-16000},now),false);
assert.equal(freshSnapshot({running:false,latest:{status:"printing"},sampledAt:now-1000},now),false);
console.log("Pruebas de historial nativo, huecos y frescura: OK");
const panel=require("../app/src/main/assets/panel.js"),commandAllowed=(a,d,vpn)=>panel.commandAllowed(a,{pid:"0026",...d},vpn);
for(const pid of ["0026","26","0x0026",38])assert.equal(commandAllowed("PLA",{status:"ready",pid}),true,"AD5X "+pid);
for(const pid of ["0023","0024","38","0029",36,26,"x"])assert.equal(commandAllowed("PLA",{status:"ready",pid}),false,"read-only "+pid);
assert.equal(commandAllowed("PLA",{status:"ready",pid:"0024",model:"AD5X"}),false);
assert.equal(panel.commandAllowed("PLA",{status:"ready"}),false);
assert.equal(panel.commandAllowed("PLA",{status:"ready",model:"Adventurer 5M Pro",matlStationInfo:{}}),false);
assert.equal(panel.commandAllowed("PLA",{status:"ready",model:"Flashforge AD5X"}),true);
assert.equal(panel.commandAllowed("PLA",{status:"ready",matlStationInfo:{}}),true);
assert.equal(commandAllowed("PAUSE",{status:"printing",printFileName:"file.3mf"}),true);
assert.equal(commandAllowed("RESUME",{status:"printing",printFileName:"file.3mf"}),false);
assert.equal(commandAllowed("RESUME",{status:"pause",printFileName:"file.3mf",errorCode:"E001"}),false);
assert.equal(commandAllowed("PLA",{status:"ready"}),true);
assert.equal(commandAllowed("PLA",{status:"printing"}),false);
assert.equal(commandAllowed("COOL",{status:"heating"}),false);
assert.equal(commandAllowed("COOL",{status:"heating",printProgress:0,printDuration:0}),true);
console.log("Pruebas de botones y bloqueos según estado: OK");
{
  // Creator 5 Pro: four toolheads, rightTemp mirrors toolhead 1 while the job runs on toolhead 3
  const c5={status:"printing",printFileName:"part.3mf",printProgress:.3,nozzleCnt:4,rightTemp:196,rightTargetTemp:110,
    nozzleTemps:[196,31,229,33],nozzleTargetTemps:[110,0,230,0],platTemp:55,platTargetTemp:55,
    matlStationInfo:{currentSlot:3,slotInfos:[{slotId:1,hasFilament:true,materialName:"PLA"},{slotId:3,hasFilament:true,materialName:"SILK"}]}};
  const y=normalize(c5);
  assert.equal(y.heads.length,4);
  assert.equal(y.activeHead,3);
  assert.equal(y.nozzle,229);
  assert.equal(y.nozzleTarget,230);
  assert.deepEqual(y.heads.map(h=>h.active),[false,false,true,false]);
  assert.equal(normalize({...c5,matlStationInfo:{currentSlot:9}}).nozzle,null);
  assert.equal(normalize({...c5,nozzleTemps:"x"}).heads,null);
  assert.equal(normalize({status:"ready",rightTemp:30}).heads,null);
  assert.equal(commandAllowed("PLA",{status:"ready",nozzleCnt:4}),false);
  assert.equal(commandAllowed("PLA",{status:"ready"}),true);
  assert.equal(commandAllowed("COOL",{status:"ready",nozzleCnt:4}),false);
  // The native guard's message must reach every interface language, not only Spanish
  const I=require("../app/src/main/assets/i18n.js");
  const blocked="El precalentamiento rápido aún no está verificado en impresoras con varios cabezales. Usa la pantalla de la impresora.";
  for(const lang of ["en","zh","fr","de","pt","it","ja","pl","nl","ko"]){I.set(lang,false);assert.notEqual(I.nativeText(blocked),blocked,lang);}
  I.set("es",false);
  console.log("Pruebas de varios cabezales (Creator 5 Pro): OK");
}
{
  assert.equal(normalize({status:"ready",model:"Creator 5 Pro"}).model,"Creator 5 Pro");
  assert.equal(normalize({status:"ready",model:"Flashforge AD5X"}).model,"AD5X");
  assert.equal(normalize({status:"ready",model:"<img src=x>"}).model,"img srcx");
  assert.equal(normalize({status:"ready"}).model,"");
  console.log("Pruebas del nombre del modelo: OK");
}

assert.equal(commandAllowed("PAUSE",{status:"printing",printFileName:"test",model:"Creator 5 Pro"}),false);
{
  const job={status:"printing",printFileName:"a.3mf",pid:"0026"};
  assert.equal(commandAllowed("PAUSE",job,true),true);
  assert.equal(commandAllowed("PAUSE",{...job,pid:"0024"},true),false);
  for(const a of ["CANCEL","SPEED","FAN"]){assert.equal(commandAllowed(a,job,false),true);assert.equal(commandAllowed(a,job,true),false);}
  assert.equal(commandAllowed("RESUME",{...job,status:"pause"},true),false);
  for(const a of ["PLA","PETG","TPU","COOL"])assert.equal(commandAllowed(a,{status:"ready",pid:"0026"},true),false);
}
assert.equal(commandAllowed("PLA",{status:"ready",nozzleCnt:9}),false);
