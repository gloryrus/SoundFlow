package com.farika.soundflow;
public class FocusIntentTest {
 static int n;static void check(boolean v){if(!v)throw new AssertionError("focus "+n);n++;}
 public static void main(String[] args){FocusIntent f=new FocusIntent();check(!f.canPlay());f.play();check(f.canPlay());f.transientLoss();check(f.wanted&&!f.canPlay());f.transientLoss();check(f.gain()&&f.canPlay());check(!f.gain());f.transientLoss();f.pause();check(!f.gain()&&!f.canPlay());f.play();f.transientLoss();f.pause();check(!f.wanted&&!f.suspended);f.transientLoss();check(!f.gain());f.play();f.transientLoss();check(f.wanted&&f.suspended);check(f.gain());f.pause();check(!f.canPlay());System.out.println("FocusIntent: "+n+" checks passed");}
}
