package com.farika.soundflow;
import android.app.Application;import java.util.UUID;
public final class SoundFlowApplication extends Application {
 static final String PROCESS=UUID.randomUUID().toString();
 private void resetTransientAfterCacheClear(){java.io.File marker=new java.io.File(getCacheDir(),"soundflow-session-marker");android.content.SharedPreferences prefs=getSharedPreferences("cache_reset_guard",0);if(prefs.getBoolean("initialized",false)&&!marker.exists()){new HomeFeed(this).clear();PlaybackCheckpoint.clear(this);}try{if(marker.exists()||marker.createNewFile())prefs.edit().putBoolean("initialized",true).apply();}catch(java.io.IOException ignored){}}
 private static void clearDir(java.io.File dir){if(dir==null||!dir.exists())return;java.io.File[] files=dir.listFiles();if(files!=null)for(java.io.File f:files){if(f.isDirectory())clearDir(f);f.delete();}dir.delete();}
 @Override public void onCreate(){super.onCreate();resetTransientAfterCacheClear();DownloadNotice.clear(this);AppUpdater.cleanupOldApks(this);try{java.io.File httpCache=new java.io.File(getCacheDir(),"http-cache");clearDir(httpCache);android.net.http.HttpResponseCache.install(httpCache,8L*1024*1024);}catch(Exception ignored){}AppNetwork.install(this);
  // Keep the stable queue checkpoint for Android service recovery. UI launch alone never starts playback.
  try(SyncDb db=new SyncDb(this)){db.recoverInterrupted(DownloadSync.owner(this));}AutoDownloads.schedule(this);AutoDownloads.retry(this);
  new Thread(()->{new OfflineStore(this).repairKnownCopies();AutoDownloads.schedule(this);AutoDownloads.retry(this);},"SoundFlow-offline-audit").start();
  // Login, downloaded audio, download plans and partial authorized originals stay durable.
 }
}
