// SPDX-License-Identifier: GPL-3.0-only
const {chromium}=require('playwright');
const assert=require('node:assert/strict');
const {pathToFileURL}=require('node:url');
const I=require('../app/src/main/assets/i18n.js');
I.set('zh',false);
for(const k of Object.keys(I.english))assert.ok(I.chinese[k],k);
assert.equal(I.nativeText("Pausar · confirmado por lectura de estado."),"暂停 · 已通过状态读数确认。");
assert.equal(I.nativeText('Respuesta HTTP 503. Comprueba la red local y el firmware.'),'HTTP 响应 503。请检查局域网和固件。');
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.CHROMIUM || '/usr/bin/chromium'});
 try{
 for(const [width,height] of [[1152,720],[360,740],[740,360]]){
 const p=await browser.newPage({viewport:{width,height}});
 const errors=[];
 p.on('pageerror',e=>errors.push(e.message));
 p.on('request',r=>{if(/^https?:/.test(r.url()))errors.push(r.url())});
 p.setDefaultTimeout(2500);
 await p.addInitScript({content:require('node:fs').readFileSync(__dirname+'/native-mock.js','utf8').split('document.addEventListener("DOMContentLoaded"')[0]});
 await p.goto(pathToFileURL(require('path').resolve(__dirname,'../app/src/main/assets/index.html')).href);

 for(const [lang,title] of [['zh','帮助我们改进'],['en','Help us improve'],['es','Ayúdanos a mejorar'],['zh','帮助我们改进']]){
   await p.selectOption('#languageButton',lang);
   assert.equal(await p.locator('#helpTitle').textContent(),title);
 }
 await p.waitForTimeout(300);
 assert.equal(await p.evaluate(()=>NativePanel.getUiLanguage()),'zh');
 if(process.env.PREVIEW){
   await p.screenshot({path:'../zh'+width+'.png'});
   if(width===1152)console.log(await p.evaluate(()=>Array.from(document.querySelectorAll('body *:not(script,pre,style)')).flatMap(e=>Array.from(e.childNodes).filter(n=>n.nodeType===3&&/[a-z]{3,}/i.test(n.textContent)).map(n=>n.textContent.trim())).slice(0,55)));
 }
 assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1),true);
 await p.locator('#helpButton').click();
 assert.equal(await p.locator('[data-help=bug]').textContent(),'报告问题');
 await p.locator('#closeHelp').click();
 await p.locator('#settingsButton').click();
 assert.equal(await p.locator('#settings h2').textContent(),'连接打印机');
 assert.deepEqual(errors,[]);
 console.log(width,'PASS');await p.close();
 }
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
