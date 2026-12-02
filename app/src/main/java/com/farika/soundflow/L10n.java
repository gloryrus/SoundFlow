package com.farika.soundflow;

import java.util.Locale;

/** Automatic Russian/English localization driven by the active system locale. */
public final class L10n {
 private L10n(){}

 public static boolean ru(){
  Locale loc=Locale.getDefault();
  return loc!=null&&"ru".equalsIgnoreCase(loc.getLanguage());
 }

 public static String t(String ru,String en){
  return ru()?ru:en;
 }
}
