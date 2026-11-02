package com.farika.soundflow;

import android.content.Context;
import android.os.SystemClock;
import java.io.*;
import java.net.*;
import java.util.concurrent.atomic.AtomicReference;

/** Bounded, credential-snapshotted API using the same ProxySelector route as playback. */
class FastAccountApi extends ScApi {
 static final long BUDGET_MS=10000;
 static class Failure extends IOException {final String reason;Failure(String r){super(r);reason=r;}}
 private final Context app;private final String owner,token,client,cookies,agent;
 private final long deadline=SystemClock.elapsedRealtime()+BUDGET_MS;
 private final AtomicReference<HttpURLConnection> active=new AtomicReference<>();
 private volatile boolean cancelled,mutationStarted;
 private static String verifiedOwner="",verifiedToken="",verifiedClient="",verifiedCookies="",verifiedAgent="";private static long verifiedAt;
 FastAccountApi(Context c,String owner,String token,String client){super(c,token,client);app=c.getApplicationContext();this.owner=owner;this.token=token;this.client=client;cookies=apiCookies();agent=Session.browserAgent(app);}
 void check()throws IOException{
  if(cancelled||Thread.currentThread().isInterrupted()||SystemClock.elapsedRealtime()>=deadline)throw new InterruptedIOException("ACCOUNT_TIMEOUT");
  if(!owner.equals(app.getSharedPreferences("profile",0).getString("id",""))||!token.equals(Session.get(app))||!client.equals(Session.client(app))||!cookies.equals(apiCookies())||!agent.equals(Session.browserAgent(app)))throw new Failure("ACCOUNT_MISMATCH");
 }
 private static String apiCookies(){try{String value=android.webkit.CookieManager.getInstance().getCookie(BASE+"/");return value!=null&&value.length()<=32768&&!value.contains("\r")&&!value.contains("\n")?value:"";}catch(RuntimeException unavailable){return "";}}
 String requestAgent(){return agent.isEmpty()?"Mozilla/5.0":agent;}
 boolean mutationStarted(){return mutationStarted;}
 static synchronized void invalidate(){verifiedOwner=verifiedToken=verifiedClient=verifiedCookies=verifiedAgent="";verifiedAt=0;}
 @Override protected void own(String user)throws Exception{
  check();if(!user.matches("[0-9]{1,20}")||!owner.equals(user))throw new Failure("ACCOUNT_MISMATCH");
  synchronized(FastAccountApi.class){if(owner.equals(verifiedOwner)&&token.equals(verifiedToken)&&client.equals(verifiedClient)&&cookies.equals(verifiedCookies)&&agent.equals(verifiedAgent)&&SystemClock.elapsedRealtime()-verifiedAt<30000)return;}
  String actual;try{actual=me().optString("id");}catch(ApiError e){throw e.at("READ_ACCOUNT");}
  check();if(!owner.equals(actual))throw new Failure("ACCOUNT_MISMATCH");
  synchronized(FastAccountApi.class){verifiedOwner=owner;verifiedToken=token;verifiedClient=client;verifiedCookies=cookies;verifiedAgent=agent;verifiedAt=SystemClock.elapsedRealtime();}
 }
 @Override protected void prepareApiConnection(HttpURLConnection connection)throws IOException{
  check();if(!"api-v2.soundcloud.com".equals(connection.getURL().getHost()))return;
  // Only cookies the browser cookie jar considers applicable to the API origin root (applicable to its API paths).
  // Do not copy host-only website cookies, invent challenge cookies, or send them to a CDN.
  if(!cookies.isEmpty())connection.setRequestProperty("Cookie",cookies);
  if(!agent.isEmpty()&&agent.length()<=1024&&!agent.contains("\r")&&!agent.contains("\n"))connection.setRequestProperty("User-Agent",agent);
 }
 @Override protected void beforeRequest(String method)throws IOException{check();if(!"GET".equals(method))mutationStarted=true;}
 protected HttpURLConnection openNativeConnection(URL url)throws IOException{return super.openConnection(url);}
 @Override protected final HttpURLConnection openConnection(URL url)throws IOException{
  check();HttpURLConnection c=openNativeConnection(url);active.set(c);
  if(cancelled){c.disconnect();throw new InterruptedIOException();}return c;
 }
 private int remaining(){return (int)Math.max(1,Math.min(4000,deadline-SystemClock.elapsedRealtime()));}
 @Override protected int connectTimeoutMs(){return remaining();}
 @Override protected int readTimeoutMs(){return remaining();}
 void cancel(){cancelled=true;HttpURLConnection c=active.getAndSet(null);if(c!=null){Thread t=new Thread(c::disconnect,"SoundFlow-write-cancel");t.setDaemon(true);t.start();}}
}
