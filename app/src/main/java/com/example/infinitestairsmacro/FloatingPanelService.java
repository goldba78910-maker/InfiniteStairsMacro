package com.example.infinitestairsmacro;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.IBinder;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.WindowManager.LayoutParams;

public class FloatingPanelService extends Service {
    private WindowManager wm;
    private LinearLayout panel;
    private TextView status;
    @Override public void onCreate() {
        super.onCreate(); wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        panel = new LinearLayout(this); panel.setOrientation(LinearLayout.VERTICAL); panel.setPadding(14, 10, 14, 10); panel.setBackgroundColor(0xEE20242A);
        status = new TextView(this); status.setText("계단 매크로 · 대기"); status.setTextColor(0xFFFFFFFF); status.setPadding(4,4,4,8); panel.addView(status);
        Button start = new Button(this); start.setText("시작"); start.setOnClickListener(v -> { TapAccessibilityService s = TapAccessibilityService.instance; if (s != null) { s.startTapping(); status.setText("실행 중 · 20ms 목표"); } else status.setText("접근성 서비스를 먼저 켜세요"); }); panel.addView(start);
        Button stop = new Button(this); stop.setText("정지"); stop.setOnClickListener(v -> { TapAccessibilityService s = TapAccessibilityService.instance; if (s != null) s.stopTapping(); status.setText("정지됨"); }); panel.addView(stop);
        Button close = new Button(this); close.setText("창 닫기"); close.setOnClickListener(v -> stopSelf()); panel.addView(close);
        int type = LayoutParams.TYPE_APPLICATION_OVERLAY;
        LayoutParams p = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, type, LayoutParams.FLAG_NOT_FOCUSABLE | LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START; p.x = 20; p.y = 140; wm.addView(panel, p);
    }
    @Override public void onDestroy() { TapAccessibilityService s = TapAccessibilityService.instance; if (s != null) s.stopTapping(); if (panel != null) wm.removeView(panel); super.onDestroy(); }
    @Override public IBinder onBind(Intent intent) { return null; }
}
