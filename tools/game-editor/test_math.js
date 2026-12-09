const assert=require('node:assert/strict');const {allocateRates}=require('./editor-math');
for(let i=0;i<5;i++)for(const percent of [0,1,1.2345,50,99.9999,100]){let r=allocateRates(i,percent);assert.equal(r.length,5);assert.ok(Math.abs(r.reduce((a,b)=>a+b,0)-1)<1e-12);assert.ok(Math.abs(r[i]-percent/100)<1e-6);assert.ok(r.every(x=>x>=0&&x<=1));}
for(const bad of [-1,101,NaN,Infinity])assert.throws(()=>allocateRates(4,bad));assert.notDeepEqual(allocateRates(4,1,()=>.2),allocateRates(4,1,(()=>{let n=0;return ()=>++n*.1})()));console.log('Rate allocation: 35 boundary/randomization checks passed');

const {rebalanceRates}=require('./editor-math');
let r=[.47,.3,.16,.06,.01],locks=[false,false,false,false,true];
for(let i=0;i<4;i++){r=rebalanceRates(r,locks,i,5);assert.equal(r[4],.01);assert.ok(Math.abs(r.reduce((a,b)=>a+b,0)-1)<1e-12);}
locks[3]=true;const fixed=r[3];r=rebalanceRates(r,locks,0,10);assert.equal(r[4],.01);assert.equal(r[3],fixed);
assert.throws(()=>rebalanceRates([.1,.1,.1,.1,.6],[false,false,false,false,true],0,50));
assert.throws(()=>rebalanceRates([.2,.2,.2,.2,.2],[true,true,true,true,true],0,30));
assert.deepEqual(rebalanceRates([.2,.2,.2,.2,.2],[true,true,true,true,true],0,20),[.2,.2,.2,.2,.2]);
assert.equal(rebalanceRates([.2,.2,.2,.2,.2],[false,false,false,false,true],4,1)[4],.01);
console.log('Locked rates: fixed legendary, multiple locks, overflow and all-lock checks passed');
