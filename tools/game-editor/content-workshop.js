// Content authoring backed by WorkshopData and WorkshopRenderer on Android.
Object.assign(sections,{creatures:'몬스터 생성 · 출현',environment:'환경 개발실'});
let creatureSelection=null,creatureDraft=null,environmentWorld=0;
const workshopImageUrls=new Set();
const beforeContentRender=render;
render=function(){for(const url of workshopImageUrls)URL.revokeObjectURL(url);workshopImageUrls.clear();beforeContentRender();if(['creatures','impact','environment'].includes(section)){
  visualCleanup();visualCleanup=()=>{};
  const main=$('#main');for(const node of main.querySelectorAll('.grid,.workbench,.studio-tabs'))node.remove();
  if(section==='creatures')renderCreatureLab(main);
  if(section==='impact')renderEffectLab(main);
  if(section==='environment')renderEnvironmentLab(main);
}};
function workshopNumber(parent,label,value,low,high,step,callback){
  const row=field(label,value,v=>{if(!Number.isFinite(v)||v<low||v>high)throw Error(label+' 범위: '+low+'~'+high);callback(v);},step);
  const input=row.querySelector('input');input.min=low;input.max=high;input.setAttribute('aria-label',label);parent.append(row);return input;
}
function workshopSelect(parent,label,choices,value,callback){
  const row=make('label',undefined,'field'),select=make('select');select.setAttribute('aria-label',label);
  for(const [id,name]of choices)select.add(new Option(name,id));select.value=String(value);
  select.onchange=()=>{callback(select.value);changed();};row.append(make('span',label),select);parent.append(row);return select;
}
function workshopText(parent,label,value,max,callback){
  const row=make('label',undefined,'field'),input=make('input');input.value=value;input.maxLength=max;input.setAttribute('aria-label',label);
  input.oninput=()=>{callback(input.value);changed();};row.append(make('span',label),input);parent.append(row);return input;
}
function workshopPreview(parent){
  appApplyButton(parent);
  parent.append(make('p','위 적용 대상이 기본값인 내 거지 키우기면 실사용 앱에 저장·적용됩니다. 아래 화면 확인과 임시 미리보기는 검수 앱 전용입니다.','hint'));
  const live=make('section');live.append(make('h3','검수 앱의 실제 화면'));const image=make('img');image.alt='검수 앱에서 직접 렌더링한 현재 화면';image.style.cssText='display:none;width:100%;max-width:360px;height:auto;border:1px solid #46543d;border-radius:8px';live.append(image);parent.append(live);
  async function capture(){const r=await fetch('/api/screen?package=com.ssm.app.momentsqa',{headers:{'X-Editor-Token':token}});if(!r.ok){const j=await r.json();throw Error(j.error);}const blob=await r.blob();if(!live.isConnected)return;const url=URL.createObjectURL(blob);workshopImageUrls.add(url);image.src=url;image.style.display='block';}
  button(live,'실제 앱 화면 불러오기',()=>action(capture));
  button(live,'검수 앱에 현재 설정 미리보기',()=>action(async()=>{await request('/api/preview',config);await capture();status('검수 앱에 반영했습니다. 몬스터는 지정 월드의 다음 잡몹 생성부터, 환경은 해당 월드에서 확인하세요.');}));
  live.append(make('p','폰에서 검수 앱의 해당 월드를 열어주세요. 실제 화면은 버튼을 누를 때 갱신되며 다른 앱 화면은 가져오지 않습니다.','hint'));
}
function renderCreatureLab(main){
  nativeAssetToolbar(main);
  if(!nativeLoaded){main.append(make('p','앱 원본 몬스터를 읽고 있습니다.'));if(!nativeLoading)fetchNativeAssets().then(()=>{if(section==='creatures')render();}).catch(e=>status(e.message,true));return;}
  const templates=nativeAssets.monsters.filter(m=>m.id.startsWith('mob_'));
  if(!templates.length){main.append(make('p','앱 원본 몬스터를 먼저 동기화하세요.'));return;}
  config.visual.monsters??=[];const rows=config.visual.monsters;
  const layout=make('div',undefined,'native-layout'),catalog=card('앱 도트 기반 몬스터 공방'),editor=card('출현과 전투 설정');main.append(layout);layout.append(catalog,editor);
  function randomDraft(){const t=templates[Math.floor(Math.random()*templates.length)],tints=['#b2c784','#ba99cf','#a2c4d3','#efb0b8','#e9b36c'];return {id:'CUSTOM_M_'+Date.now().toString(36).toUpperCase()+'_'+Math.random().toString(36).slice(2,7).toUpperCase(),name:t.name+' 변종',template:t.id,world:t.world,enabled:true,tint:tints[Math.floor(Math.random()*tints.length)],hp:1,damage:1,speed:1,weight:1,scale:1};}
  creatureDraft??=randomDraft();
  button(catalog,'원본 도트로 랜덤 몬스터 생성',()=>{creatureDraft=randomDraft();creatureSelection=null;render();});
  catalog.append(make('p','새 몬스터는 초안으로 생성됩니다. 추가 버튼을 누른 뒤 저장하면 출현 목록에 등록됩니다.','hint'));
  const choose=make('select');choose.setAttribute('aria-label','편집할 생성 몬스터');choose.add(new Option('새 몬스터 초안',''));
  for(const m of rows)choose.add(new Option((m.enabled?'':'[획득·출현 중지] ')+m.name,m.id));choose.value=creatureSelection||'';choose.onchange=()=>{creatureSelection=choose.value||null;render();};catalog.append(choose);
  const m=rows.find(r=>r.id===creatureSelection)||creatureDraft;
  const canvas=visualCanvas(catalog,320,280,'생성 몬스터 원본 도트 미리보기'),ctx=canvas.getContext('2d');
  let image=null,disposed=false;
  function draw(){if(!image||disposed)return;const tiny=document.createElement('canvas');tiny.width=image.naturalWidth;tiny.height=image.naturalHeight;const tc=tiny.getContext('2d');tc.drawImage(image,0,0);const pixels=tc.getImageData(0,0,tiny.width,tiny.height),tint=[1,3,5].map(k=>parseInt(m.tint.slice(k,k+2),16));for(let i=0;i<pixels.data.length;i+=4){const d=pixels.data,sum=d[i]+d[i+1]+d[i+2];if(d[i+3]>0&&sum>190&&sum<715)for(let j=0;j<3;j++)d[i+j]=Math.floor((d[i+j]+tint[j])/2);}tc.putImageData(pixels,0,0);ctx.fillStyle='#192118';ctx.fillRect(0,0,320,280);ctx.imageSmoothingEnabled=false;const s=Math.min(240/tiny.width,220/tiny.height)*Math.min(m.scale,1.3);ctx.drawImage(tiny,160-tiny.width*s/2,250-tiny.height*s,tiny.width*s,tiny.height*s);}
  function load(){const t=templates.find(t=>t.id===m.template);if(!t)return;const img=new Image();img.onload=()=>{image=img;draw();};img.src='/assets/'+t.file;}
  visualCleanup=()=>{disposed=true;};
  workshopText(editor,'몬스터 이름',m.name,40,v=>m.name=v);
  workshopSelect(editor,'원본 몬스터',templates.map(t=>[t.id,t.name]),m.template,v=>{m.template=v;load();});
  workshopSelect(editor,'출현 월드',Array.from({length:10},(_,i)=>[i,'월드 '+(i+1)]),m.world,v=>{m.world=Number(v);render();});
  colorField(editor,'변종 색상',m.tint,v=>{m.tint=v;draw();});
  workshopNumber(editor,'몬스터 크기 / 배',m.scale,.25,4,.05,v=>{m.scale=v;draw();});
  for(const [k,n]of [['hp','원본 대비 체력 / 배'],['damage','원본 대비 공격력 / 배'],['speed','원본 대비 이동속도 / 배']])workshopNumber(editor,n,m[k],.1,10,.1,v=>m[k]=v);
  workshopNumber(editor,'출현 가중치',m.weight,.1,20,.1,v=>{m.weight=v;refreshChance();});
  const chance=make('p',undefined,'hint');editor.append(chance);
  function refreshChance(){let total=3+rows.filter(r=>r.enabled&&r.world===m.world&&r.id!==m.id).reduce((sum,r)=>sum+r.weight,0)+(m.enabled?m.weight:0);chance.textContent='잡몹 출현 비중: '+(m.enabled?100*m.weight/total:0).toFixed(2)+'% · 기본 잡몹 전체 가중치3 유지 · 보스/중간보스는 유지';}refreshChance();
  workshopSelect(editor,'출현 상태',[[true,'출현 허용'],[false,'출현 중지']],m.enabled,v=>{m.enabled=v==='true';refreshChance();});
  if(!creatureSelection)button(editor,'이 몬스터를 출현 목록에 추가',()=>{if(!m.name.trim()){status('몬스터 이름을 입력하세요.',true);return;}if(rows.length>=60){status('생성 몬스터는 최대60종입니다.',true);return;}rows.push(structuredClone(m));creatureSelection=m.id;creatureDraft=null;changed();render();});
  else button(editor,'선택 몬스터의 출현 중지',()=>{m.enabled=false;changed();render();});
  workshopPreview(editor);
  catalog.append(make('p','앱의 잡몹30종 템플릿과 기존 4프레임 애니메이션을 사용합니다. 색상 변종 생성이며 새로운 골격·AI 그림 생성은 아닙니다. 중지한 몬스터 ID는 유지합니다. 미리보기는 정지 프레임이며 실제 크기는 앱의 정수 도트 배율로 결정됩니다.','hint'));load();
}
function renderEffectLab(main){
  const layout=make('div',undefined,'native-layout'),preview=card('타격 이펙트 개발실'),editor=card('앱 타격에 적용');layout.append(preview,editor);main.append(layout);
  const fx=config.visual.effect,canvas=visualCanvas(preview,480,300,'타격 패턴 반복 미리보기'),ctx=canvas.getContext('2d');
  workshopSelect(editor,'타격 패턴',[['native','원래 종별 타격'],['ring','픽셀 링'],['burst','픽셀 입자 폭발'],['cross','교차 베기']],fx.pattern||'native',v=>fx.pattern=v);
  colorField(editor,'타격 색상',fx.color,v=>fx.color=v);
  workshopNumber(editor,'지속 시간 / 초',fx.duration,.1,3,.05,v=>fx.duration=v);
  workshopNumber(editor,'효과 크기 / 배',fx.size??1,.25,3,.05,v=>fx.size=v);
  workshopNumber(editor,'입자 수',fx.particles??8,0,24,1,v=>{if(!Number.isInteger(v))throw Error('입자 수는 정수입니다.');fx.particles=v;});
  workshopPreview(editor);
  preview.append(make('p','새 패턴은 앱의 물리 타격 이펙트 풀에 적용됩니다. 피해량·판정·기존 필살기 연출은 변경하지 않습니다. 원래 종별 타격을 선택하면 기존 도형으로 돌아갑니다. 웹 미리보기는 패턴 도식입니다.','hint'));
  let frame,start=performance.now();function draw(now){const p=((now-start)/1000%(fx.duration+.5))/fx.duration,size=(fx.size??1)*2,r=(5+p*28)*size;
    ctx.fillStyle='#151c15';ctx.fillRect(0,0,480,300);ctx.fillStyle=fx.color;ctx.globalAlpha=Math.max(0,1-p);
    function dot(x,y){ctx.fillRect(240+x-size,150+y-size,2*size,2*size);}
    if(p<=1){if(fx.pattern==='ring'){for(let i=0;i<24;i++)dot(Math.cos(i*Math.PI/12)*r,Math.sin(i*Math.PI/12)*r);}else if(fx.pattern==='cross'){for(let i=-8;i<=8;i++){dot(i*r/8,i*r/8);dot(i*r/8,-i*r/8);}}else if(!fx.pattern||fx.pattern==='native'){ctx.strokeStyle=fx.color;ctx.lineWidth=4;ctx.beginPath();ctx.arc(240,150,r,-1,1);ctx.stroke();}for(let i=0;i<(fx.particles??8);i++){let a=i*2*Math.PI/(fx.particles??8);dot(Math.cos(a)*r,Math.sin(a)*r+p*p*10*size);}}
    ctx.globalAlpha=1;frame=requestAnimationFrame(draw);
  }frame=requestAnimationFrame(draw);visualCleanup=()=>cancelAnimationFrame(frame);
}
function renderEnvironmentLab(main){
  const layout=make('div',undefined,'native-layout'),preview=card('월드 환경 개발실'),editor=card('월드별 설정');layout.append(preview,editor);main.append(layout);
  const themes=config.visual.themes;let t=themes.find(t=>t.world===environmentWorld),draft=t||{world:environmentWorld,top:'#7fb9db',bottom:'#eef4e6'};
  function set(k,v){if(!t){t=draft;themes.push(t);}t[k]=v;}
  workshopSelect(editor,'환경 월드',Array.from({length:10},(_,i)=>[i,'월드 '+(i+1)]),environmentWorld,v=>{environmentWorld=Number(v);render();});
  colorField(editor,'하늘 위쪽',draft.top,v=>set('top',v));colorField(editor,'하늘 아래쪽',draft.bottom,v=>set('bottom',v));
  for(const [k,n,fallback]of [['grass','지면 색상','#607b49'],['earth','흙 색상','#785437'],['water','물 색상','#4da2d1']])colorField(editor,n,draft[k]||fallback,v=>set(k,v));
  workshopSelect(editor,'날씨',[['none','없음'],['rain','비'],['snow','눈'],['embers','불씨']],draft.weather||'none',v=>set('weather',v));
  workshopNumber(editor,'날씨 밀도',draft.weatherAmount??.5,0,1,.05,v=>set('weatherAmount',v));
  workshopNumber(editor,'날씨 속도 / 배',draft.weatherSpeed??1,.25,3,.05,v=>set('weatherSpeed',v));
  button(editor,'맵 소품 배치로 이동',()=>{selectedMapWorld=environmentWorld;section='maps';render();});
  button(editor,'이 월드 환경 초기화',()=>{let i=themes.indexOf(t);if(i>=0)themes.splice(i,1);changed();render();});workshopPreview(editor);
  const cv=visualCanvas(preview,480,300,'환경 날씨 미리보기'),ctx=cv.getContext('2d');let frame;
  function draw(now){let gradient=ctx.createLinearGradient(0,0,0,300);gradient.addColorStop(0,draft.top);gradient.addColorStop(1,draft.bottom);ctx.fillStyle=gradient;ctx.fillRect(0,0,480,300);ctx.fillStyle=draft.grass||'#607b49';ctx.fillRect(0,260,480,8);ctx.fillStyle=draft.earth||'#785437';ctx.fillRect(0,268,480,32);ctx.fillStyle=draft.water||'#4da2d1';ctx.fillRect(330,263,75,12);ctx.fillStyle=draft.weather==='rain'?'#9dcbe9':draft.weather==='snow'?'#eff7ff':'#ffb46b';
    if(draft.weather&&draft.weather!=='none')for(let i=0;i<Math.floor(64*(draft.weatherAmount??.5));i++){let time=now/1000,speed=draft.weatherSpeed??1,x=((i*173.3+Math.sin(time*.6+i)*18)%480+480)%480,movement=time*speed*(draft.weather==='rain'?160:28),y=((i*97.7+(draft.weather==='embers'?-movement:movement))%300+300)%300;ctx.fillRect(x,y,draft.weather==='rain'?1:2,draft.weather==='rain'?7:2);}frame=requestAnimationFrame(draw);
  }frame=requestAnimationFrame(draw);visualCleanup=()=>cancelAnimationFrame(frame);
  preview.append(make('p','날씨는 실제 월드 렌더링에 최대64개 입자로 적용됩니다. 하늘은 낮 배경, 지면·흙·물 색상은 시간대의 조명을 유지하며 반영됩니다. 맵 소품 배치에서 나무·수정·랜턴을 추가하고 이동할 수 있습니다. 거래 기록으로 생기는 지형 형상은 유지합니다. 웹 화면은 배치 도식입니다.','hint'));
}
