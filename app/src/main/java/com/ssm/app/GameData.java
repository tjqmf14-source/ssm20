package com.ssm.app;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import org.json.*;
import java.io.*;
import java.util.*;
/** Local game settings. No financial tables or credentials are read or modified. */
final class GameData {
 private static JSONObject data;
 static void load(Context c) {
  boolean applied=false;
  try { data=read(c.getAssets().open("game-data.json")); } catch(Exception e){data=null;}
  if((c.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE)!=0) {
   File f=new File(c.getFilesDir(),"game-data.json");
   if(f.isFile() && f.length()<=524288) try {JSONObject next=read(new FileInputStream(f));validate(next);data=next;applied=true;}catch(Exception e){android.util.Log.w("GameData","Invalid local settings; bundled defaults retained");}
  }
  if((c.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE)!=0) try {
   JSONObject status=new JSONObject().put("revision",data==null?0:data.optInt("revision")).put("applied",applied).put("visualVersion",1).put("workshopVersion",1);
   try(FileOutputStream out=new FileOutputStream(new File(c.getFilesDir(),"game-data-status.json"))){out.write(status.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));}
  }catch(Exception ignored){}
  VisualGameData.clear(); WorkshopData.clear();
  GachaEngine.SINGLE_COST=integer("gacha.single",300);GachaEngine.TEN_COST=integer("gacha.ten",2700);GachaEngine.PITY_LIMIT=integer("gacha.pity",50);
 }
 private static JSONObject read(InputStream stream)throws Exception {try(InputStream in=stream){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){out.write(buffer,0,n);if(out.size()>524288)throw new IOException("size");}return new JSONObject(out.toString("UTF-8"));}}
 static void validate(JSONObject o)throws Exception {
  if(o.getInt("schemaVersion")!=1)throw new IllegalArgumentException("schemaVersion");
  JSONObject values=o.getJSONObject("values");for(Iterator<String> it=values.keys();it.hasNext();) {double n=values.getDouble(it.next());if(!Double.isFinite(n)||n<=0||n>1000000)throw new IllegalArgumentException("value");}
  for(String k:new String[]{"gacha.single","gacha.ten","gacha.pity"})if(values.getDouble(k)!=values.getInt(k))throw new IllegalArgumentException("integer");
  JSONArray costs=o.getJSONArray("starCosts"),power=o.getJSONArray("starPower"),rates=o.getJSONArray("rates");
  if(costs.length()!=5||power.length()!=6||rates.length()!=5)throw new IllegalArgumentException("length");
  for(int i=0;i<5;i++)if(costs.getDouble(i)!=costs.getInt(i)||costs.getInt(i)<1||costs.getInt(i)>9999)throw new IllegalArgumentException("cost");
  double prev=0;for(int i=0;i<6;i++){double n=power.getDouble(i);if(!Double.isFinite(n)||n<prev||n<=0||n>100)throw new IllegalArgumentException("power");prev=n;}
  double sum=0;for(int i=0;i<5;i++){double n=rates.getDouble(i);if(!Double.isFinite(n)||n<0||n>1)throw new IllegalArgumentException("rate");sum+=n;}if(Math.abs(sum-1)>0.00001)throw new IllegalArgumentException("rate sum");
  Set<String> pages=new HashSet<>();JSONArray nav=o.getJSONArray("navigation");for(int i=0;i<nav.length();i++)pages.add(nav.getString(i));if(nav.length()!=6||!pages.equals(Set.of("HOME","TRANSACTIONS","ANALYSIS","ADVENTURE","SHOP","SETTINGS")))throw new IllegalArgumentException("navigation");
  Set<String> ids=new HashSet<>();JSONArray animals=o.getJSONArray("animals");boolean enabled=false;
  if(animals.length()>1000)throw new IllegalArgumentException("animal count");
  for(int i=0;i<animals.length();i++){JSONObject a=animals.getJSONObject(i);String id=a.getString("id");if(!id.matches("[A-Z0-9_]{1,64}")||!ids.add(id)||a.getString("name").trim().isEmpty()||a.getString("name").length()>80||a.getInt("world")<0||a.getInt("world")>10)throw new IllegalArgumentException("animal");enabled|=a.getBoolean("enabled");}if(!enabled)throw new IllegalArgumentException("empty pool");
  VisualGameData.validate(o); WorkshopData.validate(o);
  EditorLayout.validate(o);
  JSONObject prices=o.getJSONObject("prices");for(Iterator<String> it=prices.keys();it.hasNext();){double n=prices.getDouble(it.next());if(n!=Math.floor(n)||n<0||n>1000000)throw new IllegalArgumentException("price");}
 }
 static JSONObject section(String key){JSONObject o=data==null?null:data.optJSONObject(key);return o==null?new JSONObject():o;}
 static JSONObject animal(String id){if(data==null)return null;JSONArray a=data.optJSONArray("animals");for(int i=0;i<a.length();i++)if(id.equals(a.optJSONObject(i).optString("id")))return a.optJSONObject(i);return null;}
 static double number(String key,double fallback){return data==null?fallback:data.optJSONObject("values").optDouble(key,fallback);}
 static int integer(String key,int fallback){return (int)number(key,fallback);}
 static int price(String id,int fallback){return data==null?fallback:data.optJSONObject("prices").optInt(id,fallback);}
 static float starPower(int star,float fallback){return data==null?fallback:(float)data.optJSONArray("starPower").optDouble(star-1,fallback);}
 static int starCost(int star,int fallback){return data==null?fallback:data.optJSONArray("starCosts").optInt(star-1,fallback);}
 static float[] rates(){if(data==null||!data.optBoolean("useCustomRates"))return null;float[] r=new float[5];for(int i=0;i<5;i++)r[i]=(float)data.optJSONArray("rates").optDouble(i);return r;}
 static List<String> navigation(){if(data==null)return List.of("HOME","TRANSACTIONS","ANALYSIS","ADVENTURE","SHOP","SETTINGS");List<String> out=new ArrayList<>();JSONArray a=data.optJSONArray("navigation");for(int i=0;i<a.length();i++)out.add(a.optString(i));return out;}
 static boolean enabled(String id){if(data==null)return true;JSONArray a=data.optJSONArray("animals");for(int i=0;i<a.length();i++){JSONObject v=a.optJSONObject(i);if(id.equals(v.optString("id")))return v.optBoolean("enabled",true);}return true;}
 static List<AnimalCatalog.Species> animals(List<AnimalCatalog.Species> base){
  if(data==null)return base;Map<String,AnimalCatalog.Species> out=new LinkedHashMap<>();for(var s:base)out.put(s.id(),s);
  JSONArray rows=data.optJSONArray("animals");for(int i=0;i<rows.length();i++){JSONObject a=rows.optJSONObject(i);String id=a.optString("id");var template=out.get(a.optString("template",id));if(template==null)continue;
   out.put(id,new AnimalCatalog.Species(id,a.optString("name",template.name()),a.optInt("world",template.worldIndex()),template.shape(),template.features(),template.primary(),template.secondary(),template.accent(),template.moveStyle()));}
  return new ArrayList<>(out.values());
 }
}
