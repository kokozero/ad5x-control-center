// SPDX-License-Identifier: GPL-3.0-only
// Run with Node, Playwright and Chromium. No printer or network required.
const {chromium}=require('playwright');
const assert=require('node:assert/strict');
const {pathToFileURL}=require('node:url');
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.CHROMIUM || '/usr/bin/chromium'});
 try{
 for(const [width,height,lang] of [[1152,720,'es'],[360,740,'en'],[740,360,'es']]){
 const p=await browser.newPage({viewport:{width,height}});
 const errors=[];
 p.on('pageerror',e=>errors.push(e.message));
 p.on('request',r=>{if(/^https?:/.test(r.url()))errors.push(r.url())});
 await p.goto(pathToFileURL(require('path').resolve(__dirname,'../app/src/main/assets/index.html')).href);
 await p.evaluate(l=>I18n.set(l,false),lang);
 await p.locator('#helpButton').click({timeout:2200});
 assert.equal(await p.locator('#helpTitle').innerText(),lang==='es'?'Ayúdanos a mejorar':'Help us improve');
 assert(await p.locator('#helpDialog').evaluate(e=>e.scrollWidth<=e.clientWidth+1));
 await p.locator('[data-help=bug]').click();
 assert(await p.locator('#helpError').isVisible());
 await p.locator('#closeHelp').click();
 assert(!await p.locator('#helpDialog').isVisible());
 await p.addInitScript(()=>{window.calls=[];window.NativePanel={communityAction:k=>calls.push(k)};});
 await p.reload();
 await p.locator('#helpButton').click({timeout:2200});
 for(const k of ['bug','idea','share','contribute','project'])await p.locator('[data-help='+k+']').click({timeout:2000});
 assert.deepEqual(await p.evaluate(()=>calls),['bug','idea','share','contribute','project']);
 assert.deepEqual(errors,[]);
 console.log(width,lang,'PASS'); await p.close();
 }
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
