package com.farika.soundflow;
import android.app.*;import android.content.*;import android.view.*;import android.widget.*;import java.io.*;import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.*;import org.robolectric.annotation.Config;import org.robolectric.android.controller.ActivityController;import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class) @Config(sdk=28,application=Application.class)
public class Licenses101Test {
 public static class Screen extends LicensesActivity {
  String read; static String url="";
  @Override protected String sourceUrl(){return url;}
  @Override protected String readAsset(String path)throws IOException{read=path;return path.equals("notices.txt")?"SoundFlow: GNU GPL v3. Компоненты и авторы ниже.":"FULL LICENSE TEXT "+path;}
 }
 TextView find(View v,String s){if(v instanceof TextView&&((TextView)v).getText().toString().equals(s))return (TextView)v;if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++){TextView t=find(g.getChildAt(i),s);if(t!=null)return t;}}return null;}
 @Before public void setup(){Screen.url="";}
 @Test public void opensCompactSummary(){try(ActivityController<Screen> c=Robolectric.buildActivity(Screen.class).setup()){assertEquals("notices.txt",c.get().read);assertNotNull(find(c.get().getWindow().getDecorView(),"Лицензии и исходники"));assertNull(find(c.get().getWindow().getDecorView(),"Исходники SoundFlow"));}}
 @Test public void gplTextAvailableOnDemand(){try(ActivityController<Screen> c=Robolectric.buildActivity(Screen.class).setup()){find(c.get().getWindow().getDecorView(),"SoundFlow — GNU GPL v3").performClick();assertEquals("licenses/GPL-3.0.txt",c.get().read);AlertDialog dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();assertTrue(dialog.isShowing());assertNotNull(find(dialog.getWindow().getDecorView(),"FULL LICENSE TEXT licenses/GPL-3.0.txt"));dialog.dismiss();}}
 @Test public void mitCopyrightAssetAccessible(){try(ActivityController<Screen> c=Robolectric.buildActivity(Screen.class).setup()){find(c.get().getWindow().getDecorView(),"SoundCloud-Android — MIT").performClick();assertEquals("licenses/SoundCloud-Android-MIT.txt",c.get().read);org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().dismiss();}}
 @Test public void sourceOpensOnlyAfterTap(){Screen.url="https://github.com/example/project/tree/abc123";try(ActivityController<Screen> c=Robolectric.buildActivity(Screen.class).setup()){assertNull(Shadows.shadowOf(c.get()).getNextStartedActivity());find(c.get().getWindow().getDecorView(),"Исходники SoundFlow").performClick();Intent i=Shadows.shadowOf(c.get()).getNextStartedActivity();assertEquals(Intent.ACTION_VIEW,i.getAction());assertEquals(Screen.url,i.getDataString());}}
 @Test public void unsafeUrlsRejected(){for(String s:new String[]{"","http://example.com","javascript:alert(1)","file:///private","https://user:password@example.com"})assertFalse(s,LicensesActivity.validSource(s));assertTrue(LicensesActivity.validSource("https://github.com/example/project"));}
 @Test public void unsafeUrlHasNoButton(){Screen.url="file:///private";try(ActivityController<Screen> c=Robolectric.buildActivity(Screen.class).setup()){assertNull(find(c.get().getWindow().getDecorView(),"Исходники SoundFlow"));}}
}
