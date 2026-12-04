package com.example.infinitestairsmacro;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;\nimport android.widget.EditText;\nimport android.text.InputType;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private static final int REQUEST_CAPTURE=4102;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(28,36,28,28);root.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView title=new TextView(this);title.setText("계단 AI 매크로");title.setTextSize(26);root.addView(title);
        TextView info=new TextView(this);info.setText("1) 다른 앱 위에 표시 권한 허용\n2) 접근성 서비스 켜기\n3) 화면 캡처 권한 허용\n4) 플로팅 창에서 AI 시작\n\nMediaProjection 화면 스트림을 사용해 약 100ms 간격으로 최신 프레임을 분석합니다.\n화면 캡처는 안드로이드 시스템 확인창에서 허용해야 합니다.");info.setTextSize(16);info.setPadding(0,24,0,24);root.addView(info);
        Button overlay=new Button(this);overlay.setText("오버레이 권한 설정");overlay.setOnClickListener(v->{if(!Settings.canDrawOverlays(this))startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));});root.addView(overlay);
        Button accessibility=new Button(this);accessibility.setText("접근성 설정 열기");accessibility.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));root.addView(accessibility);
        Button capture=new Button(this);capture.setText("화면 캡처 연결 / 권한 허용");capture.setOnClickListener(v->{MediaProjectionManager m=(MediaProjectionManager)getSystemService(Context.MEDIA_PROJECTION_SERVICE);startActivityForResult(m.createScreenCaptureIntent(),REQUEST_CAPTURE);});root.addView(capture);
        Button start=new Button(this);start.setText("플로팅 조작창 띄우기");start.setOnClickListener(v->{if(Settings.canDrawOverlays(this))startService(new Intent(this,FloatingPanelService.class));else startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));});root.addView(start);
        setContentView(root);
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode==REQUEST_CAPTURE&&resultCode==RESULT_OK&&data!=null){Intent s=new Intent(this,ProjectionCaptureService.class);s.putExtra("resultCode",resultCode);s.putExtra("data",data);if(android.os.Build.VERSION.SDK_INT>=26)startForegroundService(s);else startService(s);}}
}