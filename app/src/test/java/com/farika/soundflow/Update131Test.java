package com.farika.soundflow;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.*;
import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.security.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class)
public class Update131Test {
 private Context c;
 private Locale savedLocale;

 @Before public void setup(){
  c=RuntimeEnvironment.getApplication();
  savedLocale=Locale.getDefault();
  java.security.Provider p=new java.security.Provider("VolnaSyntheticKeyStore",1.0,"test only"){};
  p.put("KeyStore.AndroidKeyStore",WarmWriterTest.MemoryStore.class.getName());
  Security.insertProviderAt(p,1);
 }

 @After public void cleanup(){
  Locale.setDefault(savedLocale);
  PlaybackService.instance=null;
  Security.removeProvider("VolnaSyntheticKeyStore");
 }

 @Test public void legacyDesktopSpoofedAgentIsMigratedWithoutClearingSession()throws Exception{
  c.getSharedPreferences("profile",0).edit().putString("id","123").commit();
  Session.put(c,"OAuth SYNTHETIC_KEEP_TOKEN_12345","SYNTHETIC_CLIENT_12345");
  Session.rememberBrowser(c,"Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/158.0 Safari/537.36");
  assertTrue(Session.browserAgent(c).contains("X11; Linux x86_64"));

  Session.migrateLegacyBrowserAgent(c);

  assertEquals("",Session.browserAgent(c));
  assertEquals("OAuth SYNTHETIC_KEEP_TOKEN_12345",Session.get(c));
  assertEquals("SYNTHETIC_CLIENT_12345",Session.client(c));
 }

 @Test public void browserWriterKeepsGenuineAndroidUserAgentWithoutDesktopSpoofing()throws Exception{
  ActivityController<Activity> ac=Robolectric.buildActivity(Activity.class).setup();
  c.getSharedPreferences("profile",0).edit().putString("id","123").commit();
  Session.put(c,"OAuth SYNTHETIC_UA_TOKEN_12345","SYNTHETIC_CLIENT_12345");
  final String androidUa="Mozilla/5.0 (Linux; Android 15; Pixel 8 Build/AP3A; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/158.0.0.0 Mobile Safari/537.36";
  final WebView[] created=new WebView[1];
  BrowserAccountWriter writer=new BrowserAccountWriter(ac.get(),new AccountWriter.Callback(){
   public void complete(Intent r){}
   public void failed(int s,String r,boolean v){}
  }){
   @Override protected WebView createWebView(){
    WebView w=new WebView(ac.get());
    w.getSettings().setUserAgentString(androidUa);
    created[0]=w;
    return w;
   }
  };
  try{
   writer.warm();
   assertNotNull(created[0]);
   String actual=created[0].getSettings().getUserAgentString();
   assertEquals(androidUa,actual);
   assertFalse(actual.contains("X11; Linux x86_64"));
   assertEquals(androidUa,Session.browserAgent(c));
  }finally{writer.close();ac.destroy();}
 }

