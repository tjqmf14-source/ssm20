"""Local-only SSM game editor. Standard library only; Python 3.10+."""
import argparse, copy, json, os, re, secrets, shutil, subprocess, threading, time, shlex, tarfile, io
from urllib.parse import urlsplit, parse_qs
from pathlib import Path
from http.server import ThreadingHTTPServer, BaseHTTPRequestHandler
ROOT = Path(__file__).resolve().parents[2]
CONFIG = ROOT / "app/src/main/assets/game-data.json"
HISTORY = ROOT / ".local-game-editor/history"
WEB = Path(__file__).parent
TOKEN = secrets.token_urlsafe(32)
LOCK = threading.Lock()
KEYS = {"gacha.single", "gacha.ten", "gacha.pity", "enemy.hp", "enemy.attack", "rewards.coins", "idle.cap", "recovery.seconds"}
PAGES = {"HOME", "TRANSACTIONS", "ANALYSIS", "ADVENTURE", "SHOP", "SETTINGS"}
def validate(c):
    def require(ok, message):
        if not ok: raise ValueError(message)
    def numeric(v, lo, hi): return type(v) in (int, float) and lo <= v <= hi
    require(isinstance(c, dict) and c.get("schemaVersion") == 1, "설정 형식 버전은 1이어야 합니다")
    require(type(c.get("revision")) is int and c["revision"] >= 1, "revision은 양의 정수입니다")
    locks=c.get("rateLocks",[False]*5)
    require(isinstance(locks,list) and len(locks)==5 and all(type(x) is bool for x in locks),"확률 고정 상태 오류")
    v = c.get("values", {})
    require(set(v) == KEYS, "지원하지 않거나 누락된 수치 항목입니다")
    for k,n in v.items(): require(numeric(n, .001, 1000000), k + " 범위 오류")
    for k in ("gacha.single", "gacha.ten", "gacha.pity"): require(type(v[k]) is int and v[k] >= 1, k + "는 양의 정수입니다")
    for key,size,hi in (("starCosts",5,9999),("starPower",6,100),("rates",5,1)):
        a=c.get(key,[]); require(isinstance(a,list) and len(a)==size, key+" 개수 오류")
        require(all(numeric(n,0 if key=="rates" else .001,hi) for n in a),key+" 범위 오류")
    require(all(type(n) is int and n>0 for n in c["starCosts"]),"조각 수량은 양의 정수입니다")
    require(c["starPower"]==sorted(c["starPower"]),"성급 배율은 순서대로 증가해야 합니다")
    require(abs(sum(c["rates"])-1)<.00001,"가챠 확률 합계는 100%여야 합니다")
    require(type(c.get("useCustomRates")) is bool,"확률 사용 여부 오류")
    require(not any(locks) or c["useCustomRates"],"고정 확률은 직접 설정한 확률 사용을 켜야 합니다")
    require(len(c.get("navigation",[]))==6 and set(c["navigation"])==PAGES,"탭 6개를 중복 없이 모두 배치하세요")
    require(isinstance(c.get("prices"),dict) and len(c["prices"])<=1000,"가격 목록 오류")
    for k,n in c["prices"].items(): require(re.fullmatch(r"[a-zA-Z0-9_]{1,64}",k) and type(n) is int and 0<=n<=1000000,"가격 범위 오류")
    rows=c.get("animals",[]); require(isinstance(rows,list) and 1<=len(rows)<=1000,"캐릭터는 1~1000개입니다")
    ids=set()
    for a in rows:
        require(isinstance(a,dict),"캐릭터 형식 오류")
        i=a.get("id",""); require(isinstance(i,str) and re.fullmatch(r"[A-Z0-9_]{1,64}",i) and i not in ids,"캐릭터 ID 중복 또는 형식 오류")
        ids.add(i); require(isinstance(a.get("name"),str) and 1<=len(a["name"].strip())<=80,"캐릭터 이름 오류")
        require(type(a.get("world")) is int and 0<=a["world"]<=10,"월드는 0~10입니다")
        require(type(a.get("enabled")) is bool,"캐릭터 사용 여부 오류")
    bundled=json.loads(CONFIG.read_text(encoding="utf-8"))
    # Existing IDs survive archival; saved collections remain resolvable.
    base_ids=set(re.findall(r'sp\("([A-Z0-9_]+)"', (ROOT/"app/src/main/java/com/ssm/app/AnimalCatalog.java").read_text(encoding="utf-8")))
    require(base_ids.issubset(ids),"기존 캐릭터는 삭제 대신 획득 중지를 사용하세요")
    for a in rows:
        if a["id"] not in base_ids: require(a.get("template") in base_ids,"추가 캐릭터의 원본 템플릿을 선택하세요")
    require(any(a["enabled"] for a in rows),"최소 한 캐릭터를 활성화하세요")
    overrides=c.get("uiOverrides",{})
    require(isinstance(overrides,dict) and len(overrides)<=200,"화면 편집은 최대200개입니다")
    for key,o in overrides.items():
        require(re.fullmatch(r"(HOME|TRANSACTIONS|ANALYSIS|ADVENTURE|SHOP|SETTINGS):0(\.[0-9]+)*",key) and isinstance(o,dict),"화면 요소 키 오류")
        require(isinstance(o.get("kind"),str) and len(o["kind"])<=80,"화면 요소 종류 오류")
        for k in ("x","y","scale","textSize"):
            if k in o:require(numeric(o[k],.25 if k=="scale" else 8 if k=="textSize" else -500,3 if k=="scale" else 48 if k=="textSize" else 500),"화면 편집 범위 오류")
        if "text" in o:require(isinstance(o["text"],str) and len(o["text"])<=80,"표시 문구 오류")
        if "color" in o:require(isinstance(o["color"],str) and re.fullmatch(r"#[0-9a-fA-F]{6}",o["color"]),"글자 색상 오류")
    visual=c.get("visual")
    if visual is not None:
        require(isinstance(visual,dict) and numeric(visual.get("monsterScale"),.25,4),"몬스터 크기는 0.25~4입니다")
        def color(x):return isinstance(x,str) and re.fullmatch(r"#[0-9a-fA-F]{6}",x)
        sizes=visual.get("monsterScales",{})
        require(isinstance(sizes,dict) and len(sizes)<=50,"몬스터 크기 목록 오류")
        for key,n in sizes.items():require(re.fullmatch(r"(mob_[0-9]_[0-2]|mid_[0-9]|boss_[0-9])",key) and numeric(n,.25,4),"몬스터 개별 크기 오류")
        fx=visual.get("effect",{});require(color(fx.get("color")) and numeric(fx.get("duration"),.1,3),"이펙트 색상/시간 오류")
        require(fx.get("pattern","native") in ("native","ring","burst","cross") and numeric(fx.get("size",1),.25,3) and type(fx.get("particles",8)) is int and 0<=fx.get("particles",8)<=24,"이펙트 패턴/크기/입자 오류")
        monsters=visual.get("monsters",[])
        require(isinstance(monsters,list) and len(monsters)<=60,"사용자 몬스터는 최대60종입니다")
        monster_ids=set()
        for m in monsters:
            require(isinstance(m,dict) and isinstance(m.get("id"),str) and re.fullmatch(r"CUSTOM_M_[A-Z0-9_]{1,48}",m["id"]) and m["id"] not in monster_ids,"사용자 몬스터 ID 오류")
            monster_ids.add(m["id"])
            require(isinstance(m.get("template"),str) and re.fullmatch(r"mob_[0-9]_[0-2]",m["template"]),"잡몹 원본 템플릿 오류")
            require(isinstance(m.get("name"),str) and 1<=len(m["name"].strip()) and len(m["name"])<=40 and type(m.get("world")) is int and 0<=m["world"]<=9 and type(m.get("enabled")) is bool,"몬스터 이름/월드/사용 상태 오류")
            require(all(numeric(m.get(k,1),.1,10) for k in ("hp","damage","speed")) and numeric(m.get("weight",1),.1,20) and numeric(m.get("scale",1),.25,4) and color(m.get("tint")),"몬스터 능력치/색상 오류")
        themes=visual.get("themes",[]);objects=visual.get("objects",[])
        require(isinstance(themes,list) and len(themes)<=10 and isinstance(objects,list) and len(objects)<=100,"맵 최대 개수 오류")
        worlds=set()
        for t in themes:
            require(type(t.get("world")) is int and 0<=t["world"]<=9 and t["world"] not in worlds and color(t.get("top")) and color(t.get("bottom")),"맵 테마 오류");worlds.add(t["world"])
            require(t.get("weather","none") in ("none","rain","snow","embers") and numeric(t.get("weatherAmount",.5),0,1) and numeric(t.get("weatherSpeed",1),.25,3),"월드 날씨 오류")
            require(all(color(t[k]) for k in ("grass","earth","water") if k in t),"지형 색상 오류")
        for o in objects:require(type(o.get("world")) is int and 0<=o["world"]<=9 and o.get("type") in ("tree","crystal","lantern") and numeric(o.get("x"),0,1) and numeric(o.get("y"),0,200) and numeric(o.get("scale"),.25,4),"맵 소품 범위 오류")
    for a in rows:
        if "pixels" in a:
            require(isinstance(a["pixels"],list) and 8<=len(a["pixels"])<=96,"도트 높이는8~96입니다")
            width=len(a["pixels"][0]) if isinstance(a["pixels"][0],str) else 0
            require(8<=width<=96 and all(isinstance(row,str) and len(row)==width and re.fullmatch(r"[0-9a-f]+",row) for row in a["pixels"]),"도트 크기/색상 인덱스 오류")
            require(isinstance(a.get("palette"),list) and 2<=len(a["palette"])<=16 and all(isinstance(col,str) and re.fullmatch(r"#[0-9a-fA-F]{6}",col) for col in a["palette"]),"팔레트2~16색 오류")
            require(all(int(k,16)<len(a["palette"]) for row in a["pixels"] for k in row),"팔레트 인덱스 오류")
    return c

