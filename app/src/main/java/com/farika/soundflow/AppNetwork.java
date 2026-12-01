package com.farika.soundflow;
import android.content.Context;import android.content.Intent;import android.net.*;import android.os.*;
/** Observe connection changes without changing Android's proxy configuration. */
final class AppNetwork {
 static final String EVENT="com.farika.soundflow.NETWORK_READY";
 private static boolean installed;
 static synchronized void install(Context c){if(installed)return;installed=true;Context app=c.getApplicationContext();
  try{ConnectivityManager manager=app.getSystemService(ConnectivityManager.class);manager.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback(){
   private boolean validated; public void onLost(Network network){validated=false;} public void onCapabilitiesChanged(Network network,NetworkCapabilities caps){boolean ready=caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)&&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);if(!ready){validated=false;return;}if(validated)return;validated=true;new Handler(Looper.getMainLooper()).post(()->{if(PlaybackService.instance!=null)PlaybackService.instance.networkAvailable();AutoDownloads.kick(app);Intent event=new Intent(EVENT).setPackage(app.getPackageName());app.sendBroadcast(event,app.getPackageName()+".INTERNAL");});}
  });}catch(RuntimeException ignored){}
 }
}
