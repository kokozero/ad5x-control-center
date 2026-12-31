// SPDX-License-Identifier: GPL-3.0-only
const {chromium}=require('playwright');
const assert=require('node:assert/strict');
const fs=require('node:fs'),path=require('node:path');
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.CHROMIUM||'/usr/bin/chromium'});
 try{
  for(const [width,height] of [[1152,720],[360,740],[740,360]]){
   const p=await browser.newPage({viewport:{width,height}});const errors=[];
   p.on('pageerror',e=>errors.push(e.message));p.on('request',r=>{if(/^https?:/.test(r.url()))errors.push(r.url())});
   await p.addInitScript({content:fs.readFileSync(path.join(__dirname,'native-mock.js'),'utf8').split('document.addEventListener("DOMContentLoaded"')[0]+
   `
   let current="SNTEST";window.fleetCalls=[];
   const profiles=[
    {name:"AD5X taller",serial:"SNTEST",ip:"192.168.1.50",hasPin:true},
    {name:"AD5X banco",serial:"SN2",ip:"192.168.1.51",hasPin:true}
   ];
   NativePanel.getConfig=()=>JSON.stringify({...profiles.find(p=>p.serial===current),awake:true,alerts:true});
   const original=NativePanel.getSnapshot;
   const snap=sn=>{const s=JSON.parse(original());if(sn==="SN2"){s.latest={...s.latest,printFileName:"pieza-b.3mf",printProgress:.75,rightTemp:198};}if(sn==="SN3"){s.latest={...s.latest,pid:"0029",model:"Creator 5 Pro",nozzleCnt:4,nozzleTemps:[120,30,229,35],nozzleTargetTemps:[0,0,230,0],matlStationInfo:{currentSlot:3}};}return s;};
   NativePanel.getPrinters=()=>JSON.stringify(profiles.map(p=>({name:p.name,serial:p.serial,ip:p.ip,state:snap(p.serial)})));
   NativePanel.getSnapshot=sn=>JSON.stringify(snap(sn));
   NativePanel.selectPrinter=sn=>{current=sn;return true};
   NativePanel.saveConfig=(editing,name,ip,sn,pin)=>{const index=profiles.findIndex(p=>p.serial===editing);window.lastPin=pin;const next={name,ip,serial:sn,hasPin:true};if(index>=0)profiles[index]=next;else profiles.push(next);current=sn;return "";};
   NativePanel.sendControl=(sn,action,file)=>{window.fleetCalls.push({sn,action,file});return "";};
   window.confirm=()=>true;
   `});
   await p.goto(require('node:url').pathToFileURL(path.resolve(__dirname,'../app/src/main/assets/index.html')).href);
   await p.locator('#fleetRows button').first().waitFor();
   assert.equal(await p.locator('#fleetRows button').count(),2);
   await p.selectOption('#printerSelect','SN2');
   assert.equal(await p.textContent('#fileName'),'pieza-b.3mf');
   await p.locator('#controlsButton').click();
   await p.locator('[data-command="PAUSE"]').click();
   assert.deepEqual(await p.evaluate(()=>window.fleetCalls),[{sn:"SN2",action:"PAUSE",file:"pieza-b.3mf"}]);
   await p.locator('#closeControls').click();
   await p.locator('#settingsButton').click();
   assert.equal(await p.inputValue('#printerName'),'AD5X banco');
   assert.equal(await p.inputValue('#pin'),'');
   await p.fill('#printerName','Banco renombrado');
   await p.locator('#configForm button[type=submit]').click();
   assert.equal(await p.locator('#printerSelect option:checked').textContent(),'Banco renombrado');
   assert.equal(await p.evaluate(()=>window.lastPin),'','saved PIN is kept without being shown');
   await p.locator('#addPrinter').click();
   assert.equal(await p.evaluate(()=>document.querySelector('#pin').required),true);
   assert.equal(await p.inputValue('#serial'),'');
   assert.equal(await p.inputValue('#printerName'),'');
   await p.fill('#printerName','Tercera');
   await p.fill('#ip','192.168.1.52');await p.fill('#serial','sn3');await p.fill('#pin','TEST3');
   await p.locator('#configForm button[type=submit]').click();
   assert.equal(await p.locator('#fleetRows button').count(),3);
   assert.equal(await p.inputValue('#printerSelect'),'SN3');
   await p.locator('#settingsButton').click();
   assert.equal(await p.evaluate(()=>document.querySelector('#serial').readOnly),false,'serial can be corrected while there is no data');
   await p.locator('#closeSettings').click();
   assert.equal(await p.textContent('#printerModelName'),'Creator 5 Pro');
   assert.equal(await p.locator('.brand h1').innerText(),'Nexo');
   assert.equal(await p.title(),'Nexo Print Control — Community Edition');
   assert.equal(await p.locator('#heads .head').count(),4);
   assert.match(await p.locator('#heads .active').textContent(),/T3 229/);
   await p.locator('#controlsButton').click();
   assert.equal(await p.locator('[data-command]:not(:disabled)').count(),0);
   assert.match(await p.textContent('#controlStatus'),/Solo monitorización/);
   await p.locator('#closeControls').click();
   await p.selectOption('#printerSelect','SNTEST');
   assert.equal(await p.textContent('#printerModelName'),'AD5X');
   assert.equal(await p.title(),'Nexo Print Control — Community Edition');
   assert.equal(await p.locator('#heads').isHidden(),true);
   assert.equal(await p.textContent('#nozzleHead'),'');
   await p.selectOption('#printerSelect','SN3');
   assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));
   assert.deepEqual(errors,[]);
   if(width===1152&&process.env.PREVIEW)await p.screenshot({path:'fleet-preview.png'});
   console.log(width,'fleet browser PASS');await p.close();
  }
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