 @Test public void nativeAccountWriterSupportsRemoveAndZeroLengthPut()throws Exception{
  ActivityController<Activity> ac=Robolectric.buildActivity(Activity.class).setup();
  c.getSharedPreferences("profile",0).edit().putString("id","123").commit();
  Session.put(c,"OAuth SYNTHETIC_REMOVE_TOKEN_12345","SYNTHETIC_CLIENT_12345");
  FastAccountApi.invalidate();
  List<HttpURLConnection> calls=Collections.synchronizedList(new ArrayList<>());
  List<String> putBodies=Collections.synchronizedList(new ArrayList<>());
  List<Intent> done=new ArrayList<>();
  List<String> fails=new ArrayList<>();
  AccountWriter writer=new AccountWriter(ac.get(),new AccountWriter.Callback(){
   public void complete(Intent r){done.add(r);}
   public void failed(int s,String r,boolean v){fails.add(r+":"+s);}
  }){
   @Override protected FastAccountApi createApi(String owner,String token,String client){
    return new FastAccountApi(context,owner,token,client){
     @Override protected HttpURLConnection openNativeConnection(URL u){
      HttpURLConnection conn=new HttpURLConnection(u){
       final ByteArrayOutputStream out=new ByteArrayOutputStream();
       public void connect(){}public void disconnect(){}public boolean usingProxy(){return false;}
       public OutputStream getOutputStream(){return out;}
       public int getResponseCode(){
        if("PUT".equals(getRequestMethod()))putBodies.add(out.toString());
        return 200;
       }
       public String getContentType(){return "application/json";}
       public InputStream getInputStream(){
        String body=url.getPath().equals("/me")?"{\"id\":\"123\"}"
         :url.getPath().startsWith("/playlists/")&&"GET".equals(getRequestMethod())
          ?"{\"user_id\":123,\"track_count\":2,\"tracks\":[{\"id\":456},{\"id\":789}]}"
         :"{}";
        return new ByteArrayInputStream(body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
       }
      };
      calls.add(conn);
      return conn;
     }
    };
   }
  };
  try{
   assertTrue(writer.submit("REMOVE","456","77",""));
   long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
   while(done.isEmpty()&&fails.isEmpty()&&System.nanoTime()<end){Thread.sleep(5);Shadows.shadowOf(Looper.getMainLooper()).idle();}
   assertTrue("Expected success, got "+fails,fails.isEmpty());
   assertEquals(1,done.size());
   assertEquals("REMOVE",done.get(0).getStringExtra("op"));
   assertEquals(1,putBodies.size());
   JSONArray remaining=new JSONObject(putBodies.get(0)).getJSONObject("playlist").getJSONArray("tracks");
   assertEquals(1,remaining.length());
   assertEquals(789,remaining.getInt(0));
  }finally{writer.close();FastAccountApi.invalidate();ac.destroy();}
 }

 @Test public void sleepTimerActuallyPausesOnExpiryAndAlarmAndEndOfTrack()throws Exception{
  ServiceController<PlaybackService> ctrl=Robolectric.buildService(PlaybackService.class).create();
  try{
   PlaybackService svc=ctrl.get();
   Field intentF=PlaybackService.class.getDeclaredField("intent");intentF.setAccessible(true);
   FocusIntent intent=(FocusIntent)intentF.get(svc);
   Field queueF=PlaybackService.class.getDeclaredField("queue");queueF.setAccessible(true);
   @SuppressWarnings("unchecked") ArrayList<String> queue=(ArrayList<String>)queueF.get(svc);
   Field indexF=PlaybackService.class.getDeclaredField("index");indexF.setAccessible(true);
   queue.add("sc:1");queue.add("sc:2");
   indexF.setInt(svc,0);

   // 1. Timed sleep countdown expires -> pauses playback & clears sleepActive
   intent.play();
   assertTrue(intent.wanted);
   svc.setSleepDelayMs(1500L);
   assertTrue(svc.sleepActive());
   Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2000));
   assertFalse(svc.sleepActive());
   assertFalse(intent.wanted);

   // 2. Sleep alarm broadcast path (Doze wake-up safety net)
   intent.play();
   Field untilF=PlaybackService.class.getDeclaredField("sleepUntilElapsed");untilF.setAccessible(true);
   untilF.setLong(svc,SystemClock.elapsedRealtime()-100L);
   c.sendBroadcast(new Intent(PlaybackService.ACTION_SLEEP_ALARM).setPackage(c.getPackageName()));
   Shadows.shadowOf(Looper.getMainLooper()).idle();
   assertFalse(svc.sleepActive());
   assertFalse(intent.wanted);

   // 3. End of track mode -> pauses on track end without advancing to index 1
   intent.play();
   svc.setSleepEndOfTrack();
   assertTrue(svc.sleepEndOfTrack());
   svc.handleTrackEnded();
   assertFalse(svc.sleepEndOfTrack());
   assertFalse(svc.sleepActive());
   assertFalse(intent.wanted);
   assertEquals(0,indexF.getInt(svc));
  }finally{ctrl.destroy();}
 }

 @Test public void sleepTimerPopoverSetsTimerFromFullPlayer()throws Exception{
  ActivityController<MainActivity> ac=Robolectric.buildActivity(MainActivity.class).setup();
  ServiceController<PlaybackService> sc=Robolectric.buildService(PlaybackService.class).create();
  try{
   MainActivity a=ac.get();
   Field libF=MainActivity.class.getDeclaredField("lib");libF.setAccessible(true);
   Library lib=(Library)libF.get(a);
   lib.upsert(ScApi.track(new JSONObject().put("id",99).put("title","Demo").put("user",new JSONObject().put("id",7).put("username","Artist"))));
   sc.get().current="sc:99";
   Method open=MainActivity.class.getDeclaredMethod("openPlayer");open.setAccessible(true);open.invoke(a);
   Field dlgF=MainActivity.class.getDeclaredField("playerDialog");dlgF.setAccessible(true);
   Dialog d=(Dialog)dlgF.get(a);
   View sleep=d.getWindow().getDecorView().findViewWithTag("sleep_timer");
   assertNotNull(sleep);
   sleep.performClick();
   Shadows.shadowOf(Looper.getMainLooper()).idle();
   PopupWindow popup=Shadows.shadowOf((Application)c).getLatestPopupWindow();
   assertNotNull(popup);
   View fiveMin=findText(popup.getContentView(),"5м");
   assertNotNull(fiveMin);
   fiveMin.performClick();
   Shadows.shadowOf(Looper.getMainLooper()).idle();
   assertTrue(sc.get().sleepActive());
   assertTrue(sc.get().sleepRemainingMs()>4*60000L);
   d.dismiss();
  }finally{sc.destroy();ac.pause().stop().destroy();}
 }

 @Test public void artistScreenKeepsBottomNavigationAndSwitchesMainTab()throws Exception{
  Intent in=new Intent(c,Update121Test.Screen.class)
   .putExtra("mode","artist")
   .putExtra("value","101")
   .putExtra("title","Artist Demo")
   .putExtra("source_tab","search");
  ActivityController<Update121Test.Screen> ac=Robolectric.buildActivity(Update121Test.Screen.class,in).setup();
  try{
   DiscoverActivity a=ac.get();
   View decor=a.getWindow().getDecorView();
   assertNotNull(decor.findViewWithTag("bottom_nav"));
   assertNotNull(decor.findViewWithTag("nav_home"));
   assertNotNull(decor.findViewWithTag("nav_search"));
   assertNotNull(decor.findViewWithTag("nav_own"));
   View libTab=decor.findViewWithTag("nav_library");
   assertNotNull(libTab);
   libTab.performClick();
   Shadows.shadowOf(Looper.getMainLooper()).idle();
   Intent started=Shadows.shadowOf(a).getNextStartedActivity();
   assertNotNull(started);
   assertEquals(MainActivity.class.getName(),started.getComponent().getClassName());
   assertEquals("library",started.getStringExtra("open_tab"));
   assertTrue((started.getFlags()&Intent.FLAG_ACTIVITY_CLEAR_TOP)!=0);
   assertTrue(a.isFinishing());
  }finally{ac.pause().stop().destroy();}

  // Verify MainActivity applies open_tab on onNewIntent
  ActivityController<MainActivity> mc=Robolectric.buildActivity(MainActivity.class).setup();
  try{
   MainActivity m=mc.get();
   mc.newIntent(new Intent(c,MainActivity.class).putExtra("open_tab","library"));
   Field pageF=MainActivity.class.getDeclaredField("page");pageF.setAccessible(true);
   assertEquals("library",pageF.get(m));
  }finally{mc.pause().stop().destroy();}
 }

 @Test public void artistBottomNavigationAndSleepTextHaveNoCyrillicInEnglish(){
  Locale.setDefault(Locale.ENGLISH);
  assertFalse(hasCyrillic(SoundFlowUi.sleepStatusText(15)));
  assertFalse(hasCyrillic(SoundFlowUi.sleepStatusText(-1)));
  assertFalse(hasCyrillic(SoundFlowUi.sleepStatusText(0)));
  Intent in=new Intent(c,Update121Test.Screen.class).putExtra("mode","artist").putExtra("value","101").putExtra("title","Artist");
  ActivityController<Update121Test.Screen> ac=Robolectric.buildActivity(Update121Test.Screen.class,in).setup();
  try{
   View nav=ac.get().getWindow().getDecorView().findViewWithTag("bottom_nav");
   assertNotNull(nav);
   assertFalse(hasCyrillic(collectText(nav)));
  }finally{ac.pause().stop().destroy();}
 }

 private static View findText(View v,String text){
  if(v instanceof TextView&&text.equals(((TextView)v).getText().toString()))return v;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View hit=findText(g.getChildAt(i),text);if(hit!=null)return hit;}}
  return null;
 }
 private static String collectText(View v){
  StringBuilder sb=new StringBuilder();
  if(v instanceof TextView)sb.append(((TextView)v).getText()).append(' ');
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)sb.append(collectText(g.getChildAt(i)));}
  return sb.toString();
 }
 private static boolean hasCyrillic(String s){return s!=null&&s.matches("(?s).*[А-Яа-яЁё].*");}
}
