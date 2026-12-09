package com.farika.soundflow;

import android.app.*;
import android.content.*;
import android.os.*;
import android.support.v4.media.MediaBrowserCompat;
import android.view.*;
import android.widget.*;
import androidx.media.MediaBrowserServiceCompat;
import androidx.recyclerview.widget.RecyclerView;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.*;
import org.robolectric.annotation.Config;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class)
public class Update130Test {
 private Context c;
 @Before public void setup(){c=RuntimeEnvironment.getApplication();}
 @After public void cleanup(){PlaybackService.instance=null;}

 @Test public void appUpdaterSemverAndHostAllowlistWork()throws Exception{
  assertTrue(AppUpdater.isNewer("1.3.0","1.2.2"));
  assertTrue(AppUpdater.isNewer("v1.10.0","1.2.9"));
  assertTrue(AppUpdater.isNewer("1.3.0","1.2.2-debug"));
  assertFalse(AppUpdater.isNewer("1.2.2","1.2.2"));
  assertFalse(AppUpdater.isNewer("1.2.1","1.2.2"));
  assertTrue(AppUpdater.trustedUrl("https://api.github.com/repos/gloryrus/SoundFlow/releases/latest"));
  assertTrue(AppUpdater.trustedUrl("https://github.com/gloryrus/SoundFlow/releases/download/v1.3.0/SoundFlow-1.3.0.apk"));
  assertTrue(AppUpdater.trustedUrl("https://objects.githubusercontent.com/github-production-release-asset/foo.apk"));
  assertFalse(AppUpdater.trustedUrl("http://github.com/gloryrus/SoundFlow/releases/latest"));
  assertFalse(AppUpdater.trustedUrl("https://evil.example/SoundFlow.apk"));
  assertFalse(AppUpdater.trustedUrl("https://user:pass@github.com/SoundFlow.apk"));

  String json="{\"tag_name\":\"v1.3.0\",\"body\":\"Release notes\",\"html_url\":\"https://github.com/gloryrus/SoundFlow/releases/tag/v1.3.0\",\"assets\":["
   +"{\"name\":\"SoundFlow-1.3.0.apk\",\"size\":5242880,\"browser_download_url\":\"https://github.com/gloryrus/SoundFlow/releases/download/v1.3.0/SoundFlow-1.3.0.apk\"},"
   +"{\"name\":\"SoundFlow-1.3.0.apk.sha256\",\"size\":90,\"browser_download_url\":\"https://github.com/gloryrus/SoundFlow/releases/download/v1.3.0/SoundFlow-1.3.0.apk.sha256\"}"
   +"]}";
  AppUpdater.Release r=AppUpdater.parseRelease(json);
  assertEquals("1.3.0",r.version);
  assertEquals("SoundFlow-1.3.0.apk",r.apkName);
  assertEquals(5242880L,r.apkSize);
  assertFalse(r.sha256Url.isEmpty());
  assertEquals("0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
   AppUpdater.parseExpectedSha256("0123456789ABCDEF0123456789abcdef0123456789abcdef0123456789abcdef  SoundFlow-1.3.0.apk\n"));
 }

 @Test public void updateApkProviderRestrictsPathsAndServesValidApk()throws Exception{
  File dir=new File(c.getCacheDir(),"updates");
  dir.mkdirs();
  File apk=new File(dir,"SoundFlow-1.3.0.apk");
  try(FileOutputStream out=new FileOutputStream(apk)){out.write(new byte[]{1,2,3,4});}
  UpdateApkProvider provider=Robolectric.setupContentProvider(UpdateApkProvider.class,c.getPackageName()+".updates");
  android.net.Uri okUri=UpdateApkProvider.uriFor(c,"SoundFlow-1.3.0.apk");
  assertEquals("application/vnd.android.package-archive",provider.getType(okUri));
  try(ParcelFileDescriptor fd=provider.openFile(okUri,"r")){assertNotNull(fd);}
  try{provider.openFile(UpdateApkProvider.uriFor(c,"../evil.apk"),"r");fail();}catch(FileNotFoundException expected){}
  try{provider.openFile(UpdateApkProvider.uriFor(c,"notes.txt"),"r");fail();}catch(FileNotFoundException expected){}
  apk.delete();
 }

 @Test public void soundCloudLinkNormalizationValidatesHosts(){
  assertEquals("https://soundcloud.com/artist/track?secret_token=abc",ScApi.normalizeSoundCloudLink("https://soundcloud.com/artist/track?secret_token=abc"));
  assertEquals("https://soundcloud.com/artist/track",ScApi.normalizeSoundCloudLink("http://m.soundcloud.com/artist/track"));
  assertEquals("https://on.soundcloud.com/xyz123",ScApi.normalizeSoundCloudLink("https://on.soundcloud.com/xyz123"));
  assertEquals("",ScApi.normalizeSoundCloudLink("https://evil.com/soundcloud.com/track"));
  assertEquals("",ScApi.normalizeSoundCloudLink("javascript:alert(1)"));
  assertEquals("",ScApi.normalizeSoundCloudLink("https://user:pass@soundcloud.com/track"));
 }

