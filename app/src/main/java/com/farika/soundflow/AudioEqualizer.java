package com.farika.soundflow;
import android.content.*;import androidx.media3.common.C;import androidx.media3.common.audio.*;import java.nio.*;
/** Immutable snapshots cross from UI into the Media3 audio thread. */
@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
final class AudioEqualizer {
 private final SharedPreferences prefs;private volatile Processor processor;private volatile Settings settings;
 private static final class Settings {final boolean enabled,safe;final int[] gains;final int preamp,balance,width;Settings(boolean e,int[] g,int p,int b,int w,boolean s){enabled=e;gains=g;preamp=p;balance=b;width=w;safe=s;}}
 AudioEqualizer(Context c){prefs=c.getSharedPreferences("equalizer",0);migrate();int[] gains=new int[EqKernel.HZ.length];for(int i=0;i<gains.length;i++)gains[i]=clamp(prefs.getInt(key(EqKernel.HZ[i]*1000),0),-1200,1200);settings=new Settings(prefs.getBoolean("enabled",false),gains,clamp(prefs.getInt("preamp",0),-1200,600),clamp(prefs.getInt("balance",0),-100,100),clamp(prefs.getInt("width",100),0,150),prefs.getBoolean("safe",true));}
 private static int clamp(int n,int low,int high){return Math.max(low,Math.min(high,n));}
 private void migrate(){if(prefs.getInt("bands_version",0)>=2)return;int[] old={60,230,910,3600,14000};SharedPreferences.Editor e=prefs.edit();for(int hz:EqKernel.HZ)if(!prefs.contains(key(hz*1000))){int nearest=old[0];for(int f:old)if(Math.abs(Math.log((double)hz/f))<Math.abs(Math.log((double)hz/nearest)))nearest=f;e.putInt(key(hz*1000),prefs.getInt(key(nearest*1000),0));}e.putInt("bands_version",2).putInt("preset",-1).commit();}
 static String key(int frequency){return "hz_"+frequency;}
 Processor createProcessor(){Processor p=new Processor();processor=p;return p;}
 boolean enabled(){return settings.enabled;}boolean available(){Processor p=processor;return p!=null&&p.configured;}
 String issue(){return L10n.t("Начните воспроизведение. Эквалайзер работает в PCM-аудиотракте этого плеера.","Start playback. The equalizer runs in this player's PCM audio pipeline.");}
 int[] frequencies(){int[] f=new int[EqKernel.HZ.length];for(int i=0;i<f.length;i++)f[i]=EqKernel.HZ[i]*1000;return f;}
 int[] range(){return new int[]{-1200,1200};}
 int gain(int frequency){for(int i=0;i<EqKernel.HZ.length;i++)if(frequency==EqKernel.HZ[i]*1000)return settings.gains[i];return 0;}
 synchronized boolean enable(boolean on){Settings s=settings;settings=new Settings(on,s.gains.clone(),s.preamp,s.balance,s.width,s.safe);prefs.edit().putBoolean("enabled",on).apply();return true;}
 synchronized boolean gain(int frequency,int value){Settings s=settings;for(int i=0;i<EqKernel.HZ.length;i++)if(frequency==EqKernel.HZ[i]*1000){int[] g=s.gains.clone();g[i]=clamp(value,-1200,1200);settings=new Settings(s.enabled,g,s.preamp,s.balance,s.width,s.safe);prefs.edit().putInt(key(frequency),g[i]).apply();return true;}return false;}
 int preamp(){return settings.preamp;}int balance(){return settings.balance;}int width(){return settings.width;}boolean safe(){return settings.safe;}
 synchronized void controls(int preamp,int balance,int width,boolean safe){Settings s=settings;settings=new Settings(s.enabled,s.gains.clone(),clamp(preamp,-1200,600),clamp(balance,-100,100),clamp(width,0,150),safe);s=settings;prefs.edit().putInt("preamp",s.preamp).putInt("balance",s.balance).putInt("width",s.width).putBoolean("safe",s.safe).apply();}
 synchronized void reset(){settings=new Settings(settings.enabled,new int[EqKernel.HZ.length],0,0,100,true);SharedPreferences.Editor e=prefs.edit();for(int f:frequencies())e.putInt(key(f),0);e.putInt("preamp",0).putInt("balance",0).putInt("width",100).putBoolean("safe",true).apply();}
 void release(){processor=null;AudioLevels.clear();}
 final class Processor extends BaseAudioProcessor {
  volatile boolean configured;private EqKernel kernel;private Settings applied;private int rate,channels;
  protected AudioFormat onConfigure(AudioFormat f)throws UnhandledAudioFormatException{if(f.encoding!=C.ENCODING_PCM_16BIT||f.channelCount<1||f.channelCount>8||f.sampleRate<8000)throw new UnhandledAudioFormatException(f);rate=f.sampleRate;channels=f.channelCount;kernel=new EqKernel(rate,channels,settings.gains);kernel.configure(rate,settings.gains,settings.preamp,settings.safe);applied=settings;configured=true;return f;}
  public void queueInput(ByteBuffer input){if(!input.hasRemaining())return;ByteBuffer out=replaceOutputBuffer(input.remaining()).order(ByteOrder.LITTLE_ENDIAN);Settings current=settings;if(!current.enabled){out.put(input);}else{if(applied!=current){kernel.configure(rate,current.gains,current.preamp,current.safe);applied=current;}input.order(ByteOrder.LITTLE_ENDIAN);while(input.remaining()>=channels*2){if(channels==2){double left=kernel.sample(input.getShort(),0),right=kernel.sample(input.getShort(),1),mid=(left+right)*.5,side=(left-right)*.5*current.width/100.0;double trim=current.safe?1/Math.max(1,current.width/100.0):1;out.putShort(pcm((mid+side)*trim*(current.balance>0?1-current.balance/100.0:1)));out.putShort(pcm((mid-side)*trim*(current.balance<0?1+current.balance/100.0:1)));}else for(int c=0;c<channels;c++)out.putShort(kernel.sample(input.getShort(),c));}while(input.hasRemaining())out.put(input.get());}out.flip();AudioLevels.accept(out,channels,rate);}
  private short pcm(double value){return (short)Math.max(-32768,Math.min(32767,Math.round(value)));}
  protected void onFlush(){if(kernel!=null)kernel.reset();}
  protected void onReset(){configured=false;kernel=null;applied=null;}
 }
}
