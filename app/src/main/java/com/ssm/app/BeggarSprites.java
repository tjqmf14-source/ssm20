package com.ssm.app;

import android.graphics.Bitmap;
import java.util.*;

/** Original 24x20 human pixel art: patched clothes, bedroll and animated limbs. */
final class BeggarSprites {
    private static final Map<String,Bitmap> cache=new HashMap<>();
    static Bitmap render(PixelCatSprites.Pose pose,String hat,String scarf,String pack,String outfit){
        String key=pose+"|"+hat+"|"+scarf+"|"+pack+"|"+outfit;
        if(cache.containsKey(key))return cache.get(key);
        Bitmap b=Bitmap.createBitmap(24,20,Bitmap.Config.ARGB_8888);
        int ink=0xff302c36,skin=0xffe9b48c,hair=0xff564039;
        int[] colors={0xff917c60,0xff657c91,0xff8c739d,0xff6c917d,0xffb77c60,0xffc3a459};
        int cloth="cheese".equals(outfit)?colors[0]:colors[Math.floorMod(Objects.hashCode(outfit),colors.length)];
        for(var def:DopamineEngine.COSMETIC_SKINS)if(def.id().equals(outfit)&&!"cheese".equals(outfit))cloth=def.previewColor();
        boolean sleep=pose==PixelCatSprites.Pose.SLEEP_0||pose==PixelCatSprites.Pose.SLEEP_1;
        if(sleep){rect(b,3,12,21,18,ink);rect(b,4,13,20,17,cloth);rect(b,4,11,10,16,skin);rect(b,4,11,10,12,hair);rect(b,6,14,9,14,ink);rect(b,15,14,17,16,0xffc6b995);}
        else{
            String n=pose.name();int stride=n.endsWith("_1")?1:0;
            boolean moving=n.startsWith("WALK")||n.startsWith("RUN")||n.startsWith("CLIMB")||n.startsWith("DESCEND");
            boolean attack=n.startsWith("ATTACK")||n.startsWith("SKILL"),happy=n.startsWith("HAPPY")||pose==PixelCatSprites.Pose.CELEBRATE;
            int bob=(moving||pose==PixelCatSprites.Pose.IDLE_1)?stride:0;
            rect(b,8,1+bob,16,8+bob,ink);rect(b,9,2+bob,15,7+bob,skin);
            rect(b,8,1+bob,16,3+bob,hair);rect(b,8,3+bob,9,5+bob,hair);rect(b,15,3+bob,16,4+bob,hair);
            if(pose==PixelCatSprites.Pose.BLINK||n.startsWith("TIRED")){rect(b,10,5+bob,11,5+bob,ink);rect(b,14,5+bob,15,5+bob,ink);}
            else{rect(b,10,4+bob,10,5+bob,ink);rect(b,14,4+bob,14,5+bob,ink);}
            rect(b,11,7+bob,14,8+bob,hair);rect(b,12,6+bob,13,6+bob,0xffb56e63);
            rect(b,7,9+bob,17,15,ink);rect(b,8,9+bob,16,14,cloth);
            rect(b,9,12,11,14,0xffc7b793);rect(b,10,12,10,14,ink);rect(b,9,13,11,13,ink);
            if(!"cheese".equals(outfit)){
                int pattern=Math.floorMod(Objects.hashCode(outfit),4);
                if(pattern==0){rect(b,8,11,16,11,0xffeee0bc);rect(b,8,13,16,13,0xffeee0bc);}
                if(pattern==1){rect(b,11,9+bob,11,14,ink);rect(b,14,9+bob,14,14,ink);rect(b,11,12,14,14,0xffddd0ae);}
                if(pattern==2){rect(b,12,9+bob,12,14,ink);rect(b,13,10+bob,13,10+bob,0xffe4c567);rect(b,13,13,13,13,0xffe4c567);}
                if(pattern==3){rect(b,9,10+bob,10,12,0xffe7d8b5);rect(b,14,10+bob,15,12,0xffe7d8b5);}
            }
            rect(b,8,16,11,18-(moving&&stride==1?1:0),0xff4d5361);rect(b,14,16,16,18-(moving&&stride==0?1:0),0xff4d5361);
            rect(b,7-(moving?stride:0),18,11,19,ink);rect(b,14,18,17+(moving?1-stride:0),19,ink);
            int armY=happy?5:10;rect(b,5,armY,7,armY+4,cloth);rect(b,5,armY+4,7,armY+5,skin);
            int ax=attack?18:17,ay=attack?8:armY;rect(b,ax,ay,ax+3,ay+2,cloth);rect(b,ax+2,ay+2,ax+4,ay+3,skin);
            if(pack!=null&&!pack.isEmpty()){rect(b,4,10,7,15,0xff604c38);rect(b,4,11,6,14,0xffa18a60);}
            if(scarf!=null&&!scarf.isEmpty()){rect(b,8,9+bob,17,10+bob,0xff788a62);rect(b,16,10+bob,17,13,0xff788a62);}
            if(hat!=null&&!hat.isEmpty()){int c=hat.contains("crown")?0xffe1ba58:hat.contains("straw")?0xffc1a577:0xffa36159;rect(b,8,0,16,2,c);rect(b,7,2,18,2,ink);}
        }
        cache.put(key,b);return b;
    }
    private static void rect(Bitmap b,int l,int t,int r,int bottom,int color){for(int y=Math.max(0,t);y<=Math.min(19,bottom);y++)for(int x=Math.max(0,l);x<=Math.min(23,r);x++)b.setPixel(x,y,color);}
}
