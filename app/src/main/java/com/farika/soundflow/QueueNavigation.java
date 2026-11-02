package com.farika.soundflow;
import java.util.List;
/** Shared bounds for touch, buttons, notifications and media-session actions. */
final class QueueNavigation {
 static boolean multiple(List<String> queue){if(queue.size()<2)return false;String first=queue.get(0);for(String id:queue)if(!first.equals(id))return true;return false;}
 static boolean next(List<String> q,int index,boolean shuffle,boolean wrap,boolean wave){return multiple(q)&&(index+1<q.size()||shuffle||wrap||wave);}
 static boolean previous(List<String> q,int index,boolean shuffle,boolean wrap){return multiple(q)&&(index>0||shuffle||wrap);}
}
