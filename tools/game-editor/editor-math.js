(function(root){
function allocateRates(index,percent,random=Math.random){
 if(!Number.isInteger(index)||index<0||index>4||!Number.isFinite(percent)||percent<0||percent>100)throw Error('확률은 0~100%입니다.');
 const total=1000000,fixed=Math.round(percent/100*total),others=[0,1,2,3,4].filter(i=>i!==index),weights=others.map(()=>-Math.log(Math.max(.000001,1-random()))),sum=weights.reduce((a,b)=>a+b,0)||1;
 let result=[0,0,0,0,0],left=total-fixed;result[index]=fixed;
 others.forEach((i,k)=>{let n=k===3?left:Math.min(left,Math.floor((total-fixed)*weights[k]/sum));result[i]=n;left-=n;});return result.map(n=>n/total);
}
root.allocateRates=allocateRates;if(typeof module!=='undefined')module.exports={allocateRates};
})(typeof window!=='undefined'?window:globalThis);
