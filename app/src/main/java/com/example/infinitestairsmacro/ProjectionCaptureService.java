package com.example.infinitestairsmacro;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.*;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.view.Surface;
import java.io.File;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ProjectionCaptureService extends Service {
    public static volatile boolean active=false;
    public static volatile String lastError="";
    public static volatile ProjectionCaptureService instance;
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private MediaCodec encoder;
    private MediaMuxer muxer;
    private Surface encoderSurface;
    private boolean recording=false,muxerStarted=false;
    private int videoTrack=-1;
    private String lastRecordingPath="";
    private long lastAnalysisFrame=0,lastRecordFrame=0;
    private int screenWidth,screenHeight,density,recordWidth,recordHeight;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final MediaCodec.BufferInfo bufferInfo=new MediaCodec.BufferInfo();
    @Override public void onCreate(){super.onCreate();instance=this;createChannel();}
    private void createChannel(){if(Build.VERSION.SDK_INT>=26){NotificationChannel c=new NotificationChannel("capture","화면 분석 및 녹화",NotificationManager.IMPORTANCE_LOW);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(c);}}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null)return START_NOT_STICKY;
        int code=intent.getIntExtra("resultCode",0);Intent data=intent.getParcelableExtra("data");
        if(data==null){lastError="화면 권한 데이터가 없습니다. 권한을 다시 허용하세요.";stopSelf();return START_NOT_STICKY;}
        Notification n=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"capture").setContentTitle("계단 매크로 화면 연결").setContentText("화면 분석 및 녹화 준비").setSmallIcon(android.R.drawable.ic_menu_view).build():new Notification.Builder(this).setContentTitle("계단 매크로 화면 연결").setSmallIcon(android.R.drawable.ic_menu_view).build();
        if(Build.VERSION.SDK_INT>=29)startForeground(77,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);else startForeground(77,n);
        try{
            MediaProjectionManager m=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);lastError="";projection=m.getMediaProjection(code,data);
            projection.registerCallback(new MediaProjection.Callback(){@Override public void onStop(){active=false;stopSelf();}},handler);
            android.util.DisplayMetrics dm=getResources().getDisplayMetrics();screenWidth=dm.widthPixels;screenHeight=dm.heightPixels;density=dm.densityDpi;
            reader=ImageReader.newInstance(screenWidth,screenHeight,android.graphics.PixelFormat.RGBA_8888,3);
            reader.setOnImageAvailableListener(this::consume,handler);
            display=projection.createVirtualDisplay("StairMacroCapture",screenWidth,screenHeight,density,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,handler);active=true;
        }catch(Exception e){active=false;lastError=e.getClass().getSimpleName()+": "+String.valueOf(e.getMessage());android.util.Log.e("StairMacroCapture","MediaProjection 시작 실패",e);stopSelf();}
        return START_NOT_STICKY;
    }
    private void consume(ImageReader r){
        Image image=null;
        try{
            image=r.acquireLatestImage();if(image==null)return;
            Image.Plane p=image.getPlanes()[0];ByteBuffer b=p.getBuffer();int w=image.getWidth(),h=image.getHeight(),pixel=p.getPixelStride(),row=p.getRowStride();
            byte[] bytes=new byte[b.remaining()];b.get(bytes);
            long now=SystemClock.uptimeMillis();
            if(recording && now-lastRecordFrame>=66){Bitmap full=toBitmap(bytes,w,h,pixel,row);if(full!=null){drawEncoderFrame(full);full.recycle();}lastRecordFrame=now;}
            if(now-lastAnalysisFrame>=95){lastAnalysisFrame=now;Bitmap small=toHalfBitmap(bytes,w,h,pixel,row);if(small!=null){TapAccessibilityService s=TapAccessibilityService.instance;if(s!=null)s.onCapturedFrame(small);small.recycle();}}
        }catch(Exception e){lastError="프레임 처리 오류: "+e.getClass().getSimpleName()+": "+String.valueOf(e.getMessage());android.util.Log.e("StairMacroCapture","프레임 처리 실패",e);}finally{if(image!=null)image.close();}
    }
    private Bitmap toBitmap(byte[] bytes,int w,int h,int pixel,int row){
        int[] colors=new int[w*h];for(int y=0;y<h;y++){int base=y*row;for(int x=0;x<w;x++){int i=base+x*pixel;if(i+3<bytes.length){int rr=bytes[i]&255,gg=bytes[i+1]&255,bb=bytes[i+2]&255,aa=bytes[i+3]&255;colors[y*w+x]=(aa<<24)|(rr<<16)|(gg<<8)|bb;}}}
        return Bitmap.createBitmap(colors,w,h,Bitmap.Config.ARGB_8888);
    }
    private Bitmap toHalfBitmap(byte[] bytes,int w,int h,int pixel,int row){
        int sw=w/2,sh=h/2;int[] colors=new int[sw*sh];for(int y=0;y<sh;y++){int base=(y*2)*row;for(int x=0;x<sw;x++){int i=base+(x*2)*pixel;if(i+3<bytes.length){int rr=bytes[i]&255,gg=bytes[i+1]&255,bb=bytes[i+2]&255,aa=bytes[i+3]&255;colors[y*sw+x]=(aa<<24)|(rr<<16)|(gg<<8)|bb;}}}
        return Bitmap.createBitmap(colors,sw,sh,Bitmap.Config.ARGB_8888);
    }
    public boolean startRecording(){
        if(!active||recording||display==null)return false;
        try{
            File dir=getExternalFilesDir(Environment.DIRECTORY_MOVIES);if(dir==null)dir=getFilesDir();if(!dir.exists())dir.mkdirs();
            String stamp=new SimpleDateFormat("yyyyMMdd_HHmmss",Locale.US).format(new Date());File out=new File(dir,"StairMacro_"+stamp+".mp4");
            recordWidth=screenWidth-(screenWidth%2);recordHeight=screenHeight-(screenHeight%2);
            MediaFormat format=MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC,recordWidth,recordHeight);
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
            format.setInteger(MediaFormat.KEY_BIT_RATE,4_000_000);format.setInteger(MediaFormat.KEY_FRAME_RATE,15);format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,2);
            encoder=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);encoder.configure(format,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);
            encoderSurface=encoder.createInputSurface();encoder.start();muxer=new MediaMuxer(out.getAbsolutePath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            recording=true;muxerStarted=false;videoTrack=-1;lastRecordFrame=0;lastRecordingPath=out.getAbsolutePath();return true;
        }catch(Exception e){releaseEncoder();return false;}
    }
    private void drawEncoderFrame(Bitmap bitmap){
        if(encoderSurface==null||encoder==null)return;
        Canvas canvas=null;
        try{canvas=encoderSurface.lockCanvas(null);canvas.drawColor(Color.BLACK);Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);canvas.drawBitmap(bitmap,null,new Rect(0,0,recordWidth,recordHeight),paint);encoderSurface.unlockCanvasAndPost(canvas);drainEncoder(false);}
        catch(Exception e){try{if(canvas!=null)encoderSurface.unlockCanvasAndPost(canvas);}catch(Exception ignored){}}
    }
    private void drainEncoder(boolean end){
        if(encoder==null)return;
        if(end)try{encoder.signalEndOfInputStream();}catch(Exception ignored){}
        long deadline=SystemClock.uptimeMillis()+(end?1500:0);
        while(true){
            int index=encoder.dequeueOutputBuffer(bufferInfo,end?10000:0);
            if(index==MediaCodec.INFO_TRY_AGAIN_LATER){if(!end||SystemClock.uptimeMillis()>=deadline)break;else continue;}
            if(index==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){if(muxerStarted)throw new IllegalStateException("format changed twice");videoTrack=muxer.addTrack(encoder.getOutputFormat());muxer.start();muxerStarted=true;}
            else if(index>=0){ByteBuffer out=encoder.getOutputBuffer(index);if(out!=null&&bufferInfo.size>0&&muxerStarted&&(bufferInfo.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){out.position(bufferInfo.offset);out.limit(bufferInfo.offset+bufferInfo.size);muxer.writeSampleData(videoTrack,out,bufferInfo);}encoder.releaseOutputBuffer(index,false);if((bufferInfo.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)break;}
        }
    }
    public String stopRecording(){
        if(!recording)return lastRecordingPath;
        recording=false;try{drainEncoder(true);}catch(Exception ignored){}releaseEncoder();return lastRecordingPath;
    }
    private void releaseEncoder(){
        try{if(encoder!=null){encoder.stop();encoder.release();}}catch(Exception ignored){}encoder=null;
        try{if(encoderSurface!=null)encoderSurface.release();}catch(Exception ignored){}encoderSurface=null;
        try{if(muxer!=null){if(muxerStarted)muxer.stop();muxer.release();}}catch(Exception ignored){}muxer=null;muxerStarted=false;videoTrack=-1;
    }
    public boolean isRecording(){return recording;}
    @Override public void onDestroy(){if(recording)stopRecording();active=false;if(display!=null)display.release();if(reader!=null)reader.close();if(projection!=null)projection.stop();if(instance==this)instance=null;stopForeground(true);super.onDestroy();}
    @Override public IBinder onBind(Intent i){return null;}
}