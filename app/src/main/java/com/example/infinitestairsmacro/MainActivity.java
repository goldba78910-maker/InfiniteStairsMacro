package com.example.infinitestairsmacro;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private static final int REQUEST_CAPTURE=4102;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(28,36,28,28);root.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView title=new TextView(this);title.setText("계단 AI 매크로 · Grok 4.7");title.setTextSize(24);root.addView(title);
        TextView info=new TextView(this);
        info.setText("Grok 4.7 비전 AI가 게임 화면을 분석해 다음 행동을 결정합니다.\n화면 이미지는 분석을 위해 xAI 서버로 전송되며 API 사용료가 발생할 수 있습니다.");
        info.setTextSize(14);info.setPadding(0,18,0,12);root.addView(info);
        EditText apiKey=new EditText(this);apiKey.setSingleLine(true);apiKey.setHint("xAI API 키 (xai-...)");
        apiKey.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        apiKey.setText(getSharedPreferences("grok_config",MODE_PRIVATE).getString("api_key",""));root.addView(apiKey);
        Button saveKey=new Button(this);saveKey.setText("Grok API 키 저장");
        saveKey.setOnClickListener(v->{getSharedPreferences("grok_config",MODE_PRIVATE).edit().putString("api_key",apiKey.getText().toString().trim()).apply();info.setText("Grok API 키를 이 기기에 저장했어.");});root.addView(saveKey);
        Button overlay=new Button(this);overlay.setText("오버레이 권한 설정");overlay.setOnClickListener(v->{if(!Settings.canDrawOverlays(this))startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));});root.addView(overlay);
        Button accessibility=new Button(this);accessibility.setText("접근성 설정 열기");accessibility.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));root.addView(accessibility);
        Button capture=new Button(this);capture.setText("화면 캡처 연결 / 권한 허용");capture.setOnClickListener(v->{MediaProjectionManager m=(MediaProjectionManager)getSystemService(Context.MEDIA_PROJECTION_SERVICE);startActivityForResult(m.createScreenCaptureIntent(),REQUEST_CAPTURE);});root.addView(capture);
        Button start=new Button(this);start.setText("플로팅 조작창 띄우기");start.setOnClickListener(v->{if(Settings.canDrawOverlays(this))startService(new Intent(this,FloatingPanelService.class));else startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));});root.addView(start);
        setContentView(root);
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode==REQUEST_CAPTURE&&resultCode==RESULT_OK&&data!=null){Intent s=new Intent(this,ProjectionCaptureService.class);s.putExtra("resultCode",resultCode);s.putExtra("data",data);if(android.os.Build.VERSION.SDK_INT>=26)startForegroundService(s);else startService(s);}}
}