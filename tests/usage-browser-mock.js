// SPDX-License-Identifier: GPL-3.0-only
// Two simulated printers; never contacts a real one.
(()=>{
 const slots=[{s:1,m:"PETG",c:"#35BD95"},{s:2,m:"PLA",c:"#FF0000"}];
 const spools=()=>[{id:"a",name:"PETG verde",material:"PETG",g:500,price:20,slot:1},{id:"b",name:"PLA rojo",material:"PLA",g:100,price:20,slot:2}];
 const tools=[{t:1,g:2.5,s:0,m:"PETG",c:"#35BD95"},{t:2,g:81,s:0,m:"PLA",c:"#FF0000"}];
 const make=id=>({observedAt:id,name:"prueba.gcode",estimatedGrams:83.5,progress:.42,usage:{ad5x:true,asked:3,slots,spools:spools(),seen:6,tools,total:83.5}});
 const shops={SNTEST:JSON.stringify({spools:spools()}),SN2:JSON.stringify({spools:spools()})},jobs={SNTEST:[],SN2:[]},active={SNTEST:make(100),SN2:null};
 let current="SNTEST";window.usageSaves=0;
 const end=(sn,outcome,progress)=>{jobs[sn].unshift({...active[sn],outcome,progress,endedAt:Date.now()});active[sn]=null;};
 Object.assign(window.NativePanel,{
  getConfig:()=>JSON.stringify({name:current,ip:"192.168.1.50",serial:current,hasPin:true}),selectPrinter:sn=>{current=sn;return true;},
  getPrinters:()=>JSON.stringify(Object.keys(shops).map(s=>({name:s,serial:s,ip:"192.168.1.50",state:{}}))),
  getWorkshop:()=>shops[current],saveWorkshop:s=>{usageSaves++;shops[current]=s;return "";},
  getJobHistory:()=>JSON.stringify(jobs[current]),getPrintJob:()=>JSON.stringify({active:active[current]||undefined,last:jobs[current][0]?jobs[current][0].observedAt:0})
 });
 document.addEventListener("DOMContentLoaded",()=>setTimeout(()=>{
  const ck=(x,msg)=>{if(!x){document.body.setAttribute("data-v08-test","FAIL "+msg);throw Error(msg);}};
  const g=sn=>JSON.parse(shops[sn]).spools.map(s=>s.g).join();
  const field=i=>$("checkRows").querySelectorAll("input")[i];
  poll();$("workshopButton").click();selectTab("check");
  ck(field(0).value==="2.5"&&field(1).value==="81","printer grams fill the empty fields");
  ck($("checkPrinter").textContent.includes("IFS 2"),"printer grams shown");
  field(0).value="3";field(0).dispatchEvent(new Event("input"));$("closeWorkshop").click();$("workshopButton").click();selectTab("check");poll();
  ck(field(0).value==="3"&&field(1).value==="81","typed grams kept after reopening");
  $("closeWorkshop").click();startDemo();end("SNTEST","completed",1);poll();
  ck(g("SNTEST")==="500,100","demo never touches the inventory");
  live();ck(g("SNTEST")==="497.5,19","deducted");poll();poll();loadWorkshop();poll();ck(g("SNTEST")==="497.5,19","only once");
  $("workshopButton").click();selectTab("spools");
  const click=(i,text)=>Array.from($("usageRows").children[i].querySelectorAll("button")).find(b=>b.textContent===I18n.t(text)).click();
  // A deduction while a spool is being edited must survive saving the form
  editSpool(workshop.spools[1]);active.SNTEST=make(200);active.SNTEST.usage.spools=JSON.parse(shops.SNTEST).spools;end("SNTEST","completed",1);poll();
  ck(g("SNTEST")==="495,0","never below zero");ck($("usageRows").textContent.includes("62"),"shortage shown");
  $("spoolForm").requestSubmit();ck(g("SNTEST")==="495,0","editing keeps the deduction");
  click(0,"Deshacer");ck(g("SNTEST")==="497.5,19"&&$("usageRows").children.length===1,"undone");
  $("usageRows").querySelectorAll("input")[1].value="9";click(0,"Descontar");ck(g("SNTEST")==="495,10","corrected and confirmed");
  active.SNTEST=make(300);end("SNTEST","canceled",.5);poll();
  ck(g("SNTEST")==="495,10"&&$("usageRows").querySelectorAll("input")[1].value==="40.5","cancelled job only proposes");
  click(1,"Descartar");ck(g("SNTEST")==="495,10"&&workshop.usage.pending.length===0,"discarded");
  ck(g("SN2")==="500,100","other printer untouched");
  active.SN2=make(150);end("SN2","completed",1);poll();ck(g("SN2")==="500,100","settled only with its own printer");
  const first=g("SNTEST");choosePrinter("SN2");ck(g("SN2")==="497.5,19"&&g("SNTEST")===first,"each printer has its own stock");
  NativePanel.getWorkshop=()=>"damaged";const saves=usageSaves;active.SN2=make(400);loadWorkshop();end("SN2","completed",1);poll();
  ck(usageSaves===saves,"unreadable inventory is never overwritten");
  document.body.setAttribute("data-v08-test","PASS");
 },450));
})();
