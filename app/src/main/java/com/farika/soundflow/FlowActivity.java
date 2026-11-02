package com.farika.soundflow;
import android.app.Activity;import android.os.Bundle;import android.view.View;
/** Theme is applied before inflating views; returning from Settings rebuilds old screens. */
public class FlowActivity extends Activity {
 private boolean appliedLight;
 @Override protected void onCreate(Bundle state){appliedLight=SoundFlowUi.isLight(this);SoundFlowUi.palette(this);setTheme(appliedLight?R.style.AppThemeLight:R.style.AppTheme);super.onCreate(state);systemBars();}
 protected void systemBars(){getWindow().setStatusBarColor(SoundFlowUi.BG);getWindow().setNavigationBarColor(SoundFlowUi.BG);getWindow().getDecorView().setSystemUiVisibility(appliedLight?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0);}
 @Override protected void onResume(){super.onResume();if(appliedLight!=SoundFlowUi.isLight(this))recreate();else systemBars();}
}
