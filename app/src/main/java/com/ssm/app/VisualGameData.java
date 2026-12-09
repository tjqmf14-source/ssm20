package com.ssm.app;
import org.json.*;
import android.graphics.*;
import java.util.*;
final class VisualGameData {
 private static final Map<String,Bitmap> sprites=new HashMap<>();
 static void clear(){sprites.clear();}
 static void validate(JSONObject root)throws Exception {
  JSONObject v=root.optJSONObject("visual");if(v==null)v=new JSONObject("{\"monsterScale\":1,\"effect\":{\"color\":\"#ffb46b\",\"duration\":0.35},\"themes\":[],\"objects\":[]}");
  double scale=v.getDouble("monsterScale");if(!Double.isFinite(scale)||scale<0.25||scale>4)throw new IllegalArgumentException("monsterScale");
  JSONObject fx=v.getJSONObject("effect");Color.parseColor(fx.getString("color"));double duration=fx.getDouble("duration");if(!Double.isFinite(duration)||duration<0.1||duration>3)throw new IllegalArgumentException("effect duration");
  JSONArray themes=v.getJSONArray("themes"),objects=v.getJSONArray("objects");if(themes.length()>10||objects.length()>100)throw new IllegalArgumentException("visual count");
  for(int i=0;i<themes.length();i++){JSONObject t=themes.getJSONObject(i);if(t.getInt("world")<0||t.getInt("world")>9)throw new IllegalArgumentException("world");Color.parseColor(t.getString("top"));Color.parseColor(t.getString("bottom"));}
  for(int i=0;i<objects.length();i++){JSONObject o=objects.getJSONObject(i);double x=o.getDouble("x"),y=o.getDouble("y"),s=o.getDouble("scale");if(o.getInt("world")<0||o.getInt("world")>9||!Double.isFinite(x)||x<0||x>1||!Double.isFinite(y)||y<0||y>200||!Double.isFinite(s)||s<0.25||s>4||!Set.of("tree","crystal","lantern").contains(o.getString("type")))throw new IllegalArgumentException("object");}
  JSONArray animals=root.getJSONArray("animals");for(int i=0;i<animals.length();i++){JSONObject a=animals.getJSONObject(i);JSONArray pixels=a.optJSONArray("pixels");if(pixels==null)continue;JSONArray palette=a.getJSONArray("palette");if(pixels.length()!=24||palette.length()!=8)throw new IllegalArgumentException("sprite");for(int row=0;row<24;row++)if(!pixels.getString(row).matches("[0-7]{24}"))throw new IllegalArgumentException("pixels");for(int k=0;k<8;k++)Color.parseColor(palette.getString(k));}
 }
 static JSONObject visual(){return GameData.section("visual");}
 static float monsterScale(){return (float)visual().optDouble("monsterScale",1);}
 static float effectDuration(float fallback){JSONObject o=visual().optJSONObject("effect");return o==null?fallback:(float)o.optDouble("duration",fallback);}
 static int effectColor(int fallback){JSONObject o=visual().optJSONObject("effect");try{return o==null?fallback:Color.parseColor(o.getString("color"));}catch(Exception e){return fallback;}}
 static int sky(int world,String key,int fallback){JSONArray a=visual().optJSONArray("themes");if(a!=null)for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t.optInt("world")==world)return Color.parseColor(t.optString(key));}return fallback;}
 static Bitmap sprite(String id){if(sprites.containsKey(id))return sprites.get(id);JSONObject a=GameData.animal(id);if(a==null||a.optJSONArray("pixels")==null)return null;JSONArray rows=a.optJSONArray("pixels"),colors=a.optJSONArray("palette");Bitmap b=Bitmap.createBitmap(24,24,Bitmap.Config.ARGB_8888);for(int y=0;y<24;y++)for(int x=0;x<24;x++){int k=rows.optString(y).charAt(x)-'0';b.setPixel(x,y,k==0?Color.TRANSPARENT:Color.parseColor(colors.optString(k)));}sprites.put(id,b);return b;}
 static void drawObjects(Canvas canvas,int world,float cycle,float baseLeft,float sx,float bottom,float span,java.util.List<TerrainEngine.DayPoint> points,Paint paint,float density,MountainSceneView scene){
  JSONArray a=visual().optJSONArray("objects");if(a==null)return;for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o.optInt("world")!=world)continue;float origin=(float)o.optDouble("x")*cycle;float nearest=(float)Math.floor(baseLeft/cycle)*cycle+origin;for(int k=0;k<2;k++){float wx=nearest+k*cycle,x=wx-baseLeft+sx;float y=bottom-scene.sampleWorldHeightForEditor(points,wx,cycle)*span-(float)o.optDouble("y")*density;float size=12*density*(float)o.optDouble("scale",1);canvas.save();if("tree".equals(o.optString("type"))){paint.setColor(0xff785437);canvas.drawRect(x-size*.18f,y-size,x+size*.18f,y,paint);paint.setColor(0xff4b8b50);canvas.drawRect(x-size,y-size*2.8f,x+size,y-size,paint);}else if("crystal".equals(o.optString("type"))){paint.setColor(0xffa898ed);Path p=new Path();p.moveTo(x,y-size*2);p.lineTo(x+size*.7f,y-size);p.lineTo(x,y);p.lineTo(x-size*.7f,y-size);p.close();canvas.drawPath(p,paint);}else{paint.setColor(0xffd8b568);canvas.drawRect(x-size*.5f,y-size*1.6f,x+size*.5f,y,paint);}canvas.restore();}}
 }
}