def atomic(path, data):
    path.parent.mkdir(parents=True,exist_ok=True)
    tmp=path.with_suffix(".tmp"); tmp.write_text(json.dumps(data,ensure_ascii=False,indent=2)+"\n",encoding="utf-8"); os.replace(tmp,path)
def save(c):
    validate(c)
    old=json.loads(CONFIG.read_text(encoding="utf-8")); HISTORY.mkdir(parents=True,exist_ok=True)
    atomic(HISTORY/(str(time.time_ns())+".json"),old)
    c=copy.deepcopy(c);c["revision"]=old["revision"]+1;atomic(CONFIG,c);return c

def adb_path():
    found=shutil.which("adb")
    if found:return found
    for sdk in [os.environ.get("ANDROID_HOME",""),os.environ.get("ANDROID_SDK_ROOT",""),str(Path.home()/"AppData/Local/Android/Sdk"),str(Path.home()/"Library/Android/sdk"),"C:/actions-runner-ssm/android-sdk"]:
        p=Path(sdk)/"platform-tools"/("adb.exe" if os.name=="nt" else "adb")
        if p.is_file(): return str(p)
    raise ValueError("ADB를 찾지 못했습니다. ANDROID_HOME에 Android SDK 경로를 지정하세요")
def command(args,**kwargs):
    r=subprocess.run(args,stdout=subprocess.PIPE,stderr=subprocess.PIPE,timeout=30,**kwargs)
    if r.returncode:raise ValueError((r.stderr or r.stdout).decode("utf-8",errors="replace")[:1000])
    return r.stdout

def confirmed_config(config,state):
    v=config.get("visual",{})
    workshop=bool(v.get("monsters")) or any(k in v.get("effect",{}) for k in ("pattern","size","particles")) or any(any(k in t for k in ("weather","weatherAmount","weatherSpeed","grass","earth","water")) for t in v.get("themes",[]))
    return state.get("applied") and state.get("revision")==config["revision"] and state.get("visualVersion")==1 and (not workshop or state.get("workshopVersion")==1)

def apply(package):
    if package not in ("com.ssm.app","com.ssm.app.momentsqa"):raise ValueError("허용되지 않은 앱입니다")
    adb=adb_path(); devices=command([adb,"devices"]).decode().splitlines()[1:]
    ready=[s.split()[0] for s in devices if len(s.split())==2 and s.split()[1]=="device"]
    if len(ready)!=1:raise ValueError("잠금 해제·USB 디버깅 승인된 휴대폰을 한 대만 연결하세요")
    prefix=[adb,"-s",ready[0]]
    command(prefix+["shell", "run-as",package,"pwd"])
    raw=CONFIG.read_bytes(); config=json.loads(raw);validate(config)
    remote="mkdir -p files && cat > files/game-data.json.tmp && { test ! -f files/game-data.json || cp files/game-data.json files/game-data.previous.json; } && mv files/game-data.json.tmp files/game-data.json"
    command(prefix+["shell", "run-as "+package+" sh -c "+shlex.quote(remote)],input=raw)
    command(prefix+["shell","am","force-stop",package]);command(prefix+["shell","am","start","-n",package+"/com.ssm.app.MainActivity"])
    confirmed=False
    for _ in range(12):
        try:
            state=json.loads(command(prefix+["shell","run-as",package,"cat","files/game-data-status.json"]))
            if confirmed_config(config,state):confirmed=True;break
        except (ValueError,subprocess.SubprocessError):pass
        time.sleep(.25)
    if not confirmed:raise ValueError("설정은 전달했지만 앱의 적용 확인을 받지 못했습니다. 최신 설정 로더 APK인지 확인하세요.")
    return {"message":"앱에서 설정 적용을 확인했습니다. 거래 데이터는 변경하지 않았습니다.","revision":config["revision"]}


def sync_assets():
    adb=adb_path();raw=command([adb,"exec-out","run-as","com.ssm.app.momentsqa","tar","-cf","-","-C","files/editor-assets","."])
    if len(raw)>20_000_000:raise ValueError("원본 에셋 최대 용량 초과")
    assets=WEB/"assets";assets.mkdir(exist_ok=True);count=0;files={}
    with tarfile.open(fileobj=io.BytesIO(raw),mode="r:") as archive:
        for member in archive.getmembers():
            name=member.name.removeprefix("./")
            if not member.isfile():continue
            if not re.fullmatch(r"(manifest\.json|[A-Za-z0-9_]+\.png)",name) or member.size>5_000_000:raise ValueError("에셋 파일 형식 오류")
            files[name]=archive.extractfile(member).read();count+=1
            if count>1100:raise ValueError("에셋 개수 초과")
    if "manifest.json" not in files:raise ValueError("최신 검수 앱에서 원본 에셋 내보내기가 끝난 후 다시 시도하세요")
    manifest=json.loads(files["manifest.json"])
    for row in manifest["animals"]+manifest["monsters"]+manifest.get("variants",[]):
        if row.get("file") not in files:raise ValueError("불완전한 에셋 묶음입니다")
    for name,body in files.items():
        if name!="manifest.json" and not body.startswith(b"\x89PNG"):raise ValueError("PNG 오류")
        target=assets/name;tmp=target.with_suffix(".tmp");tmp.write_bytes(body);os.replace(tmp,target)
    return manifest

def preview_config(config):
    validate(config);adb=adb_path();package="com.ssm.app.momentsqa"
    focus=command([adb,"shell","dumpsys","window"]).decode(errors="replace")
    if not any(package+"/" in line for line in focus.splitlines() if "mCurrentFocus=" in line):raise ValueError("검수 앱을 폰에서 먼저 열어주세요")
    before=json.loads(command([adb,"shell","run-as",package,"cat","files/editor-layout.json"]))
    raw=json.dumps(config,ensure_ascii=False).encode()
    remote="cat > files/game-data.json.tmp && mv files/game-data.json.tmp files/game-data.json"
    command([adb,"shell","run-as "+package+" sh -c "+shlex.quote(remote)],input=raw)
    command([adb,"shell","am","start","--activity-single-top","-n",package+"/com.ssm.app.MainActivity","--ez","editor_reload","true"])
    for _ in range(20):
        time.sleep(.15)
        try:
            layout=json.loads(command([adb,"shell","run-as",package,"cat","files/editor-layout.json"]))
            if layout["timestamp"]>before["timestamp"]:
                state=json.loads(command([adb,"shell","run-as",package,"cat","files/game-data-status.json"]))
                if confirmed_config(config,state):return layout
        except (ValueError,KeyError,subprocess.SubprocessError):pass
    raise ValueError("앱 화면 갱신을 확인하지 못했습니다. 최신 검수 APK를 확인하세요")

class Handler(BaseHTTPRequestHandler):
    def log_message(self,*args):pass
    def response(self,data,status=200):
        body=json.dumps(data,ensure_ascii=False).encode();self.send_response(status);self.send_header("Content-Type","application/json; charset=utf-8");self.send_header("Cache-Control","no-store");self.end_headers();self.wfile.write(body)
    def valid_host(self):return self.headers.get("Host") in (f"127.0.0.1:{self.server.server_port}",f"localhost:{self.server.server_port}")
    def do_GET(self):
        if not self.valid_host():return self.response({"error":"Local host required"},403)
        if self.path=="/api/assets":
            path=WEB/"assets/manifest.json"
            return self.response(json.loads(path.read_text(encoding="utf-8")) if path.is_file() else {"animals":[],"monsters":[]})
        if self.path.startswith("/assets/"):
            name=self.path.removeprefix("/assets/")
            if not re.fullmatch(r"[A-Za-z0-9_]+\.png",name):return self.response({"error":"Not found"},404)
            path=WEB/"assets"/name
            if not path.is_file():return self.response({"error":"Not found"},404)
            self.send_response(200);self.send_header("Content-Type","image/png");self.end_headers();self.wfile.write(path.read_bytes());return
        if self.path=="/api/layout":
            if self.headers.get("X-Editor-Token")!=TOKEN:return self.response({"error":"요청 인증 실패"},403)
            try:return self.response(json.loads(command([adb_path(),"shell","run-as","com.ssm.app.momentsqa","cat","files/editor-layout.json"])))
            except (ValueError,OSError,subprocess.SubprocessError):return self.response({"error":"최신 검수 앱의 메인 화면을 열어주세요"},400)
        if self.path.startswith("/api/screen?"):
            if self.headers.get("X-Editor-Token")!=TOKEN:return self.response({"error":"요청 인증 실패"},403)
            try:
                package=parse_qs(urlsplit(self.path).query).get("package",[""])[0]
                if package!="com.ssm.app.momentsqa":raise ValueError("실제 화면 미리보기는 검수 앱만 지원합니다")
                adb=adb_path();focus=command([adb,"shell","dumpsys","window"]).decode(errors="replace")
                current=[line for line in focus.splitlines() if "mCurrentFocus=" in line]
                if not any(package+"/" in line for line in current):raise ValueError("검수 앱을 폰 화면 맨 앞으로 열어주세요. 다른 앱 화면은 캡처하지 않습니다.")
                png=command([adb,"exec-out","screencap","-p"])
                if not png.startswith(b"\x89PNG"):raise ValueError("화면 캡처 실패")
                self.send_response(200);self.send_header("Content-Type","image/png");self.send_header("Cache-Control","no-store");self.end_headers();self.wfile.write(png);return
            except (ValueError,OSError,subprocess.SubprocessError) as e:return self.response({"error":str(e)},400)
        if self.path in ("/visual.js","/editor-math.js","/native-workshop.js","/content-workshop.js"):
            self.send_response(200);self.send_header("Content-Type","application/javascript; charset=utf-8");self.end_headers();self.wfile.write((WEB/self.path[1:]).read_bytes());return
        if self.path=="/api/config":return self.response({"config":json.loads(CONFIG.read_text(encoding="utf-8")),"token":TOKEN})
        if self.path=="/api/history":return self.response({"files":[p.name for p in sorted(HISTORY.glob("*.json"),reverse=True)[:30]]})
        if self.path not in ("/","/index.html"):return self.response({"error":"Not found"},404)
        self.send_response(200);self.send_header("Content-Type","text/html; charset=utf-8");self.send_header("Content-Security-Policy","default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; connect-src 'self'; img-src 'self' blob:; frame-ancestors 'none'");self.end_headers();self.wfile.write((WEB/"index.html").read_bytes())
    def do_POST(self):
        origin=self.headers.get("Origin","")
        if not self.valid_host() or origin not in (f"http://127.0.0.1:{self.server.server_port}",f"http://localhost:{self.server.server_port}") or self.headers.get("X-Editor-Token")!=TOKEN:return self.response({"error":"요청 인증 실패"},403)
        try:
            n=int(self.headers.get("Content-Length","0"))
            if n<1 or n>524288:raise ValueError("설정 파일은 512KB 이하입니다")
            d=json.loads(self.rfile.read(n))
            with LOCK:
                if self.path=="/api/preview":return self.response(preview_config(d))
                if self.path=="/api/sync-assets":return self.response(sync_assets())
                if self.path=="/api/validate":return self.response({"config":validate(d)})
                if self.path=="/api/save":return self.response({"config":save(d)})
                if self.path=="/api/apply":return self.response(apply(d.get("package")))
                if self.path=="/api/restore":
                    name=d.get("file","")
                    if not re.fullmatch(r"[0-9]+\.json",name):raise ValueError("복원 파일 오류")
                    return self.response({"config":save(json.loads((HISTORY/name).read_text(encoding="utf-8")))})
                return self.response({"error":"Not found"},404)
        except (ValueError,KeyError,TypeError,AttributeError,OSError,tarfile.TarError,subprocess.SubprocessError) as e:self.response({"error":str(e)},400)
if __name__=="__main__":
    parser=argparse.ArgumentParser();parser.add_argument("--port",type=int,default=8765);args=parser.parse_args()
    print(f"지출냥이 데이터 에디터: http://127.0.0.1:{args.port}",flush=True)
    ThreadingHTTPServer(("127.0.0.1",args.port),Handler).serve_forever()
