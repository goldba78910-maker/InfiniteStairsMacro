package com.example.infinitestairsmacro;

import android.graphics.Bitmap;
import android.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public final class GrokVision {
    public interface Callback { void onResult(int direction, String detail); }
    public static final int WAIT=0, TURN=1, CLIMB=2;
    private GrokVision(){}
    public static void analyze(Bitmap frame, String apiKey, Callback callback) {
        HttpURLConnection c=null;
        try {
            int w=Math.min(640,frame.getWidth()), h=Math.max(1,frame.getHeight()*w/frame.getWidth());
            Bitmap scaled=Bitmap.createScaledBitmap(frame,w,h,true);
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            scaled.compress(Bitmap.CompressFormat.JPEG,72,out); scaled.recycle();
            String b64=Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
            JSONObject body=new JSONObject(); body.put("model","grok-4.7"); body.put("temperature",0); body.put("max_tokens",24);
            JSONArray messages=new JSONArray();
            JSONObject sys=new JSONObject(); sys.put("role","system");
            sys.put("content","You control the mobile game Infinite Stairs from screenshots. The large bottom-left button turns; the large bottom-right button climbs. Inspect the character, stair direction and game state, and choose the single next action. Reply with exactly TURN, CLIMB, or WAIT. If the screen is a menu, paused, obscured, or uncertain, reply WAIT.");
            messages.put(sys);
            JSONObject user=new JSONObject(); user.put("role","user"); JSONArray parts=new JSONArray();
            JSONObject img=new JSONObject(); img.put("type","image_url"); JSONObject iu=new JSONObject(); iu.put("url","data:image/jpeg;base64,"+b64); img.put("image_url",iu); parts.put(img);
            JSONObject txt=new JSONObject(); txt.put("type","text"); txt.put("text","Choose the next action."); parts.put(txt);
            user.put("content",parts); messages.put(user); body.put("messages",messages);
            c=(HttpURLConnection)new URL("https://api.x.ai/v1/chat/completions").openConnection();
            c.setRequestMethod("POST"); c.setConnectTimeout(8000); c.setReadTimeout(12000); c.setDoOutput(true);
            c.setRequestProperty("Authorization","Bearer "+apiKey); c.setRequestProperty("Content-Type","application/json");
            byte[] payload=body.toString().getBytes("UTF-8"); c.setFixedLengthStreamingMode(payload.length);
            OutputStream os=c.getOutputStream(); os.write(payload); os.close();
            int code=c.getResponseCode(); InputStream is=code>=200&&code<300?c.getInputStream():c.getErrorStream();
            ByteArrayOutputStream response=new ByteArrayOutputStream(); byte[] buf=new byte[4096]; int n;
            while((n=is.read(buf))!=-1)response.write(buf,0,n); is.close();
            JSONObject root=new JSONObject(new String(response.toByteArray(),"UTF-8"));
            if(code<200||code>=300)throw new IllegalStateException("API "+code+": "+root.optString("error","request failed"));
            String answer=root.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim().toUpperCase();
            int dir=answer.startsWith("TURN")?TURN:answer.startsWith("CLIMB")?CLIMB:WAIT;
            callback.onResult(dir,"Grok 4.7: "+answer);
        } catch(Exception e) { callback.onResult(WAIT,"Grok 오류: "+e.getClass().getSimpleName()+" "+String.valueOf(e.getMessage())); }
        finally { if(c!=null)c.disconnect(); }
    }
}