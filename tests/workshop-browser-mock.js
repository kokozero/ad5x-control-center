// SPDX-License-Identifier: GPL-3.0-only
document.addEventListener("DOMContentLoaded",()=>setTimeout(()=>{
  const check=(b,m)=>{if(!b)throw Error(m)};
  const select=x=>document.querySelector('[data-tab="'+x+'"]').click();
  check($("workshop").open,"workshop open");
  select("cost");$("importCost").click();check(Number($("costGrams").value)===83.5,"cost imported");$("costForm").requestSubmit();check(savedWorkshop.cost.grams===83.5,"cost save");
  select("spools");$("spoolName").value="TPU gris";$("spoolMaterial").value="TPU";$("spoolGrams").value=750;$("spoolPrice").value=30;$("spoolSlot").value="4";$("spoolForm").requestSubmit();check(savedWorkshop.spools.length===3,"spool added");
  window.prompt=()=>"50";$("spoolRows").lastElementChild.querySelector("button").click();check(savedWorkshop.spools[2].g===700,"spool subtracted");
  select("profiles");$("profilePLAn").value=215;$("profilesForm").requestSubmit();check(savedWorkshop.profiles.PLA.n===215,"profile persisted");
  select("maintenance");$("maintLimit").value=500;$("maintPrior").value=50;$("maintForm").requestSubmit();check(savedWorkshop.maintenance.limit===500,"maintenance persisted");
  snapshotState="ready";applySnapshot(JSON.parse(NativePanel.getSnapshot()));$("maintenanceDone").click();check(savedWorkshop.maintenance.base===7780,"maintenance reset");
  $("closeWorkshop").click();$("controlsButton").click();check(document.querySelector('[data-command="PLA"] span').textContent.includes("215"),"profile label");
  const calls=[];NativePanel.sendControl=(sn,a,...rest)=>{calls.push(a);return "";};
  document.querySelector('[data-command="PLA"]').click();check(calls[0]==="PLA:215:50","custom temperature action");
  snapshotState="printing";applySnapshot(JSON.parse(NativePanel.getSnapshot()));$("speedInput").value=110;document.querySelector('[data-command="SPEED"]').click();check(calls[1]==="SPEED:110","speed action");
  $("fanInput").value=55;document.querySelector('[data-command="FAN"]').click();check(calls[2]==="FAN:55","fan action");
  $("closeControls").click();$("workshopButton").click();select("spools");check(workshop.spools.length===3&&workshop.spools[2].g===700,"load saved spools");
  document.body.setAttribute("data-workshop-test","PASS");
},400));
