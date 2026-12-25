// SPDX-License-Identifier: GPL-3.0-only
const assert=require("node:assert/strict");
const {costs,stats,maintenanceHours}=require("../app/src/main/assets/workshop.js");
const result=costs(100,20,2,150,.25,2);
assert.equal(result.material,2);assert.equal(result.energy,.075);assert.equal(result.total,2.075);assert.equal(result.piece,1.0375);
assert.equal(costs("",20,2,150,.25,1),null);assert.equal(costs(100,20,2,150,.25,0),null);
const s=stats([{outcome:"completed",elapsed:3600,estimatedGrams:80},{outcome:"completed",elapsed:50},{outcome:"canceled",elapsed:30,estimatedGrams:12},{outcome:"unknown",elapsed:10}]);
assert.deepEqual(s,{done:2,canceled:1,unknown:1,seconds:3690,grams:80,coverage:1});
assert.equal(maintenanceHours({base:3600,prior:12},10800),14);
assert.equal(maintenanceHours({base:3600,prior:0},3600),0);
console.log("Costes, cobertura de estimaciones y mantenimiento: OK");
