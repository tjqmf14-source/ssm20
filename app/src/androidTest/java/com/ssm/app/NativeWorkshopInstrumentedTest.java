package com.ssm.app;
import android.content.Context;
import android.widget.*;
import androidx.test.core.app.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.json.*;
import java.io.*;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class NativeWorkshopInstrumentedTest {
 @Test public void exportedArtworkComesFromActualGameRenderers()throws Exception{
  Context c=ApplicationProvider.getApplicationContext();assertEquals("com.ssm.app.momentsqa",c.getPackageName());GameData.load(c);EditorNativeAssets.export(c);
  JSONObject m=new JSONObject(new String(java.nio.file.Files.readAllBytes(new File(c.getFilesDir(),"editor-assets/manifest.json").toPath()),java.nio.charset.StandardCharsets.UTF_8));
  assertEquals(AnimalCatalog.allWithLegends().size(),m.getJSONArray("animals").length());assertEquals(50,m.getJSONArray("monsters").length());assertEquals(128,m.getJSONArray("variants").length());JSONObject mob=m.getJSONArray("monsters").getJSONObject(0);android.graphics.Bitmap exported=android.graphics.BitmapFactory.decodeFile(new File(c.getFilesDir(),"editor-assets/"+mob.getString("file")).getPath());android.graphics.Bitmap nativeBitmap=MonsterSprites.mob(0,0,0);assertEquals(nativeBitmap.getWidth(),exported.getWidth());assertEquals(nativeBitmap.getHeight(),exported.getHeight());assertTrue(nativeBitmap.sameAs(exported));
 }
 @Test public void nativeLayoutAndIndividualMonsterSettingsApplySafely()throws Exception{
  Context c=ApplicationProvider.getApplicationContext();assertEquals("com.ssm.app.momentsqa",c.getPackageName());File f=new File(c.getFilesDir(),"game-data.json");byte[] previous=f.exists()?java.nio.file.Files.readAllBytes(f.toPath()):null;
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   JSONObject o;try(InputStream in=c.getAssets().open("game-data.json")){o=new JSONObject(new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));}
   o.put("useCustomRates",true).put("rates",new JSONArray("[0.47,0.3,0.16,0.06,0.01]"));
   o.getJSONObject("visual").put("monsterScales",new JSONObject().put("mob_0_0",2.5));
   JSONObject change=new JSONObject().put("kind","TextView").put("originalText","원본 라벨").put("x",12).put("y",-5).put("scale",1.5).put("text","수정 라벨");
   o.put("uiOverrides",new JSONObject().put("HOME:0.0",change).put("HOME:0.1",new JSONObject().put("kind","EditText").put("originalText","입력 유지").put("text","수정 금지").put("x",50)));
   GameData.validate(o);java.nio.file.Files.write(f.toPath(),o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));GameData.load(c);assertEquals(.01f,GachaEngine.ratesForLevel(1).mythic(),.00001f);assertEquals(.01f,GachaEngine.ratesForLevel(10).mythic(),.00001f);assertEquals(2.5f,VisualGameData.monsterScale("mob_0_0"),0);assertEquals(1f,VisualGameData.monsterScale("mob_0_1"),0);
   scenario.onActivity(a->{FrameLayout root=new FrameLayout(a);TextView text=new TextView(a);text.setText("원본 라벨");root.addView(text);EditText input=new EditText(a);input.setText("입력 유지");root.addView(input);EditorLayout.applyAndExport(a,"HOME",root);float d=a.getResources().getDisplayMetrics().density;assertEquals(12*d,text.getTranslationX(),.01);assertEquals(-5*d,text.getTranslationY(),.01);assertEquals("수정 라벨",text.getText().toString());assertEquals("입력 유지",input.getText().toString());assertEquals(0,input.getTranslationX(),0);});
  }finally{if(previous==null)f.delete();else java.nio.file.Files.write(f.toPath(),previous);GameData.load(c);}
 }
}
