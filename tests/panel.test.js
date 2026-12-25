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
const {commandAllowed}=require("../app/src/main/assets/panel.js");
assert.equal(commandAllowed("PAUSE",{status:"printing",printFileName:"file.3mf"}),true);
assert.equal(commandAllowed("RESUME",{status:"printing",printFileName:"file.3mf"}),false);
assert.equal(commandAllowed("RESUME",{status:"pause",printFileName:"file.3mf",errorCode:"E001"}),false);
assert.equal(commandAllowed("PLA",{status:"ready"}),true);
assert.equal(commandAllowed("PLA",{status:"printing"}),false);
assert.equal(commandAllowed("COOL",{status:"heating"}),false);
assert.equal(commandAllowed("COOL",{status:"heating",printProgress:0,printDuration:0}),true);
console.log("Pruebas de botones y bloqueos según estado: OK");
