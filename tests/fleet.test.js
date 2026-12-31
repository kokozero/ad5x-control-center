// SPDX-License-Identifier: GPL-3.0-only
"use strict";
const assert=require("node:assert/strict"),fs=require("node:fs"),path=require("node:path");
const source=fs.readFileSync(path.join(__dirname,"../app/src/main/assets/panel.js"),"utf8");
const nodes={};
class El {
  constructor(tag){this.tag=tag;this.children=[];this.attrs={};this.events={};this.textContent="";}
  replaceChildren(){this.children=[];}
  append(...x){this.children.push(...x);}
  setAttribute(k,v){this.attrs[k]=v;}
  addEventListener(k,f){this.events[k]=f;}
}
const document={getElementById:id=>nodes[id]||(nodes[id]=new El(id)),createElement:tag=>new El(tag)};
const printers=[
  {name:"Taller",serial:"ONE",ip:"192.168.1.50",state:{running:true,enabled:true,sampledAt:Date.now(),latest:{status:"printing",printProgress:.42,rightTemp:210,platTemp:60}}},
  {name:"Banco",serial:"TWO",ip:"192.168.1.51",state:{running:true,enabled:true,error:"Offline",sampledAt:Date.now(),latest:null}}
];
let chosen="";
const native={getPrinters:()=>JSON.stringify(printers),selectPrinter:sn=>{chosen=sn;return true;}};
const run=new Function("I18n","NativePanel","document",source+`

config={serial:"ONE"};renderFleet();
const cards=$("fleetRows").children;
reloadPrinter=()=>{};
cards[1].events.click();
return cards;
`);
const cards=run({t:s=>s,get:()=>"es"},native,document);
assert.equal(cards.length,2);
assert.equal(cards[0].children[0].textContent,"Taller");
assert.equal(cards[0].children[3].value,42);
assert.equal(cards[0].attrs["aria-pressed"],"true");
assert.equal(cards[1].children[0].textContent,"Banco");
assert.equal(cards[1].children[1].textContent,"Sin conexión");
assert.equal(chosen,"TWO");
console.log("Fleet UI: independent summaries and selection OK");