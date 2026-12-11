package com.ssm.app;
import android.content.Context;
import android.graphics.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.time.*;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class FrugalConceptInstrumentedTest {
 @Test public void luckyRewardIsGrantedOnceWithoutEditingTransactions()throws Exception{
  Context c=ApplicationProvider.getApplicationContext();assertEquals("com.ssm.app.momentsqa",c.getPackageName());GameData.load(c);
  int coins=SsmGameEngine.loadProfile(c).coinBalance();long transactions;
  try(TransactionDb db=new TransactionDb(c);var cursor=db.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM transactions",null)){cursor.moveToFirst();transactions=cursor.getLong(0);}
  String event="frugal_luck:test:"+System.nanoTime();var first=SsmGameEngine.grantReward(c,event,"frugal_luck",2,5,"test");var twice=SsmGameEngine.grantReward(c,event,"frugal_luck",2,5,"test");
  assertTrue(first.granted());assertEquals(5,first.coinsAdded());assertFalse(twice.granted());assertEquals(coins+5,SsmGameEngine.loadProfile(c).coinBalance());
  try(TransactionDb db=new TransactionDb(c);var cursor=db.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM transactions",null)){cursor.moveToFirst();assertEquals(transactions,cursor.getLong(0));}
 }
 @Test public void humanPosesAndClothesRenderWithStableDimensions()throws Exception{
  Context c=ApplicationProvider.getApplicationContext();assertEquals("com.ssm.app.momentsqa",c.getPackageName());
  for(var pose:PixelCatSprites.Pose.values()){Bitmap b=PixelCatSprites.cat(pose,"","","","cheese");assertEquals(24,b.getWidth());assertEquals(20,b.getHeight());boolean visible=false;for(int y=0;y<20;y++)for(int x=0;x<24;x++)visible|=Color.alpha(b.getPixel(x,y))>0;assertTrue(visible);}
  Bitmap basic=PixelCatSprites.cat(PixelCatSprites.Pose.IDLE_0,"","","","cheese"),coat=PixelCatSprites.cat(PixelCatSprites.Pose.IDLE_0,"hat_beanie","scarf_moss","pack_berry","ocean_marine");assertFalse(basic.sameAs(coat));
  File dir=new File(c.getFilesDir(),"concept-art");dir.mkdirs();try(FileOutputStream out=new FileOutputStream(new File(dir,"beggar.png"))){basic.compress(Bitmap.CompressFormat.PNG,100,out);}try(FileOutputStream out=new FileOutputStream(new File(dir,"outfit.png"))){coat.compress(Bitmap.CompressFormat.PNG,100,out);}
 }
 @Test public void penaltyExcludesStockRevenueAndHasNoTransactionMutation()throws Exception{
  Context c=ApplicationProvider.getApplicationContext();assertEquals("com.ssm.app.momentsqa",c.getPackageName());
  var p=c.getSharedPreferences("frugal_life",0);java.util.Map<String,?> old=new java.util.HashMap<>(p.getAll());
  try{p.edit().putString("date",LocalDate.now().toString()).putBoolean("over",true).putFloat("attack",.9f).commit();assertEquals(90,FrugalLife.coins(c,"monster_kill",100));assertEquals(100,FrugalLife.coins(c,"stock_sell",100));assertEquals(5,FrugalLife.coins(c,"frugal_luck",5));assertEquals(.9f,FrugalLife.attack(c),0);p.edit().putString("date",LocalDate.now().minusDays(1).toString()).commit();assertEquals(100,FrugalLife.coins(c,"monster_kill",100));assertEquals(1,FrugalLife.attack(c),0);}
  finally{var e=p.edit().clear();for(var x:old.entrySet()){if(x.getValue() instanceof String v)e.putString(x.getKey(),v);if(x.getValue() instanceof Boolean v)e.putBoolean(x.getKey(),v);if(x.getValue() instanceof Float v)e.putFloat(x.getKey(),v);}e.commit();}
 }
}