 @Test public void sleepTimerAndCrossfadePreferencesWork()throws Exception{
  assertEquals(0,PlaybackService.crossfadeSeconds(c));
  PlaybackService.setCrossfadeSeconds(c,4);
  assertEquals(4,PlaybackService.crossfadeSeconds(c));
  PlaybackService.setCrossfadeSeconds(c,99);
  assertEquals(0,PlaybackService.crossfadeSeconds(c));

  ServiceController<PlaybackService> ctrl=Robolectric.buildService(PlaybackService.class).create();
  try{
   PlaybackService s=ctrl.get();
   assertFalse(s.sleepActive());
   s.setSleepMinutes(15);
   assertTrue(s.sleepActive());
   assertFalse(s.sleepEndOfTrack());
   assertTrue(s.sleepRemainingMs()>14*60000L);
   assertEquals("15м",SoundFlowUi.sleepBadge(15*60000L,false));
   s.setSleepEndOfTrack();
   assertTrue(s.sleepActive());
   assertTrue(s.sleepEndOfTrack());
   assertEquals("☾ 1",SoundFlowUi.sleepBadge(0,true));
   s.cancelSleepTimer();
   assertFalse(s.sleepActive());
   assertEquals("☾",SoundFlowUi.sleepBadge(0,false));
  }finally{ctrl.destroy();}
 }

 @Test public void sleepButtonIsPositionedLeftOfSpeedInFullPlayer()throws Exception{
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
   assertNotNull(d);
   View decor=d.getWindow().getDecorView();
   View sleep=decor.findViewWithTag("sleep_timer");
   View speed=decor.findViewWithTag("playback_speed");
   assertNotNull(sleep);
   assertNotNull(speed);
   ViewGroup row=(ViewGroup)speed.getParent();
   assertSame(row,sleep.getParent());
   assertTrue(row.indexOfChild(sleep)<row.indexOfChild(speed));
   d.dismiss();
  }finally{sc.destroy();ac.pause().stop().destroy();}
 }

 @Test public void quickReturnHeaderCollapsesOnScrollDownAndExpandsOnScrollUp(){
  ActivityController<Activity> ac=Robolectric.buildActivity(Activity.class).setup();
  try{
   Activity a=ac.get();
   FrameLayout frame=new FrameLayout(a);
   HoldRecyclerView rv=new HoldRecyclerView(a);
   rv.setAdapter(new RecyclerView.Adapter<RecyclerView.ViewHolder>(){
    @Override public int getItemCount(){return 40;}
    @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup p,int t){TextView tv=new TextView(a);tv.setMinimumHeight(100);return new RecyclerView.ViewHolder(tv){};}
    @Override public void onBindViewHolder(RecyclerView.ViewHolder h,int pos){((TextView)h.itemView).setText("Item "+pos);}
   });
   View header=new View(a);
   frame.addView(rv,new FrameLayout.LayoutParams(-1,-1));
   frame.addView(header,new FrameLayout.LayoutParams(-1,120));
   QuickReturnHeader qr=new QuickReturnHeader(header,rv,0,0,0,0);
   a.setContentView(frame);
   frame.measure(View.MeasureSpec.makeMeasureSpec(400,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(600,View.MeasureSpec.EXACTLY));
   frame.layout(0,0,400,600);
   assertEquals(120,qr.height());
   assertTrue(qr.isExpanded());
   rv.scrollBy(0,80);
   assertTrue(qr.offset()<0f);
   assertFalse(qr.isExpanded());
   rv.scrollBy(0,-80);
   assertEquals(0f,qr.offset(),0.01f);
   assertTrue(qr.isExpanded());
  }finally{ac.pause().stop().destroy();}
 }

 @Test public void androidAutoServiceExposesRootCategories(){
  ServiceController<AutoMediaService> ctrl=Robolectric.buildService(AutoMediaService.class).create();
  try{
   AutoMediaService svc=ctrl.get();
   MediaBrowserServiceCompat.BrowserRoot root=svc.onGetRoot("com.google.android.projection.gearhead",1000,null);
   assertNotNull(root);
   assertEquals(AutoMediaService.ROOT_ID,root.getRootId());
   List<MediaBrowserCompat.MediaItem> captured=svc.rootItems();
   assertEquals(5,captured.size());
   assertEquals(AutoMediaService.NODE_WAVE,captured.get(0).getMediaId());
   assertEquals(AutoMediaService.NODE_LIKES,captured.get(1).getMediaId());
   assertEquals(AutoMediaService.NODE_PLAYLISTS,captured.get(2).getMediaId());
   assertEquals(AutoMediaService.NODE_OFFLINE,captured.get(3).getMediaId());
   assertEquals(AutoMediaService.NODE_OWN,captured.get(4).getMediaId());
  }finally{ctrl.destroy();}
 }
}
