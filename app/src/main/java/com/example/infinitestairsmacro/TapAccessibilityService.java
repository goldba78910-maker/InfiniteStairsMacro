package com.example.infinitestairsmacro;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TapAccessibilityService extends AccessibilityService {
    public static volatile TapAccessibilityService instance;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService visionExecutor=Executors.newSingleThreadExecutor();
    private volatile boolean running=false,processing=false,gesturePending=false;
    private volatile String status="접근성 서비스 연결됨";
    private volatile long frames=0,gestures=0;
    private volatile long lastActionAt=0,lastFrameAt=0;
    public String getStatus(){return status;}
    public long getFrames(){return frames;}
    public long getGestures(){return gestures;}
    public boolean isRunning(){return running;}

    public void onCapturedFrame(Bitmap source){
        if(!running||source==null||processing)return;
        long now=android.os.SystemClock.uptimeMillis();
        lastFrameAt=now;processing=true;
        final Bitmap frame=source.copy(Bitmap.Config.ARGB_8888,false);
        if(frame==null){processing=false;return;}
        visionExecutor.execute(()->{
            try{
                int dir=StairVision.nextDirection(frame);frames++;
                if(dir==StairVision.NONE)status="화면 분석 중 · 방향 판단 대기";
                else if(running)handler.post(()->sendDirection(dir));
            }catch(Exception e){status="분석 오류: "+e.getClass().getSimpleName();}
            finally{frame.recycle();processing=false;}
        });
    }
    private void sendDirection(int direction){
        if(!running||gesturePending)return;
        gesturePending=true;
        int width=getResources().getDisplayMetrics().widthPixels,height=getResources().getDisplayMetrics().heightPixels;
        float x=direction==StairVision.TURN?width*.17f:width*.83f;
        Path path=new Path();path.moveTo(x,height*.83f);
        GestureDescription g=new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,70)).build();
        boolean accepted=dispatchGesture(g,new GestureResultCallback(){
            @Override public void onCompleted(GestureDescription g){gesturePending=false;gestures++;status="자동 입력 중 · "+(direction==StairVision.TURN?"회전(왼쪽)":"올라가기(오른쪽)");}
            @Override public void onCancelled(GestureDescription g){gesturePending=false;status="터치 취소됨 · 게임 화면 확인";}
        },null);
        if(accepted){
            lastActionAt=android.os.SystemClock.uptimeMillis();
            // Keep the gate until Android confirms completion/cancellation.
            // A timer here can dispatch overlapping gestures and cancel taps.
        }else {gesturePending=false;status="터치 전송 거부됨";}
    }
    @Override protected void onServiceConnected(){super.onServiceConnected();instance=this;status="접근성 서비스 연결됨";}
    @Override public void onAccessibilityEvent(AccessibilityEvent event){}
    @Override public void onInterrupt(){stopTapping();}
    @Override public void onDestroy(){stopTapping();if(instance==this)instance=null;visionExecutor.shutdownNow();super.onDestroy();}
    public void startTapping(){if(instance==null){status="접근성 서비스 연결 안 됨";return;}running=true;StairVision.reset();frames=0;gestures=0;lastActionAt=0;lastFrameAt=0;status=ProjectionCaptureService.active?"100ms 화면 분석 시작":"화면 캡처 연결 필요 · 앱에서 권한 허용";}
    public void stopTapping(){running=false;gesturePending=false;status="정지됨";}
}