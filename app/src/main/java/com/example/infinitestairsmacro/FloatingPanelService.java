package com.example.infinitestairsmacro;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.WindowManager.LayoutParams;

public class FloatingPanelService extends Service {
    private WindowManager wm; private LinearLayout panel; private TextView status;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable refresh=new Runnable(){@Override public void run(){
        TapAccessibilityService s=TapAccessibilityService.instance;
        ProjectionCaptureService capture=ProjectionCaptureService.instance;
        if(capture!=null && capture.isRecording()) status.setText("화면 녹화 중 · MP4 저장 중");
        else if(s!=null && s.isRunning()) status.setText(s.getStatus()+"\n분석 "+s.getFrames()+"프레임 · 입력 "+s.getGestures()+"회");
        else if(!ProjectionCaptureService.active && !ProjectionCaptureService.lastError.isEmpty()) status.setText("화면 캡처 실패\n"+ProjectionCaptureService.lastError);
        handler.postDelayed(this,500);
    }};
    @Override public void onCreate(){
        super.onCreate();wm=(WindowManager)getSystemService(WINDOW_SERVICE);
        panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(14,10,14,10);panel.setBackgroundColor(0xEE20242A);
        status=new TextView(this);status.setText("계단 AI · 대기");status.setTextColor(0xFFFFFFFF);status.setPadding(4,4,4,8);panel.addView(status);
        Button start=new Button(this);start.setText("AI 시작");start.setOnClickListener(v->{TapAccessibilityService s=TapAccessibilityService.instance;if(s!=null){s.startTapping();status.setText(s.getStatus());}else status.setText("접근성 서비스를 먼저 켜세요");});panel.addView(start);
        Button stop=new Button(this);stop.setText("정지");stop.setOnClickListener(v->{TapAccessibilityService s=TapAccessibilityService.instance;if(s!=null)s.stopTapping();status.setText("정지됨");});panel.addView(stop);
        Button record=new Button(this);record.setText("화면 녹화 시작 / 종료");record.setOnClickListener(v->{ProjectionCaptureService capture=ProjectionCaptureService.instance;if(capture==null){status.setText("먼저 앱에서 화면 캡처 권한을 허용하세요");return;}if(capture.isRecording()){String path=capture.stopRecording();status.setText("녹화 저장 완료\n"+path);}else if(capture.startRecording()){if(TapAccessibilityService.instance!=null)TapAccessibilityService.instance.stopTapping();status.setText("녹화 중 · AI 분석은 일시 중지됩니다");}else status.setText("녹화 시작 실패\n"+(ProjectionCaptureService.lastError.isEmpty()?"화면 캡처 권한을 다시 연결하세요":ProjectionCaptureService.lastError));});panel.addView(record);
        Button close=new Button(this);close.setText("창 닫기");close.setOnClickListener(v->stopSelf());panel.addView(close);
        LayoutParams p=new LayoutParams(LayoutParams.WRAP_CONTENT,LayoutParams.WRAP_CONTENT,LayoutParams.TYPE_APPLICATION_OVERLAY,LayoutParams.FLAG_NOT_FOCUSABLE|LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
        p.gravity=Gravity.TOP|Gravity.START;p.x=20;p.y=140;wm.addView(panel,p);
        handler.post(refresh);
    }
    @Override public void onDestroy(){handler.removeCallbacks(refresh);TapAccessibilityService s=TapAccessibilityService.instance;if(s!=null)s.stopTapping();if(panel!=null)wm.removeView(panel);super.onDestroy();}
    @Override public IBinder onBind(Intent intent){return null;}
}