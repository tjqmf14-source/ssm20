import unittest, json, copy, tempfile, threading, urllib.request, urllib.error
from pathlib import Path
import server
class EditorTests(unittest.TestCase):
 def setUp(self):self.c=json.loads(server.CONFIG.read_text(encoding="utf-8"))
 def test_defaults(self):server.validate(self.c)
 def monster(self):return dict(id="CUSTOM_M_TEST",name="별빛 도둑쥐",template="mob_0_1",world=2,enabled=True,tint="#a2c4d3",hp=1.2,damage=1.1,speed=.8,weight=2,scale=1.5)
 def test_workshop_valid(self):
  self.c["visual"]["monsters"]=[self.monster()]
  self.c["visual"]["effect"].update(pattern="ring",size=1.5,particles=12)
  self.c["visual"]["themes"]=[dict(world=2,top="#112233",bottom="#334455",weather="snow",weatherAmount=.75,weatherSpeed=1.5)]
  server.validate(self.c)
 def test_workshop_requires_capability_acknowledgement(self):
  state=dict(applied=True,revision=self.c["revision"],visualVersion=1)
  self.c["visual"]["monsters"]=[self.monster()]
  self.assertFalse(server.confirmed_config(self.c,state))
  state["workshopVersion"]=1;self.assertTrue(server.confirmed_config(self.c,state))
  state["applied"]=False;self.assertFalse(server.confirmed_config(self.c,state))
 def test_workshop_monster_boundaries(self):
  for key,bad in [("id","mob_0_1"),("template","boss_0"),("world",10),("enabled",1),("hp",0),("speed",11),("weight",0),("scale",5),("tint","red"),("name","")]:
   with self.subTest(key=key):
    row=self.monster();row[key]=bad;self.c["visual"]["monsters"]=[row]
    with self.assertRaises(ValueError):server.validate(self.c)
 def test_workshop_duplicate_and_limit(self):
  self.c["visual"]["monsters"]=[self.monster(),self.monster()]
  with self.assertRaises(ValueError):server.validate(self.c)
  self.c["visual"]["monsters"]=[dict(self.monster(),id="CUSTOM_M_"+str(i)) for i in range(61)]
  with self.assertRaises(ValueError):server.validate(self.c)
 def test_workshop_effect_and_weather_boundaries(self):
  for key,value in [("pattern","unknown"),("particles",25),("particles",1.5),("size",0)]:
   c=copy.deepcopy(self.c);c["visual"]["effect"][key]=value
   with self.assertRaises(ValueError):server.validate(c)
  for key,value in [("weather","storm"),("weatherAmount",2),("weatherSpeed",0),("grass","red"),("earth",False),("water","#gggggg")]:
   t=dict(world=0,top="#112233",bottom="#334455");t[key]=value;self.c["visual"]["themes"]=[t]
   with self.assertRaises(ValueError):server.validate(self.c)
 def test_rate_lock_shape(self):
  self.c["rateLocks"]=[True]
  with self.assertRaises(ValueError):server.validate(self.c)
 def test_individual_monster_sizes(self):
  self.c["visual"]["monsterScales"]={"mob_0_0":1.5};server.validate(self.c)
  self.c["visual"]["monsterScales"]["fake_monster"]=1
  with self.assertRaises(ValueError):server.validate(self.c)
 def test_native_layout_ranges(self):
  self.c["uiOverrides"]={"HOME:0.1":{"kind":"TextView","x":12,"y":-5,"scale":1.5,"text":"제목"}};server.validate(self.c)
  self.c["uiOverrides"]["HOME:0.1"]["x"]=1000
  with self.assertRaises(ValueError):server.validate(self.c)
 def test_original_sprite_dimensions_and_palette(self):
  self.c["animals"][0]["pixels"]=["a"*32]*30;self.c["animals"][0]["palette"]=["#ffb46b"]*16;server.validate(self.c)

 def test_invalid_visual_bounds(self):
  self.c["visual"]["monsterScale"]=100
  with self.assertRaises(ValueError):server.validate(self.c)
 def test_invalid_sprite(self):
  self.c["animals"][0]["pixels"]=["0"*7]*24;self.c["animals"][0]["palette"]=["#000000"]*8
  with self.assertRaises(ValueError):server.validate(self.c)
 def test_custom_map_and_sprite(self):
  self.c["visual"]["objects"]=[dict(id="tree",world=0,type="tree",x=.5,y=10,scale=1)]
  self.c["animals"][0]["pixels"]=["0"*24]*24;self.c["animals"][0]["palette"]=["#ffb46b"]*8
  server.validate(self.c)

 def test_http_rejects_untrusted_host_and_missing_token(self):
  http=server.ThreadingHTTPServer(("127.0.0.1",0),server.Handler);thread=threading.Thread(target=http.serve_forever,daemon=True);thread.start()
  try:
   url="http://127.0.0.1:"+str(http.server_port)
   req=urllib.request.Request(url+"/api/config",headers={"Host":"evil.example"})
   with self.assertRaises(urllib.error.HTTPError) as e:urllib.request.urlopen(req)
   self.assertEqual(403,e.exception.code);e.exception.close()
   req=urllib.request.Request(url+"/api/save",data=json.dumps(self.c).encode(),headers={"Content-Type":"application/json","Origin":url})
   with self.assertRaises(urllib.error.HTTPError) as e:urllib.request.urlopen(req)
   self.assertEqual(403,e.exception.code);e.exception.close()
  finally:http.shutdown();http.server_close();thread.join()

 def test_invalid_probabilities(self):
  self.c["rates"][0]=1
  with self.assertRaises(ValueError):server.validate(self.c)
 def test_duplicate_id(self):
  self.c["animals"].append(copy.deepcopy(self.c["animals"][0]))
  with self.assertRaises(ValueError):server.validate(self.c)
 def test_unknown_template(self):
  self.c["animals"].append(dict(id="CUSTOM_TEST",name="친구",world=0,enabled=True,template="MISSING"))
  with self.assertRaises(ValueError):server.validate(self.c)
 def test_archiving_retains_existing_id(self):
  self.c["animals"][0]["enabled"]=False;server.validate(self.c)
 def test_navigation_requires_all_tabs(self):
  self.c["navigation"][1]="HOME"
  with self.assertRaises(ValueError):server.validate(self.c)
 def test_negative_price(self):
  self.c["prices"]["scarf_moss"]=-1
  with self.assertRaises(ValueError):server.validate(self.c)
 def test_atomic_save_and_snapshot(self):
  with tempfile.TemporaryDirectory() as d:
   config,history=server.CONFIG,server.HISTORY
   try:
    server.CONFIG=Path(d)/"game.json";server.HISTORY=Path(d)/"history";server.atomic(server.CONFIG,self.c)
    updated=server.save(self.c);self.assertEqual(self.c["revision"]+1,updated["revision"]);self.assertEqual(1,len(list(server.HISTORY.glob("*.json"))))
   finally:server.CONFIG,server.HISTORY=config,history
if __name__=="__main__":unittest.main()
