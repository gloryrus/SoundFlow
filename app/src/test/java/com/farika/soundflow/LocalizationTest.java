package com.farika.soundflow;
import android.app.*;import android.content.*;import android.view.*;import android.widget.*;
import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.*;import org.robolectric.annotation.*;import org.robolectric.android.controller.*;
import java.io.*;import java.util.*;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class)
public class LocalizationTest {
 private Locale savedLocale;
 @Before public void saveLocale(){savedLocale=Locale.getDefault();}
 @After public void restoreLocale(){Locale.setDefault(savedLocale);}
 private static boolean hasCyrillic(CharSequence s){if(s==null)return false;for(int i=0;i<s.length();i++){char c=s.charAt(i);if((c>=0x0400&&c<=0x04FF)||c==0x0401||c==0x0451)return true;}return false;}
 private static List<View> all(View root){List<View> out=new ArrayList<>();if(root==null)return out;out.add(root);if(root instanceof ViewGroup){ViewGroup g=(ViewGroup)root;for(int i=0;i<g.getChildCount();i++)out.addAll(all(g.getChildAt(i)));}return out;}
 private static void assertNoCyrillicInTree(View root){
  for(View v:all(root)){
   if(v instanceof TextView){CharSequence t=((TextView)v).getText();assertFalse("Unexpected Cyrillic text: "+t,hasCyrillic(t));CharSequence h=((TextView)v).getHint();assertFalse("Unexpected Cyrillic hint: "+h,hasCyrillic(h));}
   CharSequence cd=v.getContentDescription();assertFalse("Unexpected Cyrillic contentDescription: "+cd,hasCyrillic(cd));
  }
 }
 @Test public void detectsRussianAndDefaultsOtherLocalesToEnglish(){
  Locale.setDefault(new Locale("ru","RU"));
  assertTrue(L10n.ru());
  assertEquals("Поиск",L10n.t("Поиск","Search"));
  Locale.setDefault(Locale.US);
  assertFalse(L10n.ru());
  assertEquals("Search",L10n.t("Поиск","Search"));
  Locale.setDefault(Locale.GERMAN);
  assertFalse(L10n.ru());
  assertEquals("Search",L10n.t("Поиск","Search"));
 }
 @Test public void equalizerPresetsAndPluralsSwitchByLocale(){
  Locale.setDefault(new Locale("ru","RU"));
  assertEquals(12,EqPresets.localizedNames().length);
  assertEquals("Референс (Ровный)",EqPresets.localizedNames()[0]);
  assertEquals("1 трек",SoundFlowUi.trackCountLabel(1));
  assertEquals("2 трека",SoundFlowUi.trackCountLabel(2));
  assertEquals("5 треков",SoundFlowUi.trackCountLabel(5));
  assertEquals("11 треков",SoundFlowUi.trackCountLabel(11));
  Locale.setDefault(Locale.ENGLISH);
  String[] enNames=EqPresets.localizedNames();
  assertEquals(12,enNames.length);
  assertEquals("Reference (Flat)",enNames[0]);
  for(int i=0;i<enNames.length;i++){
   assertFalse("Preset name has Cyrillic: "+enNames[i],hasCyrillic(enNames[i]));
   assertFalse("Preset description has Cyrillic: "+EqPresets.description(i),hasCyrillic(EqPresets.description(i)));
  }
  assertEquals("1 track",SoundFlowUi.trackCountLabel(1));
  assertEquals("2 tracks",SoundFlowUi.trackCountLabel(2));
  assertEquals("0 tracks",SoundFlowUi.trackCountLabel(0));
 }
 @Test public void errorClassifiersAndApiRefusalsWorkInBothLanguages(){
  Locale.setDefault(Locale.ENGLISH);
  assertEquals("STORAGE",DownloadFault.of(new IOException("Not enough storage for download")).code);
  assertEquals("PREVIEW_ONLY",DownloadFault.of(new IOException("SoundCloud returned only a preview (30s)")).code);
  assertEquals("ORIGINAL_DISABLED",DownloadFault.of(new IOException("The artist did not allow downloading the original file")).code);
  assertEquals("DEVICE_DRM",DownloadFault.of(new IOException("Widevine is unavailable on this device")).code);
  assertEquals("LICENSE_DENIED",DownloadFault.of(new IOException("Offline license was not granted")).code);
  assertEquals("FORMAT",DownloadFault.of(new IOException("Stream has no Widevine initialization data")).code);
  assertEquals("ACCESS",DownloadFault.of(new IOException("Track is restricted in this region")).code);
  assertEquals("INCOMPLETE_FILE",DownloadFault.of(new IOException("Incomplete audio file received")).code);
  for(String code:new String[]{"ARTWORK_PENDING","TRACK_UNAVAILABLE","TLS","RESPONSE_FORMAT","LOCAL_IO","IO_ERROR","NETWORK","STORAGE","PREVIEW_ONLY","ORIGINAL_DISABLED","NO_OFFLINE_SOURCE","DEVICE_DRM","LICENSE_DENIED","ENCRYPTED_STREAM","FORMAT","ACCESS","INCOMPLETE_FILE","RETRY_LATER","LICENSE_OR_NETWORK","OTHER","HTTP_403","UNKNOWN"}){
   String lbl=DownloadFault.label(code);
   assertFalse("DownloadFault label has Cyrillic for "+code+": "+lbl,hasCyrillic(lbl));
  }
  for(String code:new String[]{"invalid_token","invalid_client","insufficient_scope","access_denied","rate_limit_exceeded","unknown"}){
   String lbl=ApiRefusal.label(code);
   assertFalse("ApiRefusal label has Cyrillic for "+code+": "+lbl,hasCyrillic(lbl));
  }
  for(Throwable err:new Throwable[]{new ScApi.ApiError(401),new ScApi.ApiError(403),new ScApi.ApiError(404),new ScApi.ApiError(429),new ScApi.ApiError(503),new IOException("SoundCloud does not allow playback in the current region"),new IOException("Full stream requires Widevine, unavailable on this device"),new java.net.SocketTimeoutException("timeout"),new IOException("No compatible audio stream"),null}){
   String msg=PlaybackService.friendlyStreamError(err);
   assertFalse("friendlyStreamError empty",msg.isEmpty());
   assertFalse("friendlyStreamError has Cyrillic in EN: "+msg,hasCyrillic(msg));
  }
  assertTrue(ScApi.trusted("https://playback.media-streaming.soundcloud.cloud/abc"));
  assertTrue(ScApi.trusted("https://eu-west.media-streaming.soundcloud.cloud/abc"));
  assertFalse(ScApi.trusted("https://media-streaming.soundcloud.cloud.evil.com/abc"));
  assertFalse(ScApi.trusted("http://playback.media-streaming.soundcloud.cloud/abc"));
 }
 @Test public void notificationsSwitchToEnglish()throws Exception{
  Locale.setDefault(Locale.ENGLISH);
  Context c=RuntimeEnvironment.getApplication();
  Library.Track t=new Library.Track("sc:42","Demo Song","Demo Artist",180000,false);
  t.remote=new org.json.JSONObject().put("id","42");
  Notification n=PlaybackNotice.playing(c,t,true,true,false,"",null);
  assertEquals(5,n.actions.length);
  assertEquals("Previous",n.actions[0].title);
  assertEquals("Pause",n.actions[1].title);
  assertEquals("Next",n.actions[2].title);
  assertEquals("Like",n.actions[3].title);
  assertEquals("Dismiss player",n.actions[4].title);
  NotificationChannel ch=c.getSystemService(NotificationManager.class).getNotificationChannel("playback");
  assertNotNull(ch);
  assertEquals("Playback",ch.getName());
  android.media.session.PlaybackState st=PlaybackNotice.state(t,true,false,true,5000);
  assertEquals("Like",st.getCustomActions().get(0).getName());
 }
 @Test public void activitiesHaveZeroCyrillicInEnglishLocale(){
  Locale.setDefault(Locale.ENGLISH);
  RuntimeEnvironment.getApplication().getSharedPreferences("profile",0).edit().clear().commit();
  try(ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
   View decor=c.get().getWindow().getDecorView();
   assertNoCyrillicInTree(decor);
   boolean foundLibrary=false;
   for(View v:all(decor))if(v instanceof TextView&&"Library".contentEquals(((TextView)v).getText())){foundLibrary=true;((View)v.getParent()).performClick();break;}
   assertTrue(foundLibrary);
   assertNoCyrillicInTree(decor);
  }
  try(ActivityController<AppSettingsActivity> c=Robolectric.buildActivity(AppSettingsActivity.class).setup()){
   assertNoCyrillicInTree(c.get().getWindow().getDecorView());
  }
  try(ActivityController<LoginActivity> c=Robolectric.buildActivity(LoginActivity.class).setup()){
   assertNoCyrillicInTree(c.get().getWindow().getDecorView());
  }
  try(ActivityController<AutoDownloadActivity> c=Robolectric.buildActivity(AutoDownloadActivity.class).setup()){
   assertNoCyrillicInTree(c.get().getWindow().getDecorView());
  }
  try(ActivityController<LicensesActivity> c=Robolectric.buildActivity(LicensesActivity.class).setup()){
   assertNoCyrillicInTree(c.get().getWindow().getDecorView());
  }
 }
}
