package com.ssm.app;

import android.graphics.*;
import org.json.JSONObject;

/** Bounded procedural pixel effects shared by every physical strike and world. */
final class WorkshopRenderer {
    private static final Paint paint=new Paint();
    static boolean strike(Canvas c,float x,float y,float progress,int color,float density){
        JSONObject fx=VisualGameData.visual().optJSONObject("effect");
        String pattern=fx==null?"native":fx.optString("pattern","native");
        if("native".equals(pattern))return false;
        float size=(float)fx.optDouble("size",1)*density;
        int count=fx.optInt("particles",8);
        paint.setColor(((int)(240*(1-progress))<<24)|(color&0xffffff));
        float r=(5+progress*28)*size;
        if("ring".equals(pattern)){
            for(int i=0;i<24;i++){double a=i*Math.PI/12;float px=x+(float)Math.cos(a)*r,py=y+(float)Math.sin(a)*r;c.drawRect(px-size,py-size,px+size,py+size,paint);}
        }else if("cross".equals(pattern)){
            for(int i=-8;i<=8;i++){float p=i*r/8;c.drawRect(x+p-size,y+p-size,x+p+size,y+p+size,paint);c.drawRect(x+p-size,y-p-size,x+p+size,y-p+size,paint);}
        }
        for(int i=0;i<count;i++){double a=i*Math.PI*2/Math.max(1,count);float px=x+(float)Math.cos(a)*r,py=y+(float)Math.sin(a)*r+progress*progress*10*size;c.drawRect(px-size,py-size,px+size,py+size,paint);}
        return true;
    }
    static void weather(Canvas c,int world,float time,float density){
        JSONObject t=WorkshopData.theme(world);String type=t.optString("weather","none");if("none".equals(type))return;
        int count=(int)(64*t.optDouble("weatherAmount",.5));float speed=(float)t.optDouble("weatherSpeed",1);
        float w=c.getWidth(),h=c.getHeight();
        paint.setColor("rain".equals(type)?0x809dcbe9:"snow".equals(type)?0xcceff7ff:0xaaffb46b);
        for(int i=0;i<count;i++){
            float x=((i*173.3f+(float)Math.sin(time*.6f+i)*18*density)%w+w)%w;
            float movement=time*speed*("rain".equals(type)?160:28)*density;
            float y=((i*97.7f+("embers".equals(type)?-movement:movement))%h+h)%h;
            if("rain".equals(type))c.drawRect(x,y,x+density,y+7*density,paint);
            else c.drawRect(x,y,x+2*density,y+2*density,paint);
        }
    }
}
