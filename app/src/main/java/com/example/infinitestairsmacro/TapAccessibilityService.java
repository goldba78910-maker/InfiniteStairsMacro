package com.example.infinitestairsmacro;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.hardware.HardwareBuffer;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TapAccessibilityService extends AccessibilityService {
    public static volatile TapAccessibilityService instance;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService visionExecutor=Executors.newSingleThreadExecutor();
    private volatile boolean running=false, busy=false;
    private long lastActionAt=0;
    private final Runnable visionLoop=new Runnable(){
        @Override public void run(){
            if(!running || busy) return;
            busy=true;
            try {
                takeScreenshot(Display.DEFAULT_DISPLAY,visionExecutor,new TakeScreenshotCallback(){
                    @Override public void onSuccess(ScreenshotResult result){
                        Bitmap wrapped=null;
                        HardwareBuffer buffer=result.getHardwareBuffer();
                        try{
                            wrapped=Bitmap.wrapHardwareBuffer(buffer,result.getColorSpace());
                            if(wrapped!=null){
                                Bitmap copy=wrapped.copy(Bitmap.Config.ARGB_8888,false);
                                if(copy!=null){
                                    int dir=StairVision.nextDirection(copy);
                                    copy.recycle();
                                    if(dir!=StairVision.NONE && running &&
                                       android.os.SystemClock.uptimeMillis()-lastActionAt>180) sendDirection(dir);
                                }
                            }
                        }catch(Exception ignored){}finally{
                            if(wrapped!=null) wrapped.recycle();
                            buffer.close();
                            busy=false;
                            if(running) handler.postDelayed(visionLoop,180);
                        }
                    }
                    @Override public void onFailure(int errorCode){
                        busy=false;
                        if(running) handler.postDelayed(visionLoop,500);
                    }
                });
            }catch(Exception e){busy=false;if(running)handler.postDelayed(this,500);}
        }
    };
    private void sendDirection(int direction){
        int width=getResources().getDisplayMetrics().widthPixels;
        int height=getResources().getDisplayMetrics().heightPixels;
        float x=direction==StairVision.LEFT?width*.28f:width*.72f;
        Path path=new Path();path.moveTo(x,height*.55f);
        GestureDescription g=new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(path,0,35)).build();
        if(dispatchGesture(g,new GestureResultCallback(){
            @Override public void onCompleted(GestureDescription g){}
            @Override public void onCancelled(GestureDescription g){}
        },null)) lastActionAt=android.os.SystemClock.uptimeMillis();
    }
    @Override protected void onServiceConnected(){super.onServiceConnected();instance=this;}
    @Override public void onAccessibilityEvent(AccessibilityEvent event){}
    @Override public void onInterrupt(){stopTapping();}
    @Override public void onDestroy(){stopTapping();if(instance==this)instance=null;visionExecutor.shutdownNow();super.onDestroy();}
    public void startTapping(){if(running||instance==null)return;running=true;lastActionAt=0;handler.post(visionLoop);}
    public void stopTapping(){running=false;handler.removeCallbacks(visionLoop);}
    public boolean isRunning(){return running;}
}
