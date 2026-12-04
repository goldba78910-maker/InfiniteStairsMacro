package com.example.infinitestairsmacro;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(28, 36, 28, 28);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView title = new TextView(this);
        title.setText("계단 AI 매크로"); title.setTextSize(26);
        root.addView(title);
        TextView info = new TextView(this);
        info.setText("1) 다른 앱 위에 표시 권한 허용\n2) 접근성 서비스 켜기\n3) 플로팅 창 실행 후 게임에서 AI 시작\n\n화면을 캡처해 계단 방향을 분석하고 자동 터치합니다.\n분석 속도와 입력 성공 여부는 플로팅 창에서 확인하세요.\n현재 버전은 화면 색상 기반 분석이며 실제 게임 화면에 따라 오인식할 수 있습니다.");
        info.setTextSize(16); info.setPadding(0, 24, 0, 24);
        root.addView(info);
        Button overlay = new Button(this); overlay.setText("오버레이 권한 설정");
        overlay.setOnClickListener(v -> { if (!Settings.canDrawOverlays(this)) startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); });
        root.addView(overlay);
        Button accessibility = new Button(this); accessibility.setText("접근성 설정 열기");
        accessibility.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(accessibility);
        Button start = new Button(this); start.setText("플로팅 조작창 띄우기");
        start.setOnClickListener(v -> { if (Settings.canDrawOverlays(this)) startService(new Intent(this, FloatingPanelService.class)); else startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); });
        root.addView(start);
        setContentView(root);
    }
}
