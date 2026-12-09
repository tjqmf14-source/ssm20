(function(root){
function rebalanceRates(current,locks,index,percent,random=Math.random){
 if(!Number.isInteger(index)||index<0||index>4||!Number.isFinite(percent)||percent<0||percent>100)throw Error('확률은 0~100%입니다.');
 const total=1000000,result=current.map(n=>Math.round(n*total));result[index]=Math.round(percent/100*total);
 const fixed=[0,1,2,3,4].filter(i=>i===index||locks[i]),free=[0,1,2,3,4].filter(i=>i!==index&&!locks[i]);let left=total-fixed.reduce((s,i)=>s+result[i],0);
 if(left<0)throw Error('고정된 확률의 합계가 100%를 초과합니다. 다른 등급의 고정을 해제하세요.');
 if(!free.length){if(left!==0)throw Error('배분할 등급이 없습니다. 다른 등급의 고정을 하나 이상 해제하세요.');return result.map(n=>n/total);}
 const weights=free.map(()=>-Math.log(Math.max(.000001,1-random()))),sum=weights.reduce((a,b)=>a+b,0);const available=left;
 free.forEach((i,k)=>{let n=k===free.length-1?left:Math.min(left,Math.floor(available*(sum?weights[k]/sum:1/free.length)));result[i]=n;left-=n;});return result.map(n=>n/total);
}
function allocateRates(index,percent,random=Math.random){return rebalanceRates([.2,.2,.2,.2,.2],[false,false,false,false,false],index,percent,random);}
root.allocateRates=allocateRates;root.rebalanceRates=rebalanceRates;if(typeof module!=='undefined')module.exports={allocateRates,rebalanceRates};
})(typeof window!=='undefined'?window:globalThis);
