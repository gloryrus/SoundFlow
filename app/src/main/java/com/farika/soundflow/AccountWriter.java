package com.farika.soundflow;

import android.app.Activity;
import android.content.*;
import android.os.*;
import java.util.concurrent.atomic.AtomicReference;

/** Native asynchronous account writes. No hidden page, JS polling, silent retries or fake success. */
public class AccountWriter {
 public interface Callback {void complete(Intent result);void failed(int status,String reason,boolean verification);}
 protected final Activity activity;protected final Context context;
 private final Callback callback;private final Handler handler=new Handler(Looper.getMainLooper());
 private static final AtomicReference<AccountWriter> writing=new AtomicReference<>();
 private volatile boolean busy,closed;private volatile FastAccountApi request;private volatile Thread worker;
 private String challengeUrl="",challengeAgent="",challengeOwner="";private long challengeAt=-1;
 private volatile long generation;private String lastDiagnostic="transport=native; budgetMs=10000";
 public AccountWriter(Activity a,Callback cb){this((Context)a,cb);}
 public AccountWriter(Context c,Callback cb){context=c.getApplicationContext();activity=c instanceof Activity?(Activity)c:null;callback=cb;}
 protected void onFinished(){}
 protected FastAccountApi createApi(String owner,String token,String client){return new FastAccountApi(context,owner,token,client);}
 /** Ephemeral provider-issued URL. Never include in diagnostics or persistent storage. */
 protected android.content.Intent verificationIntent(){
  if(challengeAt<0||SystemClock.elapsedRealtime()-challengeAt<0||SystemClock.elapsedRealtime()-challengeAt>300000||!challengeOwner.equals(context.getSharedPreferences("profile",0).getString("id",""))||!AuthCapture.challenge(challengeUrl))return null;
  return new Intent(context,NativeVerificationActivity.class).putExtra("challengeUrl",challengeUrl).putExtra("agent",challengeAgent).putExtra("owner",challengeOwner).putExtra("issuedAt",challengeAt);
 }
 protected final boolean claimWrite(){return writing.compareAndSet(null,this);}
 protected final void releaseWrite(){writing.compareAndSet(this,null);}
 protected final boolean writeInFlight(){return writing.get()!=null;}
 public boolean busy(){return busy||writing.get()==this;}
 // Kept for callers; native requests need no WebView bootstrap or idle renderer.
 public void warm(){}public void releaseIdle(){}
 public String diagnostic(){return lastDiagnostic;}
 public boolean submit(String operation,String id,String list,String name){
  if(closed||busy()||!writing.compareAndSet(null,this))return false;
  final long run=++generation;busy=true;challengeUrl=challengeAgent=challengeOwner="";challengeAt=-1;
  final String owner=context.getSharedPreferences("profile",0).getString("id","");
  final String track=id==null?"":id,playlist=list==null?"":list,title=name==null?"":name;
  // Never open KeyStore or perform network work on the UI thread.
  final Runnable timeout=()->{if(closed||!busy||generation!=run)return;FastAccountApi api=request;
   String reason=api!=null&&api.mutationStarted()?"UNKNOWN_OUTCOME":"REQUEST_TIMEOUT";
   if(api!=null)api.cancel();Thread t=worker;if(t!=null)t.interrupt();finish(run,null,0,reason,"",false);
  };
  handler.postDelayed(timeout,FastAccountApi.BUDGET_MS);
  worker=new Thread(()->{Intent result=null;int status=0;String reason="",details="";boolean verification=false;String providerUrl="",providerAgent="";FastAccountApi api=null;
   try{
    if(owner.isEmpty())throw new FastAccountApi.Failure("AUTH_REQUIRED");
    String token=Session.get(context),client=Session.client(context);
    if(token.isEmpty())throw new FastAccountApi.Failure("AUTH_REQUIRED");
    if(closed||generation!=run||!busy)throw new java.io.InterruptedIOException();
    api=createApi(owner,token,client);request=api;api.check();String resultPlaylist=playlist;
    switch(operation){
     case "LIKE":case "UNLIKE":api.nativeLike(owner,track,"LIKE".equals(operation));break;
     case "CREATE":resultPlaylist=api.nativeCreate(owner,title,track).getString("id");break;
     case "ADD":api.nativeAdd(owner,playlist,track);break;
     case "REMOVE":api.nativeRemove(owner,playlist,track);break;
     default:throw new FastAccountApi.Failure("INVALID_OPERATION");
    }
    api.check();result=new Intent().putExtra("owner",owner).putExtra("op",operation).putExtra("track",track).putExtra("playlist",resultPlaylist);
   }catch(FastAccountApi.Failure e){reason=e.reason;
   }catch(ScApi.ApiError e){status=e.status;reason=status==403&&"READ_ACCOUNT".equals(e.stage)?"ACCOUNT_FORBIDDEN":status==403&&"READ_PLAYLIST".equals(e.stage)?"PLAYLIST_FORBIDDEN":"HTTP";verification=e.verificationRequired;providerUrl=e.challengeUrl;providerAgent=api==null?"":api.requestAgent();
    details="; stage="+e.stage+"; endpoint="+e.endpoint+"; response="+e.responseKind+"; refusal="+(e.reason.isEmpty()?"UNSPECIFIED":e.reason)+"; challenge="+verification+"; retryAfterMs="+e.retryAfterMs;
    if(status==401||status==403)FastAccountApi.invalidate();
   }catch(ScApi.WriteUnknown e){reason="UNKNOWN_OUTCOME";
   }catch(java.io.InterruptedIOException e){reason=api!=null&&api.mutationStarted()?"UNKNOWN_OUTCOME":"REQUEST_TIMEOUT";
   }catch(Exception e){reason=api!=null&&api.mutationStarted()?"UNKNOWN_OUTCOME":"NETWORK_ERROR";
   }finally{
    // Retain the cross-screen/notification lock until the worker actually exits.
    writing.compareAndSet(this,null);
   }
   final Intent completed=result;final int code=status;final String failure=reason,diagnostic=details;final boolean requiresVerification=verification;final String issuedUrl=providerUrl,issuedAgent=providerAgent;
   handler.post(()->{handler.removeCallbacks(timeout);if(!closed&&busy&&generation==run&&requiresVerification&&AuthCapture.challenge(issuedUrl)){challengeUrl=issuedUrl;challengeAgent=issuedAgent;challengeOwner=owner;challengeAt=SystemClock.elapsedRealtime();}finish(run,completed,code,failure,diagnostic,requiresVerification);});
  },"SoundFlow-account-write");worker.setDaemon(true);worker.start();return true;
 }
 private void finish(long run,Intent result,int status,String reason,String details,boolean verification){
  if(closed||!busy||generation!=run)return;busy=false;request=null;worker=null;onFinished();
  lastDiagnostic="transport=native; budgetMs=10000; result="+(result==null?reason:"confirmed")+details;
  if(result!=null)callback.complete(result);else callback.failed(status,reason,verification);
 }
 public void close(){challengeUrl=challengeAgent=challengeOwner="";challengeAt=-1;closed=true;busy=false;generation++;handler.removeCallbacksAndMessages(null);FastAccountApi api=request;if(api!=null)api.cancel();Thread t=worker;if(t!=null)t.interrupt();request=null;worker=null;}
}
