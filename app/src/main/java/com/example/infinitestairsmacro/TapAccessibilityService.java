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
    private volatile String status="접근성 서비스 연결됨";
    private volatile long frames=0, gestures=0;
    private volatile int lastDirection=StairVision.NONE;
    private long lastActionAt=0;

    public String getStatus(){return status;}
    public long getFrames(){return frames;}
    public long getGestures(){return gestures;}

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
                            if(wrapped==null){status="화면 변환 실패";return;}
                            Bitmap copy=wrapped.copy(Bitmap.Config.ARGB_8888,false);
                            if(copy==null){status="화면 복사 실패";return;}
                            frames++;
                            int dir=StairVision.nextDirection(copy);
                            copy.recycle();
                            lastDirection=dir;
                            if(dir==StairVision.NONE) status="화면 분석 중 · 계단 미검출";
                            else if(running && android.os.SystemClock.uptimeMillis()-lastActionAt>=100) sendDirection(dir);
                        }catch(Exception e){status="분석 오류: "+e.getClass().getSimpleName();}
                        finally{
                            if(wrapped!=null) wrapped.recycle();
                            if(buffer!=null) buffer.close();
                            busy=false;
                            if(running) handler.postDelayed(visionLoop,400);
                        }
                    }
                    @Override public void onFailure(int errorCode){
                        status=errorCode==3?"캡처 간격이 너무 짧음 · 재시도 중":errorCode==2?"접근성 캡처 권한 없음":"화면 캡처 실패 · 오류 "+errorCode;
                        busy=false;
                        if(running) handler.postDelayed(visionLoop,errorCode==3?450:900);
                    }
                });
            }catch(Exception e){status="캡처 요청 실패: "+e.getClass().getSimpleName();busy=false;if(running)handler.postDelayed(this,900);}
        }
    };
    private void sendDirection(int direction){
        int width=getResources().getDisplayMetrics().widthPixels;
        int height=getResources().getDisplayMetrics().heightPixels;
        float x=direction==StairVision.TURN?width*.28f:width*.72f;
        Path path=new Path();path.moveTo(x,height*.55f);
        GestureDescription g=new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(path,0,35)).build();
        boolean accepted=dispatchGesture(g,new GestureResultCallback(){
            @Override public void onCompleted(GestureDescription g){gestures++;status="자동 입력 중 · "+(direction==StairVision.TURN?"회전(왼쪽)":"올라가기(오른쪽)");}
            @Override public void onCancelled(GestureDescription g){status="터치 취소됨 · 게임 화면 확인";}
        },null);
        if(accepted){lastActionAt=android.os.SystemClock.uptimeMillis();}else status="터치 전송 거부됨";
    }
    @Override protected void onServiceConnected(){super.onServiceConnected();instance=this;status="접근성 서비스 연결됨";}
    @Override public void onAccessibilityEvent(AccessibilityEvent event){}
    @Override public void onInterrupt(){stopTapping();}
    @Override public void onDestroy(){stopTapping();if(instance==this)instance=null;visionExecutor.shutdownNow();super.onDestroy();}
    public void startTapping(){if(running)return;if(instance==null){status="접근성 서비스 연결 안 됨";return;}running=true;lastActionAt=0;frames=0;gestures=0;status="화면 캡처 시작";handler.post(visionLoop);}
    public void stopTapping(){running=false;handler.removeCallbacks(visionLoop);busy=false;status="정지됨";}
    public boolean isRunning(){return running;}
}
