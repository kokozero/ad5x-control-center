// SPDX-License-Identifier: GPL-3.0-only
document.addEventListener("DOMContentLoaded",()=>setTimeout(()=>{
  const ck=(ok,msg)=>{if(!ok)throw Error(msg);};
  ck(testUpdateChecks===0&&!testAutoUpdates,"no online check by default");
  $("appearanceButton").click();ck($("appearanceDialog").open,"appearance dialog");
  document.querySelector('.accent-option[data-accent="violet"]').click();
  ck(testAppearance.accent==="violet"&&document.body.dataset.accent==="violet","accent saved");
  $("swapColumns").click();ck(testAppearance.swap&&document.body.dataset.swap==="true","swap saved");
  $("showGraph").click();$("showSlots").click();
  ck(!testAppearance.graph&&!testAppearance.slots,"preferences saved");
  ck(getComputedStyle($("chart")).display==="none"&&getComputedStyle($("slots")).display==="none","details hidden");
  ck(getComputedStyle($("filamentStatus")).display!=="none"&&getComputedStyle($("controlsButton")).display!=="none"&&$("nozzle").textContent!=="—","essential data and warning present");
  $("doneAppearance").click();$("instrumentButton").click();
  ck(!$("instrumentView").hidden&&$("bigProgress").textContent==="42 %","large view works");
  $("instrumentButton").click();$("appearanceButton").click();$("resetAppearance").click();
  ck(testAppearance.accent==="mint"&&!testAppearance.swap&&testAppearance.graph&&testAppearance.slots,"reset default");
  $("doneAppearance").click();$("updatesButton").click();
  $("checkNow").click();ck(testManualChecks===1&&testUpdateStatus==="available"&&!testAutoUpdates,"manual lookup without opting in");
  ck($("updateStatus").textContent.includes("v0.7.0-ce.1")&&!$("updatesButton").classList.contains("available"),"manual status, no opt-in badge");
  $("autoUpdates").click();ck(testAutoUpdates&&$("updatesButton").classList.contains("available"),"opt-in and update badge");
  $("openReleases").click();ck(testOpenReleases===1,"explicit navigation");
  $("autoUpdates").click();ck(!testAutoUpdates&&!$("updatesButton").classList.contains("available"),"opt-out");
  const calls=testUpdateChecks;preferencesVisibility(false);tryUpdateCheck(true);ck(testUpdateChecks===calls,"no checks while hidden");preferencesVisibility(true);
  $("languageButton").value="en";$("languageButton").dispatchEvent(new Event("change"));ck($("closeUpdates").getAttribute("aria-label")==="Close updates"&&$("updateStatus").textContent.includes("Update available"),"English");
  $("closeUpdates").click();
  document.body.setAttribute("data-v06-test","PASS");
},450));
