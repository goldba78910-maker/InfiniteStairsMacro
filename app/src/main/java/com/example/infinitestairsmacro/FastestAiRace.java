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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public final class FastestAiRace {
    public interface Callback { void onResult(int direction,String source,String detail); }
    public static final int WAIT=0, TURN=1, CLIMB=2;
    private static final ExecutorService POOL=Executors.newFixedThreadPool(3);
    private FastestAiRace(){}

    public static void race(Bitmap frame,String openAiKey,String geminiKey,String grokKey,Callback cb){
        try{
            int w=Math.min(512,frame.getWidth()),h=Math.max(1,frame.getHeight()*w/frame.getWidth());
            Bitmap scaled=Bitmap.createScaledBitmap(frame,w,h,true);
            ByteArrayOutputStream out=new ByteArrayOutputStream();scaled.compress(Bitmap.CompressFormat.JPEG,65,out);scaled.recycle();
            final String b64=Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
            final AtomicBoolean won=new AtomicBoolean(false);
            final java.util.concurrent.atomic.AtomicInteger failed=new java.util.concurrent.atomic.AtomicInteger(0);
            final String[] errors=new String[3];
            String[] names={"ChatGPT","Gemini","Grok"};
            String[] keys={openAiKey,geminiKey,grokKey};
            for(int i=0;i<3;i++){
                final int idx=i;
                if(keys[i]==null||keys[i].trim().isEmpty()){errors[i]=names[i]+" 키 없음";failed.incrementAndGet();continue;}
                POOL.execute(()->{
                    try{
                        int d=idx==0?openAi(b64,keys[idx]):idx==1?gemini(b64,keys[idx]):grok(b64,keys[idx]);
                        if(d!=WAIT && won.compareAndSet(false,true)) cb.onResult(d,names[idx],names[idx]+" 응답이 가장 먼저 도착");
                        else if(d==WAIT) errors[idx]=names[idx]+": WAIT";
                    }catch(Exception e){errors[idx]=names[idx]+": "+e.getMessage();}
                    finally{
                        if(failed.incrementAndGet()==3 && !won.get()) cb.onResult(WAIT,"없음",errors[0]+" / "+errors[1]+" / "+errors[2]);
                    }
                });
            }
            if(failed.get()==3&&!won.get())cb.onResult(WAIT,"없음",errors[0]+" / "+errors[1]+" / "+errors[2]);
        }catch(Exception e){cb.onResult(WAIT,"오류",e.toString());}
    }
    private static String ask(String endpoint,String key,JSONObject body)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(endpoint).openConnection();
        try{
            c.setRequestMethod("POST");c.setConnectTimeout(5000);c.setReadTimeout(9000);c.setDoOutput(true);
            c.setRequestProperty("Authorization","Bearer "+key);c.setRequestProperty("Content-Type","application/json");
            byte[] p=body.toString().getBytes("UTF-8");c.setFixedLengthStreamingMode(p.length);
            OutputStream os=c.getOutputStream();os.write(p);os.close();
            int code=c.getResponseCode();InputStream is=code>=200&&code<300?c.getInputStream():c.getErrorStream();
            ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;while((n=is.read(buf))!=-1)b.write(buf,0,n);is.close();
            String raw=new String(b.toByteArray(),"UTF-8");if(code<200||code>=300)throw new Exception("HTTP "+code+" "+raw);
            return raw;
        }finally{c.disconnect();}
    }
    private static String prompt(){return "You are controlling the mobile game Infinite Stairs. Inspect this screenshot and choose the immediate next button press. TURN means tap the large bottom-left control. CLIMB means tap the large bottom-right control. If uncertain or menu/paused, return WAIT. Return exactly one word: TURN, CLIMB, or WAIT.";}
    private static int parse(String s){String a=s.trim().toUpperCase();if(a.startsWith("TURN"))return TURN;if(a.startsWith("CLIMB"))return CLIMB;return WAIT;}
    private static JSONObject imageUrlPart(String b64)throws Exception{
        JSONObject part=new JSONObject();part.put("type","image_url");JSONObject iu=new JSONObject();iu.put("url","data:image/jpeg;base64,"+b64);part.put("image_url",iu);return part;
    }
    private static int openAi(String b64,String key)throws Exception{
        JSONObject body=new JSONObject();body.put("model","gpt-6");body.put("max_tokens",12);body.put("temperature",0);
        JSONArray msgs=new JSONArray();JSONObject msg=new JSONObject();msg.put("role","user");JSONArray content=new JSONArray();
        JSONObject t=new JSONObject();t.put("type","text");t.put("text",prompt());content.put(t);content.put(imageUrlPart(b64));msg.put("content",content);msgs.put(msg);body.put("messages",msgs);
        JSONObject r=new JSONObject(ask("https://api.openai.com/v1/chat/completions",key,body));
        return parse(r.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content"));
    }
    private static int grok(String b64,String key)throws Exception{
        JSONObject body=new JSONObject();body.put("model","grok-4.7");body.put("max_tokens",12);body.put("temperature",0);
        JSONArray msgs=new JSONArray();JSONObject msg=new JSONObject();msg.put("role","user");JSONArray content=new JSONArray();
        JSONObject t=new JSONObject();t.put("type","text");t.put("text",prompt());content.put(t);content.put(imageUrlPart(b64));msg.put("content",content);msgs.put(msg);body.put("messages",msgs);
        JSONObject r=new JSONObject(ask("https://api.x.ai/v1/chat/completions",key,body));
        return parse(r.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content"));
    }
    private static int gemini(String b64,String key)throws Exception{
        JSONObject body=new JSONObject();JSONArray parts=new JSONArray();
        JSONObject text=new JSONObject();text.put("text",prompt());parts.put(text);
        JSONObject inline=new JSONObject();inline.put("mimeType","image/jpeg");inline.put("data",b64);
        JSONObject image=new JSONObject();image.put("inlineData",inline);parts.put(image);
        JSONObject content=new JSONObject();content.put("parts",parts);JSONArray contents=new JSONArray();contents.put(content);body.put("contents",contents);
        JSONObject generation=new JSONObject();generation.put("temperature",0);generation.put("maxOutputTokens",12);body.put("generationConfig",generation);
        JSONObject r=new JSONObject(ask("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.6-flash:generateContent?key="+key,"",body));
        return parse(r.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text"));
    }
}