package com.example.infinitestairsmacro;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

public class TapAccessibilityService extends AccessibilityService {
    public static volatile TapAccessibilityService instance;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private volatile boolean running = false;
    private boolean leftNext = true;
    private long intervalMs = 20;
    private final Runnable tapLoop = new Runnable() {
        @Override public void run() {
            if (!running) return;
            WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
            wm.getDefaultDisplay().getRealMetrics(dm);
            float x = leftNext ? dm.widthPixels * 0.28f : dm.widthPixels * 0.72f;
            float y = dm.heightPixels * 0.55f;
            leftNext = !leftNext;
            Path path = new Path(); path.moveTo(x, y);
            GestureDescription.StrokeDescription stroke = new GestureDescription.StrokeDescription(path, 0, 1);
            GestureDescription gesture = new GestureDescription.Builder().addStroke(stroke).build();
            boolean accepted = dispatchGesture(gesture, new GestureResultCallback() {
                @Override public void onCompleted(GestureDescription g) { if (running) handler.postDelayed(tapLoop, intervalMs); }
                @Override public void onCancelled(GestureDescription g) { if (running) handler.postDelayed(tapLoop, intervalMs); }
            }, null);
            if (!accepted && running) handler.postDelayed(this, intervalMs);
        }
    };
    @Override protected void onServiceConnected() { super.onServiceConnected(); instance = this; }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }
    @Override public void onInterrupt() { stopTapping(); }
    @Override public void onDestroy() { stopTapping(); if (instance == this) instance = null; super.onDestroy(); }
    public void startTapping() { if (running) return; if (instance == null) return; running = true; leftNext = true; handler.post(tapLoop); }
    public void stopTapping() { running = false; handler.removeCallbacks(tapLoop); }
    public boolean isRunning() { return running; }
}
