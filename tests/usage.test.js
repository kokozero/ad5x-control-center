// SPDX-License-Identifier: GPL-3.0-only
const assert=require("node:assert/strict");
const {jobPlan,settleJobs,undoLast,initialWorkshop}=require("../app/src/main/assets/workshop.js");
const spool=(id,slot,g,material="PLA")=>({id,name:"Bobina "+id,material,g,price:20,slot});
const stock=()=>[spool("a",1,500),spool("b",2,500),spool("d",4,500),spool("r",0,900)];
const shop=(spools=stock(),extra={})=>({...initialWorkshop(),spools,...extra});
const slots=[{s:1,m:"PLA",c:"#FFFFFF"},{s:2,m:"PLA",c:"#FF0000"},{s:4,m:"PLA",c:"#000000"}];
const mask=(...s)=>s.reduce((a,x)=>a|1<<x,0);
// The user's own slicer figures: 2.46 + 140.48 + 2.78 = 145.72 g
const tools=[{t:1,g:2.46,s:1,m:"PLA",c:"#FFFFFF"},{t:2,g:140.48,s:2,m:"PLA",c:"#FF0000"},{t:4,g:2.78,s:4,m:"PLA",c:"#000000"}];
const job=(id,usage={},rest={})=>({observedAt:id,name:"pieza.3mf",outcome:"completed",progress:1,estimatedGrams:145.72,endedAt:id+9,...rest,
  usage:{ad5x:true,slots,spools:stock().filter(s=>s.slot),seen:mask(1,2,4),tools,total:145.72,...usage}});
const grams=w=>Object.fromEntries(w.spools.map(s=>[s.id,s.g]));
const waits=(w,reason,msg)=>{assert.deepEqual(grams(w),{a:500,b:500,d:500,r:900},msg);assert.equal(w.usage.pending.length,1,msg);assert.equal(w.usage.pending[0].reason,reason,msg);};

// Several colours, once only, also after closing the app
let w=settleJobs(shop(),[job(10)]);
assert.deepEqual(grams(w),{a:497.54,b:359.52,d:497.22,r:900});assert.equal(w.usage.pending.length,0);
const reopened=JSON.parse(JSON.stringify(w));
assert.equal(settleJobs(reopened,[job(10)]),reopened,"same job never charged twice");
assert.deepEqual(grams(undoLast(w)),{a:500,b:500,d:500,r:900},"undo");
assert.equal(undoLast(w).usage.pending[0].reason,"undone");
assert.deepEqual(grams(settleJobs(undoLast(w),[job(10)])),{a:500,b:500,d:500,r:900},"undone job is not charged again");

// Two jobs finished with the panel closed, newest first as in the history
w=settleJobs(shop(),[job(20),job(10)]);assert.equal(w.spools[1].g,219.04);assert.equal(w.usage.last.id,20);

