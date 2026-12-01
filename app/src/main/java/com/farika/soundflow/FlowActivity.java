package com.farika.soundflow;
import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
/** Theme is applied before inflating views; returning from Settings rebuilds old screens. */
public class FlowActivity extends Activity {
 private boolean appliedLight;
 @Override protected void onCreate(Bundle state){
  appliedLight=SoundFlowUi.isLight(this);
  SoundFlowUi.palette(this);
  setTheme(appliedLight?R.style.AppThemeLight:R.style.AppTheme);
  super.onCreate(state);
  systemBars();
 }
 protected void systemBars(){
  Window w=getWindow();
  if(Build.VERSION.SDK_INT<35)applyBarColors(w,SoundFlowUi.BG);
  if(Build.VERSION.SDK_INT>=30){
   WindowInsetsController ic=w.getInsetsController();
   if(ic!=null){
    int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
    ic.setSystemBarsAppearance(appliedLight?mask:0,mask);
   }
  }else applyLegacySystemUi(w,appliedLight);
 }
 @SuppressWarnings("deprecation")
 static void applyBarColors(Window w,int color){
  w.setStatusBarColor(color);
  w.setNavigationBarColor(color);
 }
 @SuppressWarnings("deprecation")
 static void applyLegacySystemUi(Window w,boolean light){
  w.getDecorView().setSystemUiVisibility(light?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0);
 }
 @Override protected void onResume(){
  super.onResume();
  if(appliedLight!=SoundFlowUi.isLight(this))recreate();
  else systemBars();
 }
}
