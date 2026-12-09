import unittest, json, copy, tempfile, threading, urllib.request, urllib.error
from pathlib import Path
import server
class EditorTests(unittest.TestCase):
 def setUp(self):self.c=json.loads(server.CONFIG.read_text(encoding="utf-8"))
 def test_defaults(self):server.validate(self.c)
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
