package com.ssm.app;

import android.graphics.Bitmap;
import android.graphics.Color;
import org.json.*;
import java.util.*;

/** Data-driven workshop content. Templates keep the native four-frame animation. */
final class WorkshopData {
    private static final Map<String, Bitmap> cache = new HashMap<>();
    private static final JSONObject EMPTY = new JSONObject();
    static void clear() { cache.clear(); }
    static JSONArray monsters() { return VisualGameData.visual().optJSONArray("monsters"); }
    static void range(JSONObject o, String key, double low, double high, double fallback) {
        if(o.has(key)&&!(o.opt(key) instanceof Number))throw new IllegalArgumentException(key+" number");
        double v=o.optDouble(key,fallback);
        if (!Double.isFinite(v)||v<low||v>high) throw new IllegalArgumentException(key);
    }
    static void validate(JSONObject root) throws Exception {
        JSONObject v=root.optJSONObject("visual"); if(v==null)return;
        JSONArray rows=v.optJSONArray("monsters");
        if(v.has("monsters")&&rows==null)throw new IllegalArgumentException("monsters array");
        Set<String> ids=new HashSet<>();
        if(rows!=null){
            if(rows.length()>60)throw new IllegalArgumentException("monster count");
            for(int i=0;i<rows.length();i++){
                JSONObject m=rows.getJSONObject(i);
                String id=m.getString("id");
                if(!id.matches("CUSTOM_M_[A-Z0-9_]{1,48}")||!ids.add(id)||!m.getString("template").matches("mob_[0-9]_[0-2]"))throw new IllegalArgumentException("monster id/template");
                String name=m.getString("name");if(name.trim().isEmpty()||name.length()>40)throw new IllegalArgumentException("monster name");
                if(!(m.get("world") instanceof Integer)||m.getInt("world")<0||m.getInt("world")>9||!(m.get("enabled") instanceof Boolean))throw new IllegalArgumentException("monster world/enabled");
                for(String k:new String[]{"hp","damage","speed"})range(m,k,.1,10,1);
                range(m,"weight",.1,20,1);range(m,"scale",.25,4,1);
                if(!m.getString("tint").matches("#[0-9a-fA-F]{6}"))throw new IllegalArgumentException("monster tint");
            }
        }
        JSONObject fx=v.optJSONObject("effect");
        if(fx!=null){
            if(!Set.of("native","ring","burst","cross").contains(fx.optString("pattern","native")))throw new IllegalArgumentException("effect pattern");
            range(fx,"size",.25,3,1);range(fx,"particles",0,24,8);
            if(fx.has("particles")&&!(fx.get("particles") instanceof Integer))throw new IllegalArgumentException("particle count");
        }
        JSONArray themes=v.optJSONArray("themes");
        if(themes!=null)for(int i=0;i<themes.length();i++){
            JSONObject t=themes.getJSONObject(i);range(t,"weatherAmount",0,1,.5);range(t,"weatherSpeed",.25,3,1);
            for(String k:new String[]{"grass","earth","water"})if(t.has(k)&&!t.getString(k).matches("#[0-9a-fA-F]{6}"))throw new IllegalArgumentException("terrain color");
            if(!Set.of("none","rain","snow","embers").contains(t.optString("weather","none")))throw new IllegalArgumentException("weather");
        }
    }
    /** Three native mobs retain total weight 3, custom weights share the remainder. */
    static JSONObject choose(int world, Random random){
        JSONArray rows=monsters();if(rows==null)return null;
        double total=3;
        for(int i=0;i<rows.length();i++){JSONObject m=rows.optJSONObject(i);if(m.optBoolean("enabled")&&m.optInt("world")==world)total+=m.optDouble("weight",1);}
        double roll=random.nextDouble()*total-3;
        if(roll<0)return null;
        for(int i=0;i<rows.length();i++){JSONObject m=rows.optJSONObject(i);if(m.optBoolean("enabled")&&m.optInt("world")==world){roll-=m.optDouble("weight",1);if(roll<0)return m;}}
        return null;
    }
    static Bitmap sprite(JSONObject m,int frame){
        String key=m.optString("id")+":"+frame;
        Bitmap cached=cache.get(key);if(cached!=null)return cached;
        String[] parts=m.optString("template").split("_");
        Bitmap base=MonsterSprites.mob(Integer.parseInt(parts[1]),Integer.parseInt(parts[2]),frame);
        Bitmap b=base.copy(Bitmap.Config.ARGB_8888,true);int tint=Color.parseColor(m.optString("tint"));
        for(int y=0;y<b.getHeight();y++)for(int x=0;x<b.getWidth();x++){
            int c=b.getPixel(x,y),r=Color.red(c),g=Color.green(c),blue=Color.blue(c),sum=r+g+blue;
            if(Color.alpha(c)>0&&sum>190&&sum<715)b.setPixel(x,y,Color.argb(Color.alpha(c),(r+Color.red(tint))/2,(g+Color.green(tint))/2,(blue+Color.blue(tint))/2));
        }
        cache.put(key,b);return b;
    }
    static int themeColor(int world,String key,int fallback){JSONObject t=theme(world);return t.has(key)?Color.parseColor(t.optString(key)):fallback;}
    static JSONObject theme(int world){JSONArray rows=VisualGameData.visual().optJSONArray("themes");if(rows!=null)for(int i=0;i<rows.length();i++){JSONObject t=rows.optJSONObject(i);if(t.optInt("world")==world)return t;}return EMPTY;}
}
