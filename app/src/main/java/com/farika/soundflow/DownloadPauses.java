package com.farika.soundflow;
import android.content.Context;
/** User pause survives job restarts; only an explicit continue/enable clears it. */
final class DownloadPauses {
 static boolean paused(Context c,String owner,String id){return c.getSharedPreferences("download_pauses",0).getBoolean(owner+"\n"+id,false);}
 static void set(Context c,String owner,String id,boolean paused){android.content.SharedPreferences.Editor e=c.getSharedPreferences("download_pauses",0).edit();if(paused)e.putBoolean(owner+"\n"+id,true);else e.remove(owner+"\n"+id);e.commit();}
}
