package com.farika.soundflow;
import java.nio.*;
/** Five Goertzel bands measured from the player's own PCM, at most 25 snapshots/s.
 * No microphone permission or synthetic time-based movement. Input positions are untouched. */
final class AudioLevels {
 private static final int[] HZ={90,300,900,2800,7000};private static volatile float[] levels=new float[5];private static volatile long at;private static long sampled;
 static void accept(ByteBuffer buffer,int channels,int rate){long now=android.os.SystemClock.elapsedRealtime();if(channels<1||rate<8000||now-sampled<40)return;sampled=now;int count=Math.min(2048,buffer.remaining()/(channels*2));if(count<32)return;int start=buffer.position();float[] bands=new float[5];
  for(int band=0;band<5;band++){double coefficient=2*Math.cos(2*Math.PI*Math.min(HZ[band],rate*.45)/rate),q1=0,q2=0;for(int n=0;n<count;n++){double sample=0;for(int c=0;c<channels;c++)sample+=buffer.getShort(start+(n*channels+c)*2)/32768.0;sample/=channels;sample*=.5-.5*Math.cos(2*Math.PI*n/(count-1));double q=sample+coefficient*q1-q2;q2=q1;q1=q;}double power=Math.max(0,q1*q1+q2*q2-coefficient*q1*q2);bands[band]=(float)Math.min(1,Math.sqrt(power)/count*14);}
  levels=bands;at=now;
 }
 static float bar(int band){long age=android.os.SystemClock.elapsedRealtime()-at;float[] data=levels;float decay=age<=100?1:Math.max(0,1-(age-100)/350f);return .14f+.76f*data[band]*decay;}
 static void clear(){levels=new float[5];at=0;sampled=0;}
}
