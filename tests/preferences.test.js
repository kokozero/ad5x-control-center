// SPDX-License-Identifier: GPL-3.0-only
const assert=require("node:assert/strict");
const {validAppearance,DEFAULT_APPEARANCE}=require("../app/src/main/assets/preferences.js");
assert.deepEqual(validAppearance(null),DEFAULT_APPEARANCE);
assert.deepEqual(validAppearance({accent:"violet",swap:true,graph:false,slots:false}),{accent:"violet",swap:true,graph:false,slots:false});
assert.deepEqual(validAppearance({accent:"red<script>",swap:"true",graph:0,slots:null}),DEFAULT_APPEARANCE);
console.log("preferences.test.js PASS");
