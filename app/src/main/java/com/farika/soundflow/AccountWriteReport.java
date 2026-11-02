package com.farika.soundflow;
import org.json.*;
/** Only fixed enums, counters and durations; never stringify provider results. */
final class AccountWriteReport {
 static String allow(String value,String allowed){for(String s:allowed.split(","))if(s.equals(value))return s;return "UNKNOWN";}
 static String stage(String value){return allow(value,"VALIDATE,READ_ACCOUNT,WRITE_LIKE,WRITE_UNLIKE,READ_PLAYLIST,WRITE_CREATE,WRITE_ADD,WRITE_REMOVE");}
 static long number(JSONObject o,String key,long max){long n=o.optLong(key,-1);return n<0?-1:Math.min(n,max);}
 static String render(JSONObject d){if(d==null)return "stage=UNOBSERVED";
  StringBuilder s=new StringBuilder("stage=").append(stage(d.optString("stage"))).append("; method=").append(allow(d.optString("method"),"GET,PUT,POST,DELETE"));
  for(String k:new String[]{"http","apiCalls","readCalls","writeCalls","responses","totalMs"})s.append("; ").append(k).append('=').append(number(d,k,k.equals("totalMs")?600000:1000));
  s.append("; identityCache=").append(d.optBoolean("identityCache")).append("; identityShared=").append(d.optBoolean("identityShared"));JSONArray events=d.optJSONArray("events");s.append("; trace=[");
  if(events!=null)for(int i=0;i<Math.min(events.length(),4);i++){JSONObject e=events.optJSONObject(i);if(e==null)continue;if(i>0)s.append(',');s.append(stage(e.optString("stage"))).append('/').append(allow(e.optString("method"),"GET,PUT,POST,DELETE")).append(':').append(number(e,"http",599)).append('@').append(number(e,"ms",600000)).append("ms/").append(allow(e.optString("kind"),"JSON,HTML,OTHER,EMPTY,UNKNOWN"));}
  return s.append(']').toString();
 }
}
