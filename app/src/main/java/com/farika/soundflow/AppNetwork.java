package com.farika.soundflow;
import android.content.Context;import android.net.*;import android.os.*;
/** Observe connection changes without changing Android's proxy configuration. */
final class AppNetwork {
 private static boolean installed;
 static synchronized void install(Context c){if(installed)return;installed=true;Context app=c.getApplicationContext();
  try{ConnectivityManager manager=app.getSystemService(ConnectivityManager.class);manager.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback(){
   public void onAvailable(Network network){new Handler(Looper.getMainLooper()).post(()->{if(PlaybackService.instance!=null)PlaybackService.instance.networkAvailable();AutoDownloads.kick(app);});}
  });}catch(RuntimeException ignored){}
 }
}
