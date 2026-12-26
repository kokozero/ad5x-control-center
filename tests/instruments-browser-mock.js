// SPDX-License-Identifier: GPL-3.0-only
document.addEventListener("DOMContentLoaded",()=>setTimeout(()=>{
 const ck=(x,msg)=>{if(!x)throw Error(msg);};
 $("closeWorkshop").click();
 ck($("finishTime").textContent!=="—","ETA");
 $("languageButton").value="en";$("languageButton").dispatchEvent(new Event("change"));ck(document.documentElement.lang==="en"&&testLang==="en","language persists");
 ck($("controlsButton").textContent==="Controls"&&$("jobState").textContent==="Printing","English dashboard");
 $("instrumentButton").click();ck($("instrumentView").hidden===false&&testView==="instrument","large view");
 ck($("bigProgress").textContent==="42 %","large progress");
 snapshotState="pause";applySnapshot(JSON.parse(NativePanel.getSnapshot()));ck($("bigFinish").textContent==="—","paused no ETA");
 connected=false;applySnapshot(JSON.parse(NativePanel.getSnapshot()));ck($("bigProgress").textContent==="—"&&$("bigNozzle").textContent==="—","offline data cleared");
 connected=true;snapshotState="printing";applySnapshot(JSON.parse(NativePanel.getSnapshot()));
 $("instrumentButton").click();ck(testView==="normal"&&$("instrumentView").hidden,"back to normal");
 savedWorkshop.spools[0].g=50;loadWorkshop();ck($("filamentStatus").classList.contains("warning"),"stock warning");
 $("filamentStatus").click();ck($("workshop").open&&activeTab==="check","stock check dialog");
 const inp=$("checkRows").querySelector("input");inp.value="100";inp.dispatchEvent(new Event("input"));
 ck($("checkResult").classList.contains("pending")&&$("checkSlotResult1").textContent.includes("Short by"),"check deficit English");
 $("clearCheck").click();ck($("checkResult").textContent.includes("Enter planned grams"),"check cleared");
 $("closeWorkshop").click();$("languageButton").value="es";$("languageButton").dispatchEvent(new Event("change"));ck(document.documentElement.lang==="es"&&$("controlsButton").textContent==="Controles","Spanish restored");
 document.body.setAttribute("data-v05-test","PASS");
},450));
