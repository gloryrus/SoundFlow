package com.farika.soundflow;
import android.content.Context;import java.util.concurrent.*;import org.json.JSONObject;
/** Starts user-requested work while the app is alive; the durable job remains the fallback. */
final class FastDownload {
 private static final ExecutorService worker=Executors.newSingleThreadExecutor();static volatile Executor executor=worker;private static final java.util.Set<String> running=ConcurrentHashMap.newKeySet();
 static void resetTestExecutor(){executor=worker;running.clear();}
 private static String key(String owner,String id){return owner+"\n"+id;}static boolean running(String owner,String id){return running.contains(key(owner,id));}
 static void start(Context context,String owner,String id){Context c=context.getApplicationContext();SyncRequests.Request request=SyncRequests.get(c,owner,id);if(request.token.isEmpty()||Session.get(c).isEmpty()||!(request.manual?AutoDownloads.connected(c):AutoDownloads.allowed(c))||!running.add(key(owner,id)))return;
  executor.execute(()->{DownloadNotice notice=null;boolean interrupted=false;try(SyncDb db=new SyncDb(c)){JSONObject plan=null;for(JSONObject p:db.workPlans(owner))if(id.equals(p.optString("id"))){plan=p;break;}if(plan==null)return;final long gate=AutoDownloadGate.ticket(owner,id),cancel=DownloadCancellation.ticket(),deadline=System.currentTimeMillis()+8*60*1000L;notice=new DownloadNotice(c,plan.optString("title"));final DownloadNotice n=notice;boolean refresh=CheckCadence.refresh(c,owner,plan,request,System.currentTimeMillis());DownloadSync.run(c,owner,id,plan.optString("title"),plan.optString("kind"),refresh,request.force,new DownloadSync.Monitor(){public boolean cancelled(){return !AutoDownloadGate.current(owner,id,gate)||!DownloadCancellation.current(cancel)||Thread.currentThread().isInterrupted()||System.currentTimeMillis()>deadline||!(request.manual?AutoDownloads.connected(c):AutoDownloads.allowed(c));}public void progress(String text,int percent){n.progress(text,percent);}public void transfer(String text,int percent){n.transfer(text,percent);}public void finished(){n.close();}});
  }catch(Exception e){interrupted=e instanceof java.io.InterruptedIOException||e instanceof InterruptedException;}finally{if(notice!=null)notice.close();if(!interrupted)SyncRequests.consume(c,owner,id,request);running.remove(key(owner,id));AutoDownloads.kick(c);AutoDownloads.retry(c);}});
 }
}
