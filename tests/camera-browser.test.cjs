// SPDX-License-Identifier: GPL-3.0-only
const {chromium}=require('playwright');
const assert=require('node:assert/strict');
const fs=require('node:fs'),path=require('node:path');
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.CHROMIUM||'/usr/bin/chromium'});
 try{
  const p=await browser.newPage({viewport:{width:360,height:740}}),errors=[];
  p.on('pageerror',e=>errors.push(e.message));
  p.on('request',r=>{if(/^https?:/.test(r.url()))errors.push(r.url())});
  await p.addInitScript({content:fs.readFileSync(path.join(__dirname,'native-mock.js'),'utf8').split('document.addEventListener("DOMContentLoaded"')[0]+
   `window.calls=[];window.stops=0;window.opens=0;
   NativePanel.requestCamera=id=>{calls.push(id);return true;};
   NativePanel.stopCamera=()=>stops++;
   NativePanel.openCamera=()=>opens++;
   NativePanel.getUiLanguage=()=>"en";`});
  await p.goto(require('node:url').pathToFileURL(path.resolve(__dirname,'../app/src/main/assets/index.html')).href);
  await p.locator('#workshopButton').click();
  await p.locator('[data-tab="camera"]').click();
  await p.locator('#toggleCamera').click();
  const id=await p.evaluate(()=>calls[0]);
  assert.ok(id);
  await p.evaluate(id=>cameraResult(id,"","La cámara respondió, pero no entregó una imagen JPEG válida."),id);
  assert.match(await p.locator('#cameraStatus').innerText(),/valid JPEG/);
  assert.equal(await p.evaluate(()=>cameraFailures),1);
  assert.equal(await p.locator('#cameraImage').isHidden(),true);
  await p.waitForTimeout(100);
  assert.equal(await p.evaluate(()=>calls.length),1);
  await p.locator('#toggleCamera').click();
  await p.locator('#toggleCamera').click();
  const id2=await p.evaluate(()=>calls.at(-1));
  assert.notEqual(id,id2);
  await p.evaluate(id=>{
   const c=document.createElement("canvas");c.width=2;c.height=2;
   cameraResult(id,c.toDataURL("image/jpeg"),"");
  },id2);
  assert.equal(await p.locator('#cameraImage').isVisible(),true);
  assert.equal(await p.evaluate(()=>cameraFailures),0);
  await p.locator('#openStream').click();
  assert.equal(await p.evaluate(()=>opens),1);
  assert.equal(await p.locator('#cameraImage').isHidden(),true);
  await p.locator('#toggleCamera').click();
  const id3=await p.evaluate(()=>calls.at(-1));
  await p.locator('#closeWorkshop').click();
  await p.evaluate(id=>cameraResult(id,"data:image/jpeg;base64,abc",""),id3);
  assert.equal(await p.locator('#cameraImage').isHidden(),true);
  await p.waitForFunction(()=>!cameraOn,null,{timeout:5000}); // the dialog's close event arrives on the next frame
  assert.ok(await p.evaluate(()=>stops>=3));
  assert.deepEqual(errors,[]);
  console.log("Camera browser PASS: localized diagnostics, backoff, image display, stop, browser handoff, stale callback");
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
