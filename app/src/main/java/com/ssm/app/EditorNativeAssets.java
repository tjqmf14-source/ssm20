package com.ssm.app;
import android.content.Context;
import android.graphics.Bitmap;
import org.json.*;
import java.io.*;
import java.util.*;
/** Exports game artwork only, never financial data. Debug QA package only. */
final class EditorNativeAssets {
 static void exportAsync(Context context){
  if(!context.getPackageName().equals("com.ssm.app.momentsqa"))return;
  new Thread(()->{try{export(context);}catch(Exception e){android.util.Log.w("EditorAssets","Game artwork export failed",e);}},"editor-game-art").start();
 }
 static void export(Context c)throws Exception{
  File dir=new File(c.getFilesDir(),"editor-assets");dir.mkdirs();JSONArray animals=new JSONArray(),monsters=new JSONArray(),variants=new JSONArray();
  for(var a:AnimalCatalog.allWithLegends()){
   Bitmap b=AnimalCatalog.sprite(a,0);JSONObject item=image(dir,"animal_"+a.id()+".png",b).put("id",a.id()).put("name",a.name()).put("world",a.worldIndex());
   JSONArray pixels=new JSONArray(),colors=new JSONArray();List<Integer> palette=new ArrayList<>();palette.add(0);
   for(int y=0;y<b.getHeight();y++){StringBuilder row=new StringBuilder();for(int x=0;x<b.getWidth();x++){int color=b.getPixel(x,y);int k=0;if((color>>>24)>127){color=0xff000000|(color&0xffffff);k=palette.indexOf(color);if(k<0){if(palette.size()<16){palette.add(color);k=palette.size()-1;}else{k=nearest(palette,color);}}}row.append(Integer.toHexString(k));}pixels.put(row.toString());}
   for(int color:palette)colors.put(String.format(java.util.Locale.US,"#%06x",color&0xffffff));item.put("pixels",pixels).put("palette",colors);animals.put(item);
  }
  for(int stage=0;stage<10;stage++){
   for(var mob:StageMonsterCatalog.mobs(stage))monsters.put(image(dir,"mob_"+stage+"_"+mob.variant()+".png",MonsterSprites.mob(stage,mob.variant(),0)).put("id","mob_"+stage+"_"+mob.variant()).put("name",mob.name()).put("world",stage).put("kind","잡몹"));
   monsters.put(image(dir,"mid_"+stage+".png",MonsterSprites.midBoss(stage,0)).put("id","mid_"+stage).put("name",StageMonsterCatalog.midBoss(stage).name()).put("world",stage).put("kind","중간보스"));
   monsters.put(image(dir,"boss_"+stage+".png",MonsterSprites.boss(stage,0)).put("id","boss_"+stage).put("name",IdleDefenseEngine.stageBossFor(stage).name()).put("world",stage).put("kind","보스"));
  }
  Random rng=new Random(731337L);
  for(int i=0;i<128;i++){
   var base=AnimalCatalog.ALL.get(rng.nextInt(AnimalCatalog.ALL.size()));var colors=AnimalCatalog.ALL.get(rng.nextInt(AnimalCatalog.ALL.size()));
   int features=base.features()^(rng.nextBoolean()?AnimalCatalog.F_SPOTS:AnimalCatalog.F_STRIPES);
   if(rng.nextInt(3)==0)features^=AnimalCatalog.F_MASK;
   var variant=new AnimalCatalog.Species("EDITOR_VARIANT_"+i,base.name()+" 파츠 변종 "+(i+1),base.worldIndex(),base.shape(),features,colors.primary(),base.secondary(),colors.accent(),base.moveStyle());
   variants.put(encodedSprite(dir,"variant_"+i+".png",AnimalCatalog.sprite(variant,0)).put("id",variant.id()).put("name",variant.name()).put("template",base.id()).put("world",base.worldIndex()));
  }
  try(FileOutputStream out=new FileOutputStream(new File(dir,"manifest.json"))){out.write(new JSONObject().put("version",1).put("animals",animals).put("monsters",monsters).put("variants",variants).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));}
 }
 private static JSONObject encodedSprite(File dir,String name,Bitmap b)throws Exception{
  JSONObject row=image(dir,name,b);JSONArray pixels=new JSONArray(),colors=new JSONArray();List<Integer> palette=new ArrayList<>();palette.add(0);
  for(int y=0;y<b.getHeight();y++){StringBuilder line=new StringBuilder();for(int x=0;x<b.getWidth();x++){int color=b.getPixel(x,y),k=0;if((color>>>24)>127){color=0xff000000|(color&0xffffff);k=palette.indexOf(color);if(k<0){if(palette.size()<16){palette.add(color);k=palette.size()-1;}else k=nearest(palette,color);}}line.append(Integer.toHexString(k));}pixels.put(line.toString());}
  for(int c:palette)colors.put(String.format(java.util.Locale.US,"#%06x",c&0xffffff));return row.put("pixels",pixels).put("palette",colors);
 }
 private static JSONObject image(File dir,String file,Bitmap b)throws Exception{try(FileOutputStream out=new FileOutputStream(new File(dir,file))){b.compress(Bitmap.CompressFormat.PNG,100,out);}return new JSONObject().put("file",file).put("width",b.getWidth()).put("height",b.getHeight());}
 private static int nearest(List<Integer> colors,int color){int best=1,distance=Integer.MAX_VALUE;for(int i=1;i<colors.size();i++){int c=colors.get(i),dr=((c>>16)&255)-((color>>16)&255),dg=((c>>8)&255)-((color>>8)&255),db=(c&255)-(color&255),d=dr*dr+dg*dg+db*db;if(d<distance){distance=d;best=i;}}return best;}
}
