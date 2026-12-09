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
