package com.farika.soundflow;
import android.animation.*;import android.content.*;import android.view.*;import android.view.animation.*;
/** Short, optional native motion and interactive sheet transitions. No touch interception or audio work. */
final class Motion {
 private static Interpolator emphasized(){return new PathInterpolator(.05f,.7f,.1f,1f);}
 private static Interpolator exitCurve(){return new PathInterpolator(.3f,0f,.2f,1f);}
 static boolean enabled(Context c){return c.getSharedPreferences("appearance",0).getBoolean("motion",true)&&ValueAnimator.areAnimatorsEnabled();}
 static void press(View v){if(!enabled(v.getContext())){v.setStateListAnimator(null);v.setScaleX(1);v.setScaleY(1);return;}StateListAnimator state=new StateListAnimator();state.addState(new int[]{android.R.attr.state_pressed},scale(v,.96f,90));state.addState(new int[]{},scale(v,1,220));v.setStateListAnimator(state);}
 private static Animator scale(View v,float value,long ms){AnimatorSet a=new AnimatorSet();a.playTogether(ObjectAnimator.ofFloat(v,View.SCALE_X,value),ObjectAnimator.ofFloat(v,View.SCALE_Y,value));a.setDuration(ms);a.setInterpolator(new DecelerateInterpolator());return a;}
 static void refresh(View v){v.setTooltipText(null);if(v.getStateListAnimator()!=null||(v.isClickable()&&v instanceof android.widget.TextView&&!(v instanceof android.widget.EditText)))press(v);if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++)refresh(g.getChildAt(i));}}
 private static final java.util.Set<android.app.Dialog> closing=java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
 private static float sheetHeight(View v){return Math.max(v.getHeight(),v.getResources().getDisplayMetrics().heightPixels);}
 private static long proportionalDuration(float remaining,float total,long minMs,long maxMs){if(total<=1f)return minMs;float ratio=Math.max(0f,Math.min(1f,remaining/total));return Math.round(minMs+(maxMs-minMs)*ratio);}

 static void playerEnter(android.app.Dialog dialog){
  if(dialog==null||dialog.getWindow()==null)return;
  View v=dialog.getWindow().getDecorView();
  v.animate().withEndAction(null).cancel();
  closing.remove(dialog);
  if(!enabled(v.getContext())){v.setAlpha(1);v.setTranslationY(0);v.setScaleX(1);v.setScaleY(1);return;}
  float h=sheetHeight(v);
  v.setAlpha(0f);v.setScaleX(1);v.setScaleY(1);v.setTranslationY(h);
  v.animate().alpha(1).translationY(0).setDuration(360).setInterpolator(emphasized()).start();
 }

 static void close(android.app.Dialog dialog){
  if(dialog==null||!dialog.isShowing()||dialog.getWindow()==null||closing.contains(dialog))return;
  View v=dialog.getWindow().getDecorView();
  v.animate().withEndAction(null).cancel();
  if(!enabled(v.getContext())){dialog.dismiss();return;}
  closing.add(dialog);
  float h=sheetHeight(v);
  float remaining=Math.max(0f,h-v.getTranslationY());
  long dur=proportionalDuration(remaining,h,160,300);
  v.animate().alpha(.65f).translationY(h).scaleX(.97f).scaleY(.97f).setDuration(dur).setInterpolator(exitCurve()).withEndAction(()->{closing.remove(dialog);if(dialog.isShowing())dialog.dismiss();}).start();
 }

 static void playerPrepareDragUp(android.app.Dialog dialog){
  if(dialog==null||dialog.getWindow()==null)return;
  Window w=dialog.getWindow();
  w.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
  View v=w.getDecorView();
  v.animate().withEndAction(null).cancel();
  closing.remove(dialog);
  float h=sheetHeight(v);
  v.setTranslationY(h);
  v.setAlpha(1f);
  v.setScaleX(1f);
  v.setScaleY(1f);
 }

 static void playerDragUp(android.app.Dialog dialog,View mini,float offsetPx){
  if(dialog==null||dialog.getWindow()==null)return;
  View v=dialog.getWindow().getDecorView();
  float h=sheetHeight(v);
  float y=Math.max(0f,h-offsetPx*1.12f);
  float progress=Math.max(0f,Math.min(1f,1f-y/Math.max(1f,h)));
  v.setTranslationY(y);
  v.setAlpha(.85f+.15f*progress);
  if(mini!=null){
   float fadeRange=Math.max(1f,SoundFlowUi.dp(mini.getContext(),140));
   mini.setTranslationY(-Math.min(offsetPx*.32f,SoundFlowUi.dp(mini.getContext(),34)));
   mini.setAlpha(Math.max(0f,1f-offsetPx/fadeRange));
  }
 }

 static void playerFinishDragUp(android.app.Dialog dialog,View mini,float offsetPx,float velocityPxPerSec,boolean cancelled){
  if(dialog==null||dialog.getWindow()==null){resetMini(mini,false);return;}
  Window w=dialog.getWindow();
  View v=w.getDecorView();
  v.animate().withEndAction(null).cancel();
  float h=sheetHeight(v);
  float density=v.getResources().getDisplayMetrics().density;
  boolean open=!cancelled&&(offsetPx>h*.16f||offsetPx>84f*density||velocityPxPerSec>550f*density);
  if(open){
   w.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
   resetMini(mini,false);
   if(!enabled(v.getContext())){v.setTranslationY(0);v.setAlpha(1);v.setScaleX(1);v.setScaleY(1);return;}
   long dur=proportionalDuration(Math.max(0f,v.getTranslationY()),h,160,320);
   v.animate().translationY(0).alpha(1).scaleX(1).scaleY(1).setDuration(dur).setInterpolator(emphasized()).start();
  }else{
   resetMini(mini,enabled(v.getContext()));
   if(!enabled(v.getContext())){if(dialog.isShowing())dialog.dismiss();return;}
   closing.add(dialog);
   long dur=proportionalDuration(Math.max(0f,h-v.getTranslationY()),h,140,260);
   v.animate().translationY(h).alpha(.8f).setDuration(dur).setInterpolator(exitCurve()).withEndAction(()->{closing.remove(dialog);if(dialog.isShowing())dialog.dismiss();}).start();
  }
 }

 static void playerDragDownStart(android.app.Dialog dialog){
  if(dialog==null||dialog.getWindow()==null)return;
  View v=dialog.getWindow().getDecorView();
  v.animate().withEndAction(null).cancel();
  closing.remove(dialog);
 }

 static void playerDragDown(android.app.Dialog dialog,float offsetPx){
  if(dialog==null||dialog.getWindow()==null)return;
  View v=dialog.getWindow().getDecorView();
  float h=sheetHeight(v);
  float clamped=Math.max(0f,offsetPx);
  float frac=Math.max(0f,Math.min(1f,clamped/Math.max(1f,h)));
  v.setTranslationY(clamped);
  float sc=1f-.035f*frac;
  v.setScaleX(sc);
  v.setScaleY(sc);
  v.setAlpha(1f-.28f*frac);
 }

 static void playerFinishDragDown(android.app.Dialog dialog,float offsetPx,float velocityPxPerSec,boolean cancelled){
  if(dialog==null||!dialog.isShowing()||dialog.getWindow()==null)return;
  View v=dialog.getWindow().getDecorView();
  v.animate().withEndAction(null).cancel();
  float h=sheetHeight(v);
  float density=v.getResources().getDisplayMetrics().density;
  boolean dismiss=!cancelled&&(offsetPx>h*.22f||velocityPxPerSec>650f*density);
  if(dismiss){
   close(dialog);
  }else{
   if(!enabled(v.getContext())){v.setTranslationY(0);v.setScaleX(1);v.setScaleY(1);v.setAlpha(1);return;}
   long dur=proportionalDuration(Math.max(0f,v.getTranslationY()),h,160,260);
   v.animate().translationY(0).scaleX(1).scaleY(1).alpha(1).setDuration(dur).setInterpolator(emphasized()).start();
  }
 }

 static void resetMini(View mini,boolean animate){
  if(mini==null)return;
  mini.animate().cancel();
  if(animate)mini.animate().translationY(0).alpha(1).setDuration(180).setInterpolator(emphasized()).start();
  else{mini.setTranslationY(0);mini.setAlpha(1);}
 }

 static void enter(View v){v.animate().cancel();if(!enabled(v.getContext())){v.setAlpha(1);v.setTranslationY(0);return;}v.setAlpha(0);v.setTranslationY(SoundFlowUi.dp(v.getContext(),18));v.animate().alpha(1).translationY(0).setDuration(180).setInterpolator(new android.view.animation.PathInterpolator(.2f,0f,0f,1f)).start();}
 static void pulse(View v){if(v==null||!enabled(v.getContext()))return;v.animate().cancel();v.setScaleX(.84f);v.setScaleY(.84f);v.animate().scaleX(1).scaleY(1).setDuration(230).setInterpolator(new OvershootInterpolator(.8f)).start();}
 static void trackChange(View v,int direction){if(v==null)return;v.animate().cancel();if(!enabled(v.getContext())){v.setAlpha(1);v.setTranslationX(0);v.setScaleX(1);v.setScaleY(1);return;}v.setAlpha(.25f);v.setScaleX(.97f);v.setScaleY(.97f);v.setTranslationX(Math.min(SoundFlowUi.dp(v.getContext(),80),Math.max(SoundFlowUi.dp(v.getContext(),28),v.getWidth()*.18f))*direction);v.animate().alpha(1).translationX(0).scaleX(1).scaleY(1).setDuration(180).setInterpolator(new DecelerateInterpolator()).start();}
 static String version(Context c){try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName;}catch(Exception e){return L10n.t("неизвестная версия","unknown version");}}
}
