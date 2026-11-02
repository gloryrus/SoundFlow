package com.farika.soundflow;
import android.content.*;import android.webkit.CookieManager;import java.net.*;import java.io.*;import java.security.*;import java.lang.reflect.*;import java.util.*;import org.json.*;import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.*;import org.robolectric.annotation.Config;import static org.junit.Assert.*;
/** Stub HTTPS transport, real recovery and encrypted-session logic. No live account. */
@RunWith(RobolectricTestRunner.class) @Config(sdk=28,application=android.app.Application.class)
public class AuthRecovery110Test {
 Context c;String old="OAuth SYNTHETIC_EXPIRED_TOKEN_12345",fresh="OAuth SYNTHETIC_CURRENT_TOKEN_12345",oldClient="SYNTHETIC_OLD_CLIENT_12345",newClient="SYNTHETIC_NEW_CLIENT_12345";int trackCalls,homeCalls;boolean wrongOwner;int initialStatus=401;List<Stub> connections=new ArrayList<>();
 class Stub extends HttpURLConnection {
  String urlPath(){return url.getPath();}
  Stub(URL url){super(url);connections.add(this);}public void connect(){}public void disconnect(){}public boolean usingProxy(){return false;}
  public int getResponseCode(){if(url.getHost().equals("soundcloud.com"))return 200;if(url.getPath().equals("/me"))return fresh.equals(getRequestProperty("Authorization"))?200:401;return fresh.equals(getRequestProperty("Authorization"))?200:initialStatus;}
  public String getContentType(){return "application/json";}
  public InputStream getErrorStream(){return new ByteArrayInputStream("{\"error\":\"unauthorized\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));}
  public InputStream getInputStream(){String body;if(url.getHost().equals("soundcloud.com")){homeCalls++;body="{\"hydratable\":\"apiClient\",\"data\":{\"id\":\""+newClient+"\"}}";}else if(url.getPath().equals("/me"))body="{\"id\":\""+(wrongOwner?"999":"123")+"\"}";else {trackCalls++;body="{\"id\":\"7\",\"title\":\"Test\",\"duration\":180000}";}return new ByteArrayInputStream(body.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
 }
 class Api extends ScApi {Api(){super(c);}Api(String token,String client){super(c,token,client);}protected HttpURLConnection openConnection(URL u){return new Stub(u);}protected ScApi credentialApi(String token,String client){return new Api(token,client);}}
 @Before public void init()throws Exception{c=RuntimeEnvironment.getApplication();c.getSharedPreferences("profile",0).edit().putString("id","123").commit();Provider p=new Provider("VolnaSyntheticKeyStore",1.0,"test only"){};p.put("KeyStore.AndroidKeyStore",WarmWriterTest.MemoryStore.class.getName());Security.insertProviderAt(p,1);Session.put(c,old,oldClient);CookieManager.getInstance().setCookie("https://soundcloud.com/","oauth_token=SYNTHETIC_CURRENT_TOKEN_12345; Secure; Path=/");Field f=ScApi.class.getDeclaredField("recoveryOwner");f.setAccessible(true);f.set(null,"");}
 @After public void cleanup(){Security.removeProvider("VolnaSyntheticKeyStore");}
 Library.Track song(){return new Library.Track("sc:7","Test","Artist",180000,false);}
 @Test public void unauthorizedReadRefreshesVerifiedSameOwnerAndRetriesOnlyOnce()throws Exception{Library.Track t=new Api().freshTrack(song());assertEquals("Test",t.title);assertEquals(fresh,Session.get(c));assertEquals(newClient,Session.client(c));assertEquals(1,homeCalls);long attempts=connections.stream().filter(s->s.urlPath().startsWith("/tracks/")).count();assertEquals(2,attempts);assertTrue(connections.get(connections.size()-1).getURL().getQuery().contains("client_id="+newClient));}
 @Test public void cookieForAnotherAccountIsNeverAdopted()throws Exception{wrongOwner=true;try{new Api().freshTrack(song());fail();}catch(ScApi.ApiError e){assertEquals(401,e.status);}assertEquals(old,Session.get(c));assertEquals(oldClient,Session.client(c));assertEquals(1,homeCalls);}
 @Test public void forbiddenIsNotRetriedAsAuthentication()throws Exception{initialStatus=403;try{new Api().freshTrack(song());fail();}catch(ScApi.ApiError e){assertEquals(403,e.status);}assertEquals(0,homeCalls);assertEquals(old,Session.get(c));}
}
