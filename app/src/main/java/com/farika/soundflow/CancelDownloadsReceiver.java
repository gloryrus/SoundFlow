package com.farika.soundflow;
import android.content.*;
public final class CancelDownloadsReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){DownloadCancellation.cancel();String user=DownloadSync.owner(c);try(SyncDb db=new SyncDb(c)){for(org.json.JSONObject p:db.workPlans(user)){String id=p.optString("id");DownloadPauses.set(c,user,id,true);SyncRequests.clear(c,user,id);AutoDownloadGate.changed(user,id);db.cancelPending(user,id);db.active(user,id,true);db.status(user,p.optString("id"),"Загрузка приостановлена. Очередь и готовые треки сохранены.");}}DownloadNotice.clear(c);AutoDownloads.retry(c);}
}
