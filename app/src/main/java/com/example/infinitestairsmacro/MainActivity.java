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
    private EditText openAi,gemini,grok;
    private EditText addKey(LinearLayout root,String hint,String value){
        EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);e.setText(value);root.addView(e);return e;
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(24,24,24,24);root.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView title=new TextView(this);title.setText("계단 AI 매크로 · 가장 빠른 AI 자동 선택");title.setTextSize(21);root.addView(title);
        TextView info=new TextView(this);info.setText("ChatGPT + Gemini + Grok에 같은 화면을 동시에 보내고, TURN/CLIMB 유효 응답이 가장 먼저 도착한 AI의 명령을 실행합니다. 각 서비스의 API 키와 별도 사용료가 필요합니다. 화면 이미지가 세 회사 서버로 전송됩니다.");info.setTextSize(14);info.setPadding(0,12,0,12);root.addView(info);
        android.content.SharedPreferences p=getSharedPreferences("ai_keys",MODE_PRIVATE);
        openAi=addKey(root,"OpenAI API 키",p.getString("openai",""));
        gemini=addKey(root,"Google Gemini API 키",p.getString("gemini",""));
        grok=addKey(root,"xAI Grok API 키",p.getString("grok",""));
        Button save=new Button(this);save.setText("세 AI API 키 저장");save.setOnClickListener(v->{p.edit().putString("openai",openAi.getText().toString().trim()).putString("gemini",gemini.getText().toString().trim()).putString("grok",grok.getText().toString().trim()).apply();info.setText("API 키를 이 기기에 저장했어. 입력한 서비스만 경쟁에 참여해.");});root.addView(save);
        Button overlay=new Button(this);overlay.setText("오버레이 권한 설정");overlay.setOnClickListener(v->{if(!Settings.canDrawOverlays(this))startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));});root.addView(overlay);
        Button accessibility=new Button(this);accessibility.setText("접근성 설정 열기");accessibility.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));root.addView(accessibility);
        Button capture=new Button(this);capture.setText("화면 캡처 연결 / 권한 허용");capture.setOnClickListener(v->{MediaProjectionManager m=(MediaProjectionManager)getSystemService(Context.MEDIA_PROJECTION_SERVICE);startActivityForResult(m.createScreenCaptureIntent(),REQUEST_CAPTURE);});root.addView(capture);
        Button start=new Button(this);start.setText("플로팅 조작창 띄우기");start.setOnClickListener(v->{if(Settings.canDrawOverlays(this))startService(new Intent(this,FloatingPanelService.class));else startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));});root.addView(start);
        setContentView(root);
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode==REQUEST_CAPTURE&&resultCode==RESULT_OK&&data!=null){Intent s=new Intent(this,ProjectionCaptureService.class);s.putExtra("resultCode",resultCode);s.putExtra("data",data);if(android.os.Build.VERSION.SDK_INT>=26)startForegroundService(s);else startService(s);}}
}