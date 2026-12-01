package com.farika.soundflow;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import java.util.function.IntConsumer;

/** Intercepts horizontal track swipes and optional interactive vertical drag gestures without breaking SeekBar or clicks. */
public final class TrackSwipeLayout extends LinearLayout {
 public interface VerticalDragListener {
  void onStart();
  void onDrag(float offsetPx);
  void onEnd(float offsetPx,float velocityPxPerSec,boolean cancelled);
 }

 private final TrackSwipe gesture=new TrackSwipe();
 private final float density;
 private final IntConsumer action;
 private IntConsumer verticalAction;
 private VerticalDragListener verticalDrag;
 private int verticalDirection;
 private boolean blocked,dragged,verticalDragging;
 private int pointer=-1;
 private float downX,downY,rawDownX,rawDownY,lastRawY,rawVelY;
 private long downTime,lastTime;

 public TrackSwipeLayout(Context context,IntConsumer action){
  super(context);
  density=context.getResources().getDisplayMetrics().density;
  this.action=action;
 }
 public void setVerticalAction(int direction,IntConsumer action){
  verticalDirection=direction;
  verticalAction=action;
  verticalDrag=null;
 }
 public void setVerticalDrag(int direction,VerticalDragListener listener){
  verticalDirection=direction;
  verticalDrag=listener;
  verticalAction=null;
 }

 private void begin(MotionEvent e){
  dragged=false;
  verticalDragging=false;
  downX=e.getX();
  downY=e.getY();
  rawDownX=e.getRawX();
  rawDownY=e.getRawY();
  lastRawY=rawDownY;
  rawVelY=0f;
  downTime=e.getEventTime();
  lastTime=downTime;
  gesture.cancel();
  blocked=e.getPointerCount()!=1||seekAt(this,e.getX(),e.getY());
  pointer=e.getPointerId(0);
  if(!blocked)gesture.begin(e.getX()/density,e.getY()/density,e.getEventTime());
 }
 private void trackVelocity(MotionEvent e){
  long now=e.getEventTime();
  long dt=now-lastTime;
  if(dt>0){
   float inst=(e.getRawY()-lastRawY)*1000f/dt;
   rawVelY=lastTime==downTime?inst:(rawVelY*0.45f+inst*0.55f);
   lastRawY=e.getRawY();
   lastTime=now;
  }
 }
 private void moved(MotionEvent e){
  if(Math.abs(e.getRawX()-rawDownX)>=18*density||Math.abs(e.getRawY()-rawDownY)>=18*density)dragged=true;
 }
 private boolean tryStartVerticalDrag(MotionEvent e){
  if(verticalDrag==null||verticalDirection==0||verticalDragging)return false;
  float rawDy=e.getRawY()-rawDownY;
  float rawDx=Math.abs(e.getRawX()-rawDownX);
  if(rawDy*verticalDirection>10*density&&Math.abs(rawDy)>rawDx*1.2f){
   verticalDragging=true;
   dragged=true;
   gesture.cancel();
   if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
   verticalDrag.onStart();
   verticalDrag.onDrag(Math.max(0f,rawDy*verticalDirection));
   return true;
  }
  return false;
 }
 private void finishVerticalDrag(MotionEvent e,boolean cancelled){
  float offset=Math.max(0f,(e.getRawY()-rawDownY)*verticalDirection);
  float vel=(e.getEventTime()-lastTime>120)?0f:rawVelY*verticalDirection;
  verticalDragging=false;
  blocked=true;
  pointer=-1;
  VerticalDragListener listener=verticalDrag;
  if(listener!=null)listener.onEnd(offset,vel,cancelled);
 }
 private void cancel(){
  gesture.cancel();
  blocked=true;
  pointer=-1;
  verticalDragging=false;
 }
 private boolean valid(MotionEvent e){return !blocked&&e.getPointerCount()==1&&e.getPointerId(0)==pointer;}

 @Override public boolean onInterceptTouchEvent(MotionEvent e){
  switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN:begin(e);return false;
   case MotionEvent.ACTION_POINTER_DOWN:case MotionEvent.ACTION_POINTER_UP:case MotionEvent.ACTION_CANCEL:
    if(verticalDragging){finishVerticalDrag(e,true);return true;}
    cancel();return false;
   case MotionEvent.ACTION_MOVE:
    moved(e);
    trackVelocity(e);
    if(!valid(e))return false;
    if(verticalDragging)return true;
    if(tryStartVerticalDrag(e))return true;
    return vertical(e)||gesture.move(e.getX()/density,e.getY()/density);
   default:return false;
  }
 }
 @Override public boolean onTouchEvent(MotionEvent e){
  switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN:begin(e);return !blocked;
   case MotionEvent.ACTION_POINTER_DOWN:case MotionEvent.ACTION_POINTER_UP:case MotionEvent.ACTION_CANCEL:
    if(verticalDragging){finishVerticalDrag(e,true);return true;}
    cancel();return true;
   case MotionEvent.ACTION_MOVE:
    moved(e);
    trackVelocity(e);
    if(!valid(e))return !blocked;
    if(verticalDragging){
     verticalDrag.onDrag(Math.max(0f,(e.getRawY()-rawDownY)*verticalDirection));
     return true;
    }
    if(tryStartVerticalDrag(e))return true;
    gesture.move(e.getX()/density,e.getY()/density);
    return !blocked;
   case MotionEvent.ACTION_UP:
    if(verticalDragging){finishVerticalDrag(e,false);return true;}
    if(!valid(e)){cancel();return false;}
    moved(e);
    int direction=gesture.finish(e.getX()/density,e.getY()/density,e.getEventTime());
    pointer=-1;
    if(vertical(e)){verticalAction.accept(verticalDirection);}
    else if(direction!=TrackSwipe.NONE)action.accept(direction);
    else if(!dragged&&isClickable()&&Math.abs(e.getX()-downX)<18*density&&Math.abs(e.getY()-downY)<18*density)performClick();
    return true;
   default:return !blocked;
  }
 }
 @Override public boolean performClick(){return super.performClick();}
 private boolean vertical(MotionEvent e){float dy=(e.getY()-downY)/density,dx=Math.abs(e.getX()-downX)/density;return verticalAction!=null&&dy*verticalDirection>64&&Math.abs(dy)>dx*1.6f;}
 private static boolean seekAt(View view,float x,float y){
  if(view.getVisibility()!=View.VISIBLE||x<0||y<0||x>=view.getWidth()||y>=view.getHeight())return false;
  if(view instanceof SeekBar)return true;
  if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=group.getChildCount()-1;i>=0;i--){View child=group.getChildAt(i);if(seekAt(child,x+group.getScrollX()-child.getX(),y+group.getScrollY()-child.getY()))return true;}}
  return false;
 }
}
