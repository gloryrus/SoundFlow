package com.farika.soundflow;
import android.graphics.*;
/** Samples the cover without retaining it. Bounded dark/light tints preserve text contrast. */
final class PlayerPalette {
 static int tint(Bitmap bitmap,boolean light){if(bitmap==null||bitmap.isRecycled())return light?0xfff5f7fc:0xff0c1019;float[] weights=new float[12],hsv=new float[3];float best=0;int bin=-1;int w=bitmap.getWidth(),h=bitmap.getHeight();if(w<=0||h<=0)return light?0xfff5f7fc:0xff0c1019;
  for(int y=0;y<16;y++)for(int x=0;x<16;x++){int c;try{c=bitmap.getPixel(Math.min(w-1,x*w/16),Math.min(h-1,y*h/16));}catch(IllegalStateException unavailable){return light?0xfff5f7fc:0xff0c1019;}if(Color.alpha(c)<128)continue;Color.colorToHSV(c,hsv);if(hsv[1]<.12f||hsv[2]<.08f)continue;int i=Math.min(11,(int)(hsv[0]/30));weights[i]+=hsv[1]*(.2f+hsv[2]);if(weights[i]>best){best=weights[i];bin=i;}}
  if(bin<0)return light?0xfff5f7fc:0xff0c1019;int tone=Color.HSVToColor(new float[]{bin*30+15,light?.5f:.65f,light?.98f:.34f});int base=light?0xfff5f7fc:0xff0c1019;float amount=light?.22f:.56f;return Color.rgb(Math.round(Color.red(base)*(1-amount)+Color.red(tone)*amount),Math.round(Color.green(base)*(1-amount)+Color.green(tone)*amount),Math.round(Color.blue(base)*(1-amount)+Color.blue(tone)*amount));
 }
}
