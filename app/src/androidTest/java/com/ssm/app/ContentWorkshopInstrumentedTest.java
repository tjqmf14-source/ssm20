package com.ssm.app;

import android.content.Context;
import android.graphics.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Random;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ContentWorkshopInstrumentedTest {
    interface Check { void run(JSONObject root) throws Exception; }
    private void fixture(Check check)throws Exception{
        Context c=ApplicationProvider.getApplicationContext();assertEquals("com.ssm.app.momentsqa",c.getPackageName());
        File f=new File(c.getFilesDir(),"game-data.json");byte[] old=f.exists()?Files.readAllBytes(f.toPath()):null;
        try(InputStream in=c.getAssets().open("game-data.json")){
            JSONObject root=new JSONObject(new String(in.readAllBytes(),StandardCharsets.UTF_8));
            root.getJSONObject("visual").put("monsters",new JSONArray().put(monster()));
            GameData.validate(root);Files.write(f.toPath(),root.toString().getBytes(StandardCharsets.UTF_8));GameData.load(c);check.run(root);
        }finally{if(old==null)f.delete();else Files.write(f.toPath(),old);GameData.load(c);}
    }
    private JSONObject monster()throws Exception{return new JSONObject("{\"id\":\"CUSTOM_M_TEST\",\"template\":\"mob_0_1\",\"name\":\"별빛 도둑쥐\",\"world\":2,\"enabled\":true,\"tint\":\"#a2c4d3\",\"hp\":2,\"damage\":1.5,\"speed\":0.8,\"weight\":3,\"scale\":1.5}");}
    private void apply(JSONObject root)throws Exception{
        Context c=ApplicationProvider.getApplicationContext();GameData.validate(root);Files.write(new File(c.getFilesDir(),"game-data.json").toPath(),root.toString().getBytes(StandardCharsets.UTF_8));GameData.load(c);
    }
    @Test public void weightedSpawnAndArchiveRespectWorlds()throws Exception{fixture(root->{
        Random r=new Random(731337);int custom=0;
        for(int i=0;i<10000;i++)if(WorkshopData.choose(2,r)!=null)custom++;
        assertTrue("expected approx 50%, got "+custom,custom>4700&&custom<5300);
        assertNull(WorkshopData.choose(0,r));
        root.getJSONObject("visual").getJSONArray("monsters").getJSONObject(0).put("enabled",false);apply(root);
        for(int i=0;i<100;i++)assertNull(WorkshopData.choose(2,r));
    });}
    @Test public void liveSpawnUsesCustomStatsButPreservesBosses()throws Exception{fixture(root->{
        Context c=ApplicationProvider.getApplicationContext();final Throwable[] error={null};
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{try{
            MountainSceneView scene=new MountainSceneView(c);Field pool=MountainSceneView.class.getDeclaredField("defEnemies");pool.setAccessible(true);Object[] enemies=(Object[])pool.get(scene);
            Class<?> type=enemies[0].getClass();Field active=type.getDeclaredField("active"),custom=type.getDeclaredField("customMonster"),hp=type.getDeclaredField("maxHp"),damage=type.getDeclaredField("damageMultiplier"),speed=type.getDeclaredField("speedMultiplier");for(Field f:new Field[]{active,custom,hp,damage,speed})f.setAccessible(true);
            Method spawn=MountainSceneView.class.getDeclaredMethod("spawnDefenseEnemy",int.class,int.class,int.class,boolean.class);spawn.setAccessible(true);
            boolean found=false;for(int i=0;i<100;i++){for(Object e:enemies)active.setBoolean(e,false);spawn.invoke(scene,2,1,0,false);Object e=enemies[0];if(custom.get(e)!=null){found=true;var template=StageMonsterCatalog.mobs(0).get(1);assertEquals(Math.round(IdleDefenseEngine.monsterMaxHp(2,1,0,false)*(double)(template.hpMultiplier()*2)),((Number)hp.get(e)).longValue());assertEquals(template.damageMultiplier()*1.5f,damage.getFloat(e),.0001);assertEquals(template.speedMultiplier()*.8f,speed.getFloat(e),.0001);break;}}
            assertTrue(found);for(int wave:new int[]{5,10}){for(Object e:enemies)active.setBoolean(e,false);spawn.invoke(scene,2,wave,0,wave==10);assertNull(custom.get(enemies[0]));}
        }catch(Throwable t){error[0]=t;}});if(error[0]!=null)throw new AssertionError(error[0]);
    });}
    @Test public void nativeAnimationTintAndEffectWeatherProducePixels()throws Exception{fixture(root->{
        JSONObject m=monster();for(int frame=0;frame<4;frame++){Bitmap sprite=WorkshopData.sprite(m,frame),base=MonsterSprites.mob(0,1,frame);assertEquals(base.getWidth(),sprite.getWidth());assertFalse(base.sameAs(sprite));for(int y=0;y<base.getHeight();y++)for(int x=0;x<base.getWidth();x++)assertEquals(Color.alpha(base.getPixel(x,y)),Color.alpha(sprite.getPixel(x,y)));}
        JSONObject v=root.getJSONObject("visual");v.getJSONObject("effect").put("size",1.5).put("particles",12);
        Bitmap b=Bitmap.createBitmap(320,280,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(b);
        for(String pattern:new String[]{"ring","burst","cross"}){v.getJSONObject("effect").put("pattern",pattern);apply(root);b.eraseColor(Color.TRANSPARENT);assertTrue(WorkshopRenderer.strike(canvas,160,140,.4f,Color.YELLOW,1));assertTrue(hasPixels(b));}
        v.getJSONObject("effect").put("pattern","native");apply(root);assertFalse(WorkshopRenderer.strike(canvas,160,140,.4f,Color.YELLOW,1));
        for(String weather:new String[]{"rain","snow","embers"}){v.put("themes",new JSONArray().put(new JSONObject().put("world",2).put("top","#112233").put("bottom","#334455").put("grass","#123456").put("earth","#654321").put("water","#456789").put("weather",weather).put("weatherAmount",1).put("weatherSpeed",1)));apply(root);assertEquals(Color.parseColor("#123456"),WorkshopData.themeColor(2,"grass",0));assertEquals(123,WorkshopData.themeColor(0,"grass",123));b.eraseColor(Color.TRANSPARENT);WorkshopRenderer.weather(canvas,2,2,1);assertTrue(hasPixels(b));b.eraseColor(Color.TRANSPARENT);WorkshopRenderer.weather(canvas,0,2,1);assertFalse(hasPixels(b));}
    });}
    private boolean hasPixels(Bitmap b){for(int y=0;y<b.getHeight();y++)for(int x=0;x<b.getWidth();x++)if(Color.alpha(b.getPixel(x,y))>0)return true;return false;}
    @Test public void malformedWorkshopDataIsRejected()throws Exception{fixture(root->{
        JSONObject row=root.getJSONObject("visual").getJSONArray("monsters").getJSONObject(0);
        for(Object[] pair:new Object[][]{{"template","boss_0"},{"world",10},{"enabled",1},{"hp",0},{"hp","2"},{"tint","red"},{"id","mob_0_0"}}){Object old=row.get((String)pair[0]);row.put((String)pair[0],pair[1]);try{GameData.validate(root);fail("accepted "+pair[0]);}catch(IllegalArgumentException|JSONException expected){}finally{row.put((String)pair[0],old);}}
    });}
}
