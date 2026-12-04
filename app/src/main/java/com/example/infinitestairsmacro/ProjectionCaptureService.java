package com.example.infinitestairsmacro;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import java.nio.ByteBuffer;

public class ProjectionCaptureService extends Service {
    public static volatile boolean active=false;
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private long lastFrame=0;
    private final Handler handler=new Handler(Looper.getMainLooper());
    @Override public void onCreate(){super.onCreate();createChannel();}
    private void createChannel(){if(Build.VERSION.SDK_INT>=26){NotificationChannel c=new NotificationChannel("capture","화면 분석",NotificationManager.IMPORTANCE_LOW);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(c);}}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null)return START_NOT_STICKY;
        int code=intent.getIntExtra("resultCode",0);Intent data=intent.getParcelableExtra("data");
        if(data==null){stopSelf();return START_NOT_STICKY;}
        Notification n=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"capture").setContentTitle("계단 매크로 화면 분석").setContentText("화면을 약 100ms 간격으로 분석합니다").setSmallIcon(android.R.drawable.ic_menu_view).build():new Notification.Builder(this).setContentTitle("계단 매크로 화면 분석").setSmallIcon(android.R.drawable.ic_menu_view).build();
        if(Build.VERSION.SDK_INT>=29)startForeground(77,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);else startForeground(77,n);
        try{
            MediaProjectionManager m=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);projection=m.getMediaProjection(code,data);
            projection.registerCallback(new MediaProjection.Callback(){@Override public void onStop(){active=false;stopSelf();}},handler);
            android.util.DisplayMetrics dm=getResources().getDisplayMetrics();int w=dm.widthPixels,h=dm.heightPixels,dpi=dm.densityDpi;
            reader=ImageReader.newInstance(w,h,android.graphics.PixelFormat.RGBA_8888,3);
            reader.setOnImageAvailableListener(this::consume,handler);
            display=projection.createVirtualDisplay("StairMacroCapture",w,h,dpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,handler);active=true;
        }catch(Exception e){active=false;stopSelf();}
        return START_NOT_STICKY;
    }
    private void consume(ImageReader r){
        Image image=null;
        try{
            image=r.acquireLatestImage();if(image==null)return;
            long now=SystemClock.uptimeMillis();if(now-lastFrame<95)return;lastFrame=now;
            Image.Plane p=image.getPlanes()[0];ByteBuffer b=p.getBuffer();int w=image.getWidth(),h=image.getHeight(),pixel=p.getPixelStride(),row=p.getRowStride();
            byte[] bytes=new byte[b.remaining()];b.get(bytes);int sw=w/2,sh=h/2;int[] colors=new int[sw*sh];
            for(int y=0;y<sh;y++){int base=(y*2)*row;for(int x=0;x<sw;x++){int i=base+(x*2)*pixel;if(i+3<bytes.length){int rr=bytes[i]&255,gg=bytes[i+1]&255,bb=bytes[i+2]&255,aa=bytes[i+3]&255;colors[y*sw+x]=(aa<<24)|(rr<<16)|(gg<<8)|bb;}}}
            Bitmap bmp=Bitmap.createBitmap(colors,sw,sh,Bitmap.Config.ARGB_8888);
            TapAccessibilityService s=TapAccessibilityService.instance;if(s!=null)s.onCapturedFrame(bmp);bmp.recycle();
        }catch(Exception ignored){}finally{if(image!=null)image.close();}
    }
    @Override public void onDestroy(){active=false;if(display!=null)display.release();if(reader!=null)reader.close();if(projection!=null)projection.stop();stopForeground(true);super.onDestroy();}
    @Override public IBinder onBind(Intent i){return null;}
}