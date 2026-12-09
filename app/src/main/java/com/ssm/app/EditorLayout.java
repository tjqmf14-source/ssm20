package com.ssm.app;
import android.app.Activity;
import android.view.*;
import android.widget.TextView;
import android.graphics.Color;
import org.json.*;
import java.io.*;
import java.util.*;
/** Native view transforms; QA export contains only the QA app's own view tree. */
final class EditorLayout {
 private record Defaults(float x,float y,float sx,float sy,Float textSize,Integer textColor,String text){}
 private static final Map<View,Defaults> defaults=new WeakHashMap<>();
 private static final Map<View,Boolean> appliedViews=new WeakHashMap<>();
 static void applyAndExport(Activity activity,String page,View root){try{
  JSONObject overrides=GameData.section("uiOverrides");JSONArray nodes=new JSONArray();float density=activity.getResources().getDisplayMetrics().density;
  walk(root,page,"0",overrides,nodes,density,activity.getResources().getDisplayMetrics().heightPixels);
  if(!activity.getPackageName().equals("com.ssm.app.momentsqa"))return;
  JSONObject result=new JSONObject().put("page",page).put("density",density).put("nodes",nodes).put("timestamp",System.currentTimeMillis());
  File f=new File(activity.getFilesDir(),"editor-layout.json");try(FileOutputStream out=new FileOutputStream(f)){out.write(result.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));}
 }catch(Exception e){android.util.Log.w("EditorLayout","Layout apply/export failed",e);}}
 private static void walk(View view,String page,String path,JSONObject overrides,JSONArray nodes,float density,int screenHeight)throws Exception{
  String key=page+":"+path,kind=view.getClass().getSimpleName();
  Defaults base=defaults.get(view);if(base==null){TextView t=view instanceof TextView?(TextView)view:null;base=new Defaults(view.getTranslationX(),view.getTranslationY(),view.getScaleX(),view.getScaleY(),t==null?null:t.getTextSize(),t==null?null:t.getCurrentTextColor(),t==null?"":t.getText().toString());defaults.put(view,base);}
  JSONObject o=overrides.optJSONObject(key);boolean matches=o!=null&&kind.equals(o.optString("kind"))&&base.text().equals(o.optString("originalText",base.text()));
  boolean editable=!(view instanceof android.widget.EditText);
  if(editable && (matches || appliedViews.containsKey(view))){
  view.setTranslationX(base.x()+(matches?(float)o.optDouble("x",0)*density:0));view.setTranslationY(base.y()+(matches?(float)o.optDouble("y",0)*density:0));view.setScaleX(base.sx()*(matches?(float)o.optDouble("scale",1):1));view.setScaleY(base.sy()*(matches?(float)o.optDouble("scale",1):1));
  if(view instanceof TextView){TextView t=(TextView)view;t.setText(matches&&o.has("text")?o.getString("text"):base.text());t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,matches&&o.has("textSize")?(float)o.getDouble("textSize")*density:base.textSize());t.setTextColor(matches&&o.has("color")?Color.parseColor(o.getString("color")):base.textColor());}
  if(matches)appliedViews.put(view,true);else appliedViews.remove(view);
  }
  int[] xy=new int[2];view.getLocationOnScreen(xy);android.graphics.Rect visible=new android.graphics.Rect();
  if(nodes.length()<500&&view.getGlobalVisibleRect(visible)&&view.getWidth()>0&&view.getHeight()>0){JSONObject n=new JSONObject().put("key",key).put("kind",kind).put("originalText",base.text().length()>80?base.text().substring(0,80):base.text()).put("text",view instanceof TextView?((TextView)view).getText().toString():"").put("x",xy[0]).put("y",xy[1]).put("width",view.getWidth()*view.getScaleX()).put("height",view.getHeight()*view.getScaleY()).put("editable",editable).put("clickable",view.hasOnClickListeners()).put("offsetX",matches?o.optDouble("x",0):0).put("offsetY",matches?o.optDouble("y",0):0).put("visualScale",matches?o.optDouble("scale",1):1).put("depth",path.split("\\.").length);if(view instanceof TextView)n.put("textSize",((TextView)view).getTextSize()/density).put("color",String.format(java.util.Locale.US,"#%06x",((TextView)view).getCurrentTextColor()&0xffffff));nodes.put(n);}
  if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)walk(group.getChildAt(i),page,path+"."+i,overrides,nodes,density,screenHeight);}
 }
 static void validate(JSONObject root)throws Exception{
  JSONObject all=root.optJSONObject("uiOverrides");if(all==null)return;if(all.length()>200)throw new IllegalArgumentException("layout count");
  for(Iterator<String> it=all.keys();it.hasNext();){String key=it.next();if(!key.matches("(HOME|TRANSACTIONS|ANALYSIS|ADVENTURE|SHOP|SETTINGS):0(\\.[0-9]+)*"))throw new IllegalArgumentException("layout key");JSONObject o=all.getJSONObject(key);for(String k:new String[]{"x","y","scale","textSize"})if(o.has(k)){double n=o.getDouble(k);if(!Double.isFinite(n)||("scale".equals(k)?n<0.25||n>3:"textSize".equals(k)?n<8||n>48:Math.abs(n)>500))throw new IllegalArgumentException("layout number");}if(o.has("text")&&o.getString("text").length()>80)throw new IllegalArgumentException("layout text");if(o.has("color"))Color.parseColor(o.getString("color"));}
 }
}
