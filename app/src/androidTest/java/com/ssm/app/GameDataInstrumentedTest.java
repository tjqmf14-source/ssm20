package com.ssm.app;
import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.json.*;
import java.io.*;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class GameDataInstrumentedTest {
 @Test public void visualSettingsReachNativeRenderers() throws Exception {
  Context c=ApplicationProvider.getApplicationContext();assertEquals("com.ssm.app.momentsqa",c.getPackageName());File f=new File(c.getFilesDir(),"game-data.json");byte[] previous=f.exists()?java.nio.file.Files.readAllBytes(f.toPath()):null;
  try {
   JSONObject o;try(InputStream in=c.getAssets().open("game-data.json")){o=new JSONObject(new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));}
   JSONObject v=o.getJSONObject("visual");v.put("monsterScale",2);v.getJSONObject("effect").put("color","#112233").put("duration",1.25);v.getJSONArray("themes").put(new JSONObject().put("world",0).put("top","#123456").put("bottom","#abcdef"));
   JSONObject a=o.getJSONArray("animals").getJSONObject(0);JSONArray rows=new JSONArray(),pal=new JSONArray();for(int i=0;i<24;i++)rows.put("222222222222222222222222");for(int i=0;i<8;i++)pal.put("#ff7744");a.put("pixels",rows).put("palette",pal);
   GameData.validate(o);java.nio.file.Files.write(f.toPath(),o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));GameData.load(c);
   assertEquals(2f,VisualGameData.monsterScale(),0f);assertEquals(1.25f,VisualGameData.effectDuration(.2f),0f);assertEquals(0xff112233,VisualGameData.effectColor(0));assertEquals(0xff123456,VisualGameData.sky(0,"top",0));
   android.graphics.Bitmap bitmap=AnimalCatalog.sprite(AnimalCatalog.findById(a.getString("id")),0);assertEquals(24,bitmap.getWidth());assertEquals(0xffff7744,bitmap.getPixel(0,0));
   v.put("monsterScale",100);try{GameData.validate(o);fail("Invalid visual accepted");}catch(IllegalArgumentException expected){}
  }finally{if(previous==null)f.delete();else java.nio.file.Files.write(f.toPath(),previous);GameData.load(c);}
 }
 @Test public void settingsReachGameSystemsAndInvalidSettingsFallBack() throws Exception {
  Context c=ApplicationProvider.getApplicationContext();assertEquals("com.ssm.app.momentsqa",c.getPackageName());
  File f=new File(c.getFilesDir(),"game-data.json");byte[] previous=f.exists()?java.nio.file.Files.readAllBytes(f.toPath()):null;
  try {
   GameData.load(c);int old=GachaEngine.SINGLE_COST;
   JSONObject o;try(InputStream in=c.getAssets().open("game-data.json")){o=new JSONObject(new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));}
   o.getJSONObject("values").put("gacha.single",777);o.getJSONObject("prices").put("scarf_moss",999);
   JSONObject animal=new JSONObject(o.getJSONArray("animals").getJSONObject(0).toString());animal.put("template",animal.getString("id"));animal.put("id","CUSTOM_TEST");animal.put("name","설정 시험 친구");o.getJSONArray("animals").put(animal);
   java.nio.file.Files.write(f.toPath(),o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));GameData.load(c);
   assertEquals(777,GachaEngine.SINGLE_COST);assertEquals(999,GameData.price("scarf_moss",0));assertEquals("설정 시험 친구",AnimalCatalog.findById("CUSTOM_TEST").name());
   o.getJSONArray("rates").put(0,1);java.nio.file.Files.write(f.toPath(),o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));GameData.load(c);assertEquals(old,GachaEngine.SINGLE_COST);
  }finally{if(previous==null)f.delete();else java.nio.file.Files.write(f.toPath(),previous);GameData.load(c);}
 }
}
