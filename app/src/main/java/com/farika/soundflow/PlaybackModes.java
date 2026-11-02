package com.farika.soundflow;
import android.content.*;
/** Modes belong to an account and a list, never to the track or another account. */
final class PlaybackModes {
 private final SharedPreferences prefs;private final String owner;
 static final class Value{final boolean shuffle;final int repeat;Value(boolean s,int r){shuffle=s;repeat=r;}}
 PlaybackModes(Context c){prefs=c.getSharedPreferences("playback_modes",0);owner=PlaybackCheckpoint.owner(c)+":";}
 Value read(String key){return new Value(prefs.getBoolean(owner+key+":shuffle",false),Math.max(0,Math.min(2,prefs.getInt(owner+key+":repeat",0))));}
 void save(String key,boolean shuffle,int repeat){if(key==null||key.isEmpty())return;prefs.edit().putString(owner+"last",key).putBoolean(owner+key+":shuffle",shuffle).putInt(owner+key+":repeat",repeat).apply();}
 String last(){return prefs.getString(owner+"last","");}
}
