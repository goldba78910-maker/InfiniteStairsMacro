package com.example.infinitestairsmacro;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.MediaRecorder;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import java.io.File;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ProjectionCaptureService extends Service {
    public static volatile boolean active=false;
    public static volatile ProjectionCaptureService instance;
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private MediaRecorder recorder;
    private boolean recording=false;
    private String lastRecordingPath="";
    private long lastFrame=0;
    private int screenWidth,screenHeight,density;
    private final Handler handler=new Handler(Looper.getMainLooper());
    @Override public void onCreate(){super.onCreate();instance=this;createChannel();}
    private void createChannel(){if(Build.VERSION.SDK_INT>=26){NotificationChannel c=new NotificationChannel("capture","화면 분석 및 녹화",NotificationManager.IMPORTANCE_LOW);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(c);}}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null)return START_NOT_STICKY;
        int code=intent.getIntExtra("resultCode",0);Intent data=intent.getParcelableExtra("data");
        if(data==null){stopSelf();return START_NOT_STICKY;}
        Notification n=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"capture").setContentTitle("계단 매크로 화면 연결").setContentText("화면 분석 및 녹화 준비").setSmallIcon(android.R.drawable.ic_menu_view).build():new Notification.Builder(this).setContentTitle("계단 매크로 화면 연결").setSmallIcon(android.R.drawable.ic_menu_view).build();
        if(Build.VERSION.SDK_INT>=29)startForeground(77,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);else startForeground(77,n);
        try{
            MediaProjectionManager m=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);projection=m.getMediaProjection(code,data);
            projection.registerCallback(new MediaProjection.Callback(){@Override public void onStop(){active=false;stopSelf();}},handler);
            android.util.DisplayMetrics dm=getResources().getDisplayMetrics();screenWidth=dm.widthPixels;screenHeight=dm.heightPixels;density=dm.densityDpi;
            reader=ImageReader.newInstance(screenWidth,screenHeight,android.graphics.PixelFormat.RGBA_8888,3);
            reader.setOnImageAvailableListener(this::consume,handler);
            display=projection.createVirtualDisplay("StairMacroCapture",screenWidth,screenHeight,density,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,handler);active=true;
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
    public boolean startRecording(){
        if(!active||display==null||recording)return false;
        try{
            File dir=getExternalFilesDir(Environment.DIRECTORY_MOVIES);if(dir==null)dir=getFilesDir();if(!dir.exists())dir.mkdirs();
            String stamp=new SimpleDateFormat("yyyyMMdd_HHmmss",Locale.US).format(new Date());
            File out=new File(dir,"StairMacro_"+stamp+".mp4");
            recorder=Build.VERSION.SDK_INT>=31?new MediaRecorder(this):new MediaRecorder();
            recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setOutputFile(out.getAbsolutePath());
            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
            recorder.setVideoSize(screenWidth-(screenWidth%2),screenHeight-(screenHeight%2));
            recorder.setVideoFrameRate(30);recorder.setVideoEncodingBitRate(5_000_000);
            recorder.prepare();
            display.setSurface(recorder.getSurface());
            recorder.start();recording=true;lastRecordingPath=out.getAbsolutePath();return true;
        }catch(Exception e){try{if(recorder!=null)recorder.release();}catch(Exception ignored){}recorder=null;display.setSurface(reader.getSurface());return false;}
    }
    public String stopRecording(){
        if(!recording)return lastRecordingPath;
        try{display.setSurface(reader.getSurface());recorder.stop();}catch(Exception ignored){}
        try{recorder.reset();recorder.release();}catch(Exception ignored){}
        recorder=null;recording=false;return lastRecordingPath;
    }
    public boolean isRecording(){return recording;}
    @Override public void onDestroy(){if(recording)stopRecording();active=false;if(display!=null)display.release();if(reader!=null)reader.close();if(projection!=null)projection.stop();if(instance==this)instance=null;stopForeground(true);super.onDestroy();}
    @Override public IBinder onBind(Intent i){return null;}
}