package com.farika.soundflow;
public final class AccountBrowserProfileTest {
 private static int checks;
 private static void check(boolean b,String n){if(!b)throw new AssertionError(n);checks++;}
 public static void main(String[] args){
  for(String version:new String[]{"69.0.3497.100","131.0.0.0","145.0.7632.0"}){
   String original="Mozilla/5.0 (Linux; Android 13; Pixel 7 Build/TQ3A; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/"+version+" Mobile Safari/537.36";
   String desktop=AccountBrowserProfile.desktop(original);
   check(!desktop.contains("Android"),"desktop platform");
   check(!desktop.contains("; wv"),"no embedded mode marker");
   check(!desktop.contains(" Mobile "),"no mobile routing marker");
   check(!desktop.contains("Version/4.0"),"no old Android wrapper version");
   check(desktop.contains("Chrome/"+version),"real Chromium version preserved");
   check(desktop.contains("AppleWebKit/537.36"),"real WebKit identifier preserved");
   check(desktop.equals(AccountBrowserProfile.desktop(desktop)),"idempotent");
  }
  check(AccountBrowserProfile.desktop(null).equals(""),"null safe");
  check(AccountBrowserProfile.desktop("").equals(""),"empty safe");
  String safari="Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 Version/17.0 Safari/605.1.15";
  check(AccountBrowserProfile.desktop(safari).equals(safari),"non Android unchanged");
  String chrome="Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
  check(AccountBrowserProfile.desktop(chrome).equals(chrome),"desktop unchanged");
  System.out.println("AccountBrowserProfileTest: "+checks+" PASS");
  if(args.length>0)System.out.print(AccountBrowserProfile.desktop(args[0]));
 }
}
