// SPDX-License-Identifier: GPL-3.0-only
const {chromium}=require('playwright');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const I=require('../app/src/main/assets/i18n.js');
const langs='es en zh fr de pt it ja pl nl ko'.split(' ');
for(const lang of langs.slice(1)){
 const dict=require('../app/src/main/assets/locales/'+lang+'.js');
 I.set(lang,false);
 for(const key of Object.keys(I.english)){
   assert.ok(dict[key] && !/^@\d+$/.test(dict[key]),lang+key);
   assert.equal(I.t(key),dict[key]);
 }
 assert.ok(I.nativeText('Respuesta HTTP 503. Comprueba la red local y el firmware.').includes('503'));
}
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.CHROMIUM||'/usr/bin/chromium'});
 try{
 for(const [width,height] of [[1152,720],[360,740],[740,360]]){
 const p=await browser.newPage({viewport:{width,height}});
 const errors=[];
 p.on('pageerror',e=>errors.push(e.message));
 p.on('request',r=>{if(/^https?:/.test(r.url()))errors.push(r.url())});
 await p.addInitScript({content:fs.readFileSync(__dirname+'/native-mock.js','utf8').split('document.addEventListener("DOMContentLoaded"')[0]+
 ';NativePanel.getUiLanguage=()=>sessionStorage.lang||"en";NativePanel.setUiLanguage=v=>sessionStorage.lang=v;'});
 await p.goto(require('node:url').pathToFileURL(require('path').resolve(__dirname,'../app/src/main/assets/index.html')).href);
 for(const lang of langs){
  I.set(lang,false);
  await p.selectOption('#languageButton',lang);
  await p.reload();
  assert.equal(await p.inputValue('#languageButton'),lang);
  assert.equal(await p.textContent('#helpTitle'),I.t('Ayúdanos a mejorar'));
  assert.equal(await p.locator('.brand h1').innerText(),'Nexo');
  assert.equal(await p.title(),'Nexo Print Control — Community Edition');
  assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1),lang+' '+width);
  assert.deepEqual(errors,[]);
 }
 console.log(width,'11 languages PASS');
 await p.close();
 }
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
