package com.farika.soundflow;
import android.app.*;import android.content.*;import android.os.*;import android.view.*;import android.webkit.*;import android.widget.*;
import java.security.*;import java.util.*;import java.time.Duration;
import org.json.JSONObject;import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.*;import org.robolectric.annotation.Config;import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=android.app.Application.class)
public class NativeVerificationTest {
 static final String URL="https://geo.captcha-delivery.com/captcha/?SYNTHETIC_NATIVE_CHECK";
 ActivityController<FakeActivity> controller;Context c;
 public static class FakeActivity extends NativeVerificationActivity {
  FakeWeb browser;protected WebView createWebView(){browser=new FakeWeb(this);browser.noPageCallback=getIntent().getBooleanExtra("noPageCallback",false);browser.noJsCallback=getIntent().getBooleanExtra("noJsCallback",false);browser.rejectLaunch=getIntent().getBooleanExtra("rejectLaunch",false);return browser;}
 }
 public static class FakeWeb extends WebView {
  String page="",base="",html="",history="";List<String> scripts=new ArrayList<>();boolean passed; boolean noPageCallback,noJsCallback,rejectLaunch;
  FakeWeb(Context c){super(c);}
  public String getUrl(){return page;}
  public void loadDataWithBaseURL(String b,String data,String mime,String enc,String history){base=b;page="about:blank";html=data;this.history=history;if(!noPageCallback)getWebViewClient().onPageFinished(this,b);}
  public void evaluateJavascript(String js,ValueCallback<String> cb){scripts.add(js);if(cb!=null&&!noJsCallback){if(js.startsWith("JSON.stringify"))cb.onReceiveValue(JSONObject.quote(passed?"{\"passed\":true}":"{}"));else cb.onReceiveValue(rejectLaunch?"false":"true");}}
 }
 @Before public void setup()throws Exception{c=RuntimeEnvironment.getApplication();c.getSharedPreferences("profile",0).edit().putString("id","123").commit();Provider p=new Provider("VolnaSyntheticKeyStore",1.0,"test only"){};p.put("KeyStore.AndroidKeyStore",WarmWriterTest.MemoryStore.class.getName());Security.insertProviderAt(p,1);Session.put(c,"OAuth SYNTHETIC_VERIFICATION_TOKEN_12345","SYNTHETIC_CLIENT_12345");CookieManager.getInstance().removeAllCookies(null);}
 @After public void cleanup(){if(controller!=null)controller.destroy();Security.removeProvider("VolnaSyntheticKeyStore");}
 Intent ticket(){return new Intent(c,FakeActivity.class).putExtra("owner","123").putExtra("challengeUrl",URL).putExtra("issuedAt",SystemClock.elapsedRealtime()).putExtra("agent","SYNTHETIC_ORIGINAL_REQUEST_AGENT").putExtra("localRoute",false);}
 FakeActivity open(Intent i){controller=Robolectric.buildActivity(FakeActivity.class,i).setup();return controller.get();}
 List<View> all(View v){List<View> out=new ArrayList<>();out.add(v);if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)out.addAll(all(g.getChildAt(i)));}return out;}
 String text(Activity a){StringBuilder s=new StringBuilder();for(View v:all(a.getWindow().getDecorView()))if(v instanceof TextView)s.append(((TextView)v).getText()).append('\n');return s.toString();}
 Button back(Activity a){for(View v:all(a.getWindow().getDecorView()))if(v instanceof Button&&((Button)v).getText().toString().startsWith("Вернуться"))return (Button)v;throw new AssertionError();}
 @Test public void exactProviderUrlIsEmbeddedWithoutLoadingWebsite(){FakeActivity a=open(ticket());assertEquals("https://api-v2.soundcloud.com/",a.browser.base);assertFalse(a.browser.html.contains("fetch"));assertEquals(1,a.browser.scripts.size());assertTrue(a.browser.scripts.get(0).contains(URL));assertFalse(a.browser.scripts.get(0).contains("Authorization"));assertEquals("SYNTHETIC_ORIGINAL_REQUEST_AGENT",a.browser.getSettings().getUserAgentString());assertFalse(text(a).contains("Выполнить"));assertFalse(text(a).contains("SYNTHETIC_NATIVE_CHECK"));}
 @Test public void displayUrlAboutBlankDoesNotBlockChallenge(){FakeActivity a=open(ticket());assertEquals("about:blank",a.browser.getUrl());assertTrue(text(a).contains("Пройдите проверку"));assertEquals("https://api-v2.soundcloud.com/",a.browser.history);assertEquals(1,a.browser.scripts.size());}
 @Test public void missingPageCallbacksUsePollingFallback(){FakeActivity a=open(ticket().putExtra("noPageCallback",true));assertEquals(0,a.browser.scripts.size());Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600));assertTrue(text(a).contains("Пройдите проверку"));assertEquals(1,a.browser.scripts.size());}
 @Test public void missingJsCallbackEndsOpeningAfterFifteenSeconds(){FakeActivity a=open(ticket().putExtra("noJsCallback",true));Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(16));assertTrue(text(a).contains("HOST_NOT_READY"));assertEquals(1,a.browser.scripts.size());back(a).performClick();assertEquals(Activity.RESULT_CANCELED,Shadows.shadowOf(a).getResultCode());}
 @Test public void rejectedOriginNeverClaimsChallengeDisplayed(){FakeActivity a=open(ticket().putExtra("rejectLaunch",true));assertFalse(text(a).contains("Пройдите проверку SoundCloud"));Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(16));assertTrue(text(a).contains("HOST_NOT_READY"));}
 @Test public void repeatedPageCallbacksCannotInsertAnotherFrame(){FakeActivity a=open(ticket());a.browser.getWebViewClient().onPageFinished(a.browser,"about:blank");a.browser.getWebViewClient().onPageCommitVisible(a.browser,"about:blank");assertEquals(1,a.browser.scripts.size());}
 @Test public void providerResponseAndApplicableCookieAllowReturningButNoWrite(){FakeActivity a=open(ticket());CookieManager.getInstance().setCookie("https://api-v2.soundcloud.com/","datadome=SYNTHETIC_COOKIE; Path=/; Secure");a.browser.passed=true;Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600));assertTrue(text(a).contains("Ответ проверки получен"));back(a).performClick();Shadows.shadowOf(Looper.getMainLooper()).idle();assertEquals(Activity.RESULT_OK,Shadows.shadowOf(a).getResultCode());Intent result=Shadows.shadowOf(a).getResultIntent();assertTrue(result.getBooleanExtra("verificationOnly",false));assertEquals("123",result.getStringExtra("owner"));assertFalse(result.hasExtra("op"));assertFalse(result.hasExtra("track"));for(String js:a.browser.scripts)assertFalse(js.contains("fetch("));}
 @Test public void responseWithoutApiCookieIsNotConfirmed(){FakeActivity a=open(ticket());a.browser.passed=true;Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600));assertTrue(text(a).contains("cookie для нативного API не появился"));back(a).performClick();Shadows.shadowOf(Looper.getMainLooper()).idle();assertEquals(Activity.RESULT_CANCELED,Shadows.shadowOf(a).getResultCode());}
 @Test public void otherOriginNeverOpensWebView(){FakeActivity a=open(ticket().putExtra("challengeUrl","https://example.invalid/check"));assertNull(a.browser);assertTrue(text(a).contains("недоступна"));}
 @Test public void staleUrlNeverOpensWebView(){Intent i=ticket();Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(6));FakeActivity a=open(i);assertNull(a.browser);}
 @Test public void missingTimestampIsRejected(){Intent i=ticket();i.removeExtra("issuedAt");FakeActivity a=open(i);assertNull(a.browser);}
 @Test public void differentOwnerIsRejected(){FakeActivity a=open(ticket().putExtra("owner","999"));assertNull(a.browser);}
 @Test public void changedRouteIsRejected(){FakeActivity a=open(ticket().putExtra("localRoute",true));assertNull(a.browser);}
 @Test public void changedSessionCannotConfirmProviderResponse(){FakeActivity a=open(ticket());c.getSharedPreferences("profile",0).edit().putString("id","999").commit();a.browser.passed=true;Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600));assertTrue(text(a).contains("Сессия или маршрут изменились"));back(a).performClick();Shadows.shadowOf(Looper.getMainLooper()).idle();assertEquals(Activity.RESULT_CANCELED,Shadows.shadowOf(a).getResultCode());}
 @Test public void closeWithoutProviderResponseNeverMeansSuccess(){FakeActivity a=open(ticket());back(a).performClick();Shadows.shadowOf(Looper.getMainLooper()).idle();assertEquals(Activity.RESULT_CANCELED,Shadows.shadowOf(a).getResultCode());}
}