// slotId 0: unique material and colour match, or the only slot seen for a single colour
const zero=tools.map(t=>({...t,s:0}));
assert.equal(settleJobs(shop(),[job(10,{tools:zero})]).spools[1].g,359.52);
const one=[{t:1,g:30,s:0,m:"PLA",c:"#123456"}];
assert.equal(settleJobs(shop(),[job(10,{tools:one,total:30,seen:mask(2)},{estimatedGrams:30})]).spools[1].g,470);
waits(settleJobs(shop(),[job(10,{tools:one,total:30,seen:0},{estimatedGrams:30})]),"spool","unknown slot");
waits(settleJobs(shop(),[job(10,{tools:one,total:30,seen:mask(2),ifs:false},{estimatedGrams:30})]),"spool","external spool");
// Two slots, or two colours of the file, that look the same
const same=slots.map(s=>s.s===1?{...s,c:"#FF0000"}:s);
waits(settleJobs(shop(),[job(10,{tools:zero,slots:same})]),"spool","two equal slots");
waits(settleJobs(shop(),[job(10,{tools:zero.map(t=>t.t===1?{...t,c:"#FF0000"}:t)})]),"spool","two equal colours");
// Sums that do not match, with either total, or no total at all
waits(settleJobs(shop(),[job(10,{total:200})]),"grams","list total");
waits(settleJobs(shop(),[job(10,{},{estimatedGrams:90})]),"grams","detail total");
waits(settleJobs(shop(),[job(10,{total:undefined},{estimatedGrams:undefined})]),"grams","nothing to compare with");
// Mapping changed on the printer, slot disturbed, other material
waits(settleJobs(shop(),[job(10,{tools:[{...tools[1],g:145.72}],seen:mask(4)})]),"spool","another slot was printing");
waits(settleJobs(shop(),[job(10,{changed:mask(2)})]),"spool","slot changed while printing");
waits(settleJobs(shop(),[job(10,{slots:slots.map(s=>s.s===2?{...s,m:"PETG"}:s)})]),"spool","printer reports another material");
// Spool changed in the inventory during the job: other spool, renamed, refilled or assigned later
const swapped=stock();swapped[1].slot=0;swapped[3].slot=2;
waits(settleJobs(shop(swapped),[job(10)]),"spool","spool swapped");
w=settleJobs(shop(stock().map(s=>s.id==="b"?{...s,name:"Otra"}:s)),[job(10)]);waits(w,"spool","spool renamed");
assert.deepEqual(w.usage.pending[0].rows.map(r=>r.spool),["a","","d"],"only the doubtful spool is left blank");
assert.equal(settleJobs(shop(stock().map(s=>s.id==="b"?{...s,g:1000}:s)),[job(10)]).spools[1].g,1000,"spool refilled");
waits(settleJobs(shop(),[job(10,{spools:[]})]),"spool","spool assigned after the start");

// Without gcodeListDetail: one slot uses the total, typed grams must match it, otherwise ask
const bare={tools:undefined,total:undefined};
assert.equal(settleJobs(shop(),[job(10,{...bare,slots:[slots[1]],seen:mask(2)})]).spools[1].g,354.28);
waits(settleJobs(shop(),[job(10,{...bare,seen:mask(2)})]),"grams","several slots loaded");
waits(settleJobs(shop(),[job(10,{...bare,ad5x:false,slots:[slots[1]],seen:mask(2)})]),"grams","other models are not guessed");
const typed=(job,at,amounts=["2.46","140.48","","2.78"])=>({plan:{amounts,job,at}});
w=settleJobs(shop(stock(),typed(10,11)),[job(10,bare)]);assert.equal(w.spools[1].g,359.52);assert.equal(w.plan,null,"typed grams are used once");
assert.equal(settleJobs(shop(stock(),typed(0,5)),[job(10,bare)]).spools[1].g,359.52,"typed before starting");
waits(settleJobs(shop(stock(),typed(0,5,["50","","",""])),[job(10,bare)]),"grams","typed for something else");
w=settleJobs(shop(stock(),typed(0,15)),[job(10,bare)]);waits(w,"grams","typed for the next job");assert.ok(w.plan,"and kept for it");

// Cancelled or unconfirmed: only a proposal
w=settleJobs(shop(),[job(10,{},{outcome:"canceled",progress:.5})]);waits(w,"canceled","cancelled");
assert.deepEqual(w.usage.pending[0].rows,[{spool:"a",g:1.23},{spool:"b",g:70.24},{spool:"d",g:1.39}]);
waits(settleJobs(shop(),[job(10,{},{outcome:"unknown",progress:.9})]),"unknown","unconfirmed");

// Never below zero, and undo returns only what was taken
const low=stock();low[1].g=100;const lowStart=low.filter(s=>s.slot);
w=settleJobs(shop(low),[job(10,{spools:lowStart})]);
assert.equal(w.spools[1].g,0);assert.equal(w.usage.last.taken[1].short,40.48);assert.equal(undoLast(w).spools[1].g,100);

// Earlier versions: old history is never charged, and an empty inventory asks nothing
const old=shop();assert.equal(settleJobs(old,[{observedAt:1,outcome:"completed",estimatedGrams:80}]),old);
w=settleJobs(shop([]),[job(10)]);assert.equal(w.usage.pending.length,0);assert.deepEqual(w.usage.jobs,[10]);
assert.deepEqual(jobPlan(job(10),stock(),null).rows.map(r=>r.slot),[1,2,4]);
console.log("Descuento automático: colores, dudas, cancelación, una sola vez, deshacer y datos antiguos: OK");
