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
    public String getStatus(){return status;}
    public long getFrames(){return frames;}
    public long getGestures(){return gestures;}
    public boolean isRunning(){return running;}

    public void onCapturedFrame(Bitmap source){
        if(!running||source==null||processing)return;
        android.content.SharedPreferences prefs=getSharedPreferences("ai_keys",MODE_PRIVATE);
        String openAi=prefs.getString("openai","");
        String gemini=prefs.getString("gemini","");
        String grok=prefs.getString("grok","");
        if(openAi.isEmpty()&&gemini.isEmpty()&&grok.isEmpty()){status="ChatGPT/Gemini/Grok API 키를 먼저 입력하세요";return;}
        processing=true;
        final Bitmap frame=source.copy(Bitmap.Config.ARGB_8888,false);
        if(frame==null){processing=false;return;}
        frames++;
        visionExecutor.execute(()->{
            try{
                FastestAiRace.race(frame,openAi,gemini,grok,(direction,provider,detail)->{
                    if(!frame.isRecycled())frame.recycle();
                    processing=false;
                    status=detail;
                    if(running&&direction!=FastestAiRace.WAIT)handler.post(()->sendDirection(direction));
                });
            }catch(Exception e){if(!frame.isRecycled())frame.recycle();processing=false;status="AI 경쟁 오류: "+e.getClass().getSimpleName();}
        });
    }
    private void sendDirection(int direction){
        if(!running||gesturePending)return;
        gesturePending=true;
        int width=getResources().getDisplayMetrics().widthPixels,height=getResources().getDisplayMetrics().heightPixels;
        float x=direction==GrokVision.TURN?width*.17f:width*.83f;
        Path path=new Path();path.moveTo(x,height*.83f);
        GestureDescription g=new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,40)).build();
        boolean accepted=dispatchGesture(g,new GestureResultCallback(){
            @Override public void onCompleted(GestureDescription g){gesturePending=false;gestures++;status="AI 입력 완료 · "+(direction==GrokVision.TURN?"회전":"올라가기");}
            @Override public void onCancelled(GestureDescription g){gesturePending=false;status="터치 취소됨 · 게임 화면 확인";}
        },null);
        if(!accepted){gesturePending=false;status="터치 전송 거부됨";}
    }
    @Override protected void onServiceConnected(){super.onServiceConnected();instance=this;status="접근성 서비스 연결됨";}
    @Override public void onAccessibilityEvent(AccessibilityEvent event){}
    @Override public void onInterrupt(){stopTapping();}
    @Override public void onDestroy(){stopTapping();if(instance==this)instance=null;visionExecutor.shutdownNow();super.onDestroy();}
    public void startTapping(){if(instance==null){status="접근성 서비스 연결 안 됨";return;}running=true;frames=0;gestures=0;status=ProjectionCaptureService.active?"Grok 4.7 화면 분석 시작":"화면 캡처 연결 필요 · 앱에서 권한 허용";}
    public void stopTapping(){running=false;gesturePending=false;status="정지됨";}
}