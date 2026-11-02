package com.farika.soundflow;
public final class TrackSwipeTest {
 static int checks;static void check(boolean ok,String n){if(!ok)throw new AssertionError(n);checks++;}
 static int swipe(float x,float y,long elapsed){TrackSwipe s=new TrackSwipe();s.begin(0,0,100);return s.finish(x,y,100+elapsed);}
 public static void main(String[] args){
 check(swipe(-80,3,300)==TrackSwipe.NEXT,"left next");check(swipe(80,3,300)==TrackSwipe.PREVIOUS,"right previous");
 check(swipe(55,0,300)==0,"under distance");check(swipe(56,0,300)==-1,"distance boundary");check(swipe(0,80,300)==0,"vertical");check(swipe(80,80,300)==0,"diagonal");check(swipe(80,60,300)==0,"dominance");check(swipe(100,40,300)==-1,"dominant horizontal");
 check(swipe(100,0,2000)==-1,"duration boundary");check(swipe(100,0,2001)==0,"slow no skip");check(swipe(100,0,-1)==0,"negative time");check(swipe(Float.NaN,0,200)==0,"nan");check(swipe(Float.POSITIVE_INFINITY,0,200)==0,"infinity");
 TrackSwipe s=new TrackSwipe();s.begin(0,0,0);check(!s.move(8,2),"tap slop");check(s.move(25,2),"horizontal capture");check(s.finish(100,2,300)==-1,"capture finish");check(s.finish(100,2,300)==0,"only once");
 s.begin(0,0,0);s.move(30,0);s.cancel();check(s.finish(100,0,300)==0,"cancel");s.begin(0,0,0);check(!s.move(1,30),"vertical lock");check(!s.move(100,31),"vertical remains locked");check(s.finish(150,31,300)==0,"vertical no late skip");
 s.begin(Float.NaN,0,0);check(s.finish(100,0,300)==0,"invalid origin");s.begin(0,0,0);check(s.finish(-90,0,300)==1,"new gesture after cancellation");
 System.out.println("TrackSwipeTest: "+checks+" checks passed");
 }
}
