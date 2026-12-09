package com.farika.soundflow;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Session values stay on-device; never written to logs or network query strings. */
public final class Session {
 private static SecretKey key() throws Exception {
  KeyStore k=KeyStore.getInstance("AndroidKeyStore");k.load(null);
  if(k.containsAlias("volna_session"))return (SecretKey)k.getKey("volna_session",null);
  KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
  g.init(new KeyGenParameterSpec.Builder("volna_session",KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());return g.generateKey();
 }
 public static void put(Context c,String token)throws Exception{put(c,token,"");}
 public static void put(Context c,String token,String client)throws Exception{
  Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());
  String value=Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(cipher.doFinal(token.getBytes("UTF-8")),Base64.NO_WRAP);
  if(!c.getSharedPreferences("session",0).edit().putString("encrypted",value).putString("client",client.matches("[A-Za-z0-9_-]{16,256}")?client:"").commit())throw new Exception(L10n.t("Не удалось сохранить сессию","Could not save session"));
 }
 /** Non-secret actual WebView UA, saved only when a visible browser is opened. */
 public static void rememberBrowser(Context c,String agent){if(agent!=null&&agent.length()<=1024&&!agent.contains("\r")&&!agent.contains("\n"))c.getSharedPreferences("session",0).edit().putString("browserAgent",agent).apply();}
 public static String browserAgent(Context c){return c.getSharedPreferences("session",0).getString("browserAgent","");}
 /** Clears legacy desktop-spoofed Android WebView UA and stale challenge cookies bound to it without touching sign-in session. */
 public static void migrateLegacyBrowserAgent(Context c){
  android.content.SharedPreferences p=c.getSharedPreferences("session",0);
  String saved=p.getString("browserAgent","");
  if(!saved.contains("X11; Linux x86_64"))return;
  p.edit().remove("browserAgent").apply();
  try{
   android.webkit.CookieManager cm=android.webkit.CookieManager.getInstance();
   cm.setCookie("https://soundcloud.com/","datadome=; Domain=.soundcloud.com; Path=/; Max-Age=0; Secure");
   cm.setCookie("https://api-v2.soundcloud.com/","datadome=; Path=/; Max-Age=0; Secure");
   cm.flush();
  }catch(RuntimeException ignored){}
 }
 public static String client(Context c){return c.getSharedPreferences("session",0).getString("client","");}
 public static void migrateClient(Context c){android.content.SharedPreferences p=c.getSharedPreferences("session",0);if(!p.contains("client")&&!get(c).isEmpty()){String id=c.getSharedPreferences("web_config",0).getString("id","");p.edit().putString("client",id.matches("[A-Za-z0-9_-]{16,256}")?id:"").apply();}}
 public static String get(Context c){try{
  String s=c.getSharedPreferences("session",0).getString("encrypted","");if(s.isEmpty())return "";String[] p=s.split(":",2);
  Cipher ci=Cipher.getInstance("AES/GCM/NoPadding");ci.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(p[0],Base64.NO_WRAP)));return new String(ci.doFinal(Base64.decode(p[1],Base64.NO_WRAP)),"UTF-8");
 }catch(Exception e){return "";}}
 public static void clear(Context c){ScApi.clearStreamCache();c.getSharedPreferences("session",0).edit().clear().commit();}
}
