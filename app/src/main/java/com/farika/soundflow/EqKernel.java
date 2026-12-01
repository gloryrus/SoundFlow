package com.farika.soundflow;
/** Ten octave-spaced peaking filters. No global effects; PCM remains on device. */
public final class EqKernel {
 public static final int[] HZ={31,62,125,250,500,1000,2000,4000,8000,16000};
 private final double[][] coeff=new double[HZ.length][5],z1,z2;private final int channels;private double headroom=1,target=1;
 public EqKernel(int rate,int channels,int[] gains){if(rate<8000||channels<1||channels>8)throw new IllegalArgumentException();this.channels=channels;z1=new double[channels][HZ.length];z2=new double[channels][HZ.length];configure(rate,gains);headroom=target;}
 public void configure(int rate,int[] gains){configure(rate,gains,0,true);}
 public void configure(int rate,int[] gains,int preamp,boolean safe){if(gains.length!=HZ.length)throw new IllegalArgumentException("Ten bands required");int[] active=new int[HZ.length];for(int b=0;b<HZ.length;b++){int gain=Math.max(-1200,Math.min(1200,gains[b]));if(HZ[b]>=rate/2.0){coeff[b][0]=1;for(int k=1;k<5;k++)coeff[b][k]=0;continue;}active[b]=Math.max(0,gain);double a=Math.pow(10,gain/4000.0),w=2*Math.PI*HZ[b]/rate,alpha=Math.sin(w)/(2*1.4),cos=Math.cos(w),a0=1+alpha/a;coeff[b][0]=(1+alpha*a)/a0;coeff[b][1]=-2*cos/a0;coeff[b][2]=(1-alpha*a)/a0;coeff[b][3]=-2*cos/a0;coeff[b][4]=(1-alpha/a)/a0;}int peakBoost=0;for(int b=0;b<HZ.length;b++){int local=active[b]+(b>0?active[b-1]/4:0)+(b+1<HZ.length?active[b+1]/4:0);if(local>peakBoost)peakBoost=local;}int effective=Math.max(-1200,Math.min(600,preamp));if(safe)effective-=Math.max(0,peakBoost+effective);target=Math.pow(10,effective/2000.0);}
 public void reset(){for(int c=0;c<channels;c++)for(int b=0;b<HZ.length;b++){z1[c][b]=0;z2[c][b]=0;}}
 public short sample(short pcm,int channel){headroom+=(target-headroom)*.002;double x=pcm*headroom;for(int b=0;b<HZ.length;b++){double[] k=coeff[b];double y=k[0]*x+z1[channel][b];z1[channel][b]=k[1]*x-k[3]*y+z2[channel][b];z2[channel][b]=k[2]*x-k[4]*y;x=y;}if(!Double.isFinite(x)){reset();return 0;}return (short)Math.max(-32768,Math.min(32767,Math.round(x)));}
}
