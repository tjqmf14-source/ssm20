package com.ssm.app;
import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.lang.reflect.*;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class BalancePatchInstrumentedTest {
 static void set(Object target,String name,Object value)throws Exception { Field f=target.getClass().getDeclaredField(name);f.setAccessible(true);f.set(target,value); }
 static Object get(Object target,String name)throws Exception { Field f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target); }
 @Test public void allShopCategoriesRenderOnPhone() throws Exception {
  Context c=ApplicationProvider.getApplicationContext(); assertEquals("com.ssm.app.momentsqa",c.getPackageName());
  try(var scenario=androidx.test.core.app.ActivityScenario.launch(MainActivity.class)) {
   scenario.onActivity(a->{try {((Runnable)get(a,"enterLedger")).run();}catch(Exception e){throw new AssertionError(e);}});
   android.os.SystemClock.sleep(1500);
   scenario.onActivity(a->{try {
    Class page=Class.forName("com.ssm.app.MainActivity$Page");
    set(a,"page",Enum.valueOf(page,"SHOP"));
    Class tab=Class.forName("com.ssm.app.MainActivity$ShopTab");
    Method render=MainActivity.class.getDeclaredMethod("renderPage");render.setAccessible(true);
    for(Object t:tab.getEnumConstants()) {set(a,"shopTab",t);render.invoke(a);assertTrue(((android.view.ViewGroup)get(a,"content")).getChildCount()>0);}
   }catch(Exception e){throw new AssertionError(e);}});
  }
 }
 @Test public void knockoutSleepsToHalfHealthAndRaidClearsAfterimage() {
  Context c=ApplicationProvider.getApplicationContext(); assertEquals("com.ssm.app.momentsqa",c.getPackageName());
  GameData.load(c);
  InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{ try {
   MountainSceneView scene=new MountainSceneView(c);
   set(scene,"world",SsmGameEngine.WORLDS.get(0));
   var snap=IdleDefenseEngine.computeCombatSnapshot(c,1,false); set(scene,"combatSnap",snap);set(scene,"catCurrentHp",1);
   Method damage=MountainSceneView.class.getDeclaredMethod("applyCatDamage",int.class,boolean.class,int.class,boolean.class);damage.setAccessible(true);damage.invoke(scene,100000,false,0,false);
   float recovery=(float)GameData.number("recovery.seconds",10);
   assertEquals(0,get(scene,"catCurrentHp")); assertEquals(recovery,(Float)get(scene,"catKoTimer"),0f);
   Method step=MountainSceneView.class.getDeclaredMethod("stepDefenseBattle",float.class,float.class);step.setAccessible(true);
   step.invoke(scene,recovery/2,0f);assertEquals(Math.round(snap.maxHp()*.25f),get(scene,"catCurrentHp")); assertTrue((Float)get(scene,"catKoTimer")>0f);
   step.invoke(scene,recovery/2,0f);assertEquals(Math.round(snap.maxHp()*.5f),get(scene,"catCurrentHp"));assertEquals(0f,(Float)get(scene,"catKoTimer"),0f);
   set(scene,"relicShadeTimer",3f);set(scene,"raidActive",true);step.invoke(scene,.1f,0f);assertEquals(0f,(Float)get(scene,"relicShadeTimer"),0f);
  }catch(Exception e){throw new AssertionError(e);} });
 }
}
