package com.example.infinitestairsmacro;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import android.util.Base64;

/**
 * Template-matching port of hykeegj/auto-play-game.
 * Anchor: up_button.png. Trigger: return_block.png.
 * Reference logic: inspect two 75x35 ROIs offset from the climb button;
 * if the active-side trigger is absent, turn, otherwise climb.
 */
public final class StairVision {
    public static final int NONE=0, TURN=1, CLIMB=2;
    private static final String UP_B64 =
            "iVBORw0KGgoAAAANSUhEUgAAAGwAAABkCAYAAABjNdWgAAAAAXNSR0IArs4c"+
            "6QAAAARnQU1BAACxjwv8YQUAAAAJcEhZcwAADsMAAA7DAcdvqGQAAAI+SURB"+
            "VHhe7dvBjdswAERRt7AtbLUuLi2kFgdzICJgvwA5MiVO8A/vYhgmOf/sx+v3"+
            "86UeBitjsDIGK2OwMgYrY7AyBitTG+z59TUVnbkCg+2gM1dgsB105goMtoPO"+
            "XIHBdtCZKzDYDjpzBcsHozHj1/f3VHRm0B2vZLAddGbQHa9ksB10ZtAdr2Sw"+
            "HXRm0B2vZLAddGbQHa9ksB10ZtAdr7RMMBonaMw70R2D3jSDwd5Edwx60wwG"+
            "exPdMehNMxjsTXTHoDfNYLA30R2D3jSDwd5Edwx60wyXB6PHBo3ThN4UtMEZ"+
            "BvsQelPQBmcY7EPoTUEbnGGwD6E3BW1whsE+hN4UtMEZBvsQelPQBmdMC0aX"+
            "D3rs/4w2CNrsCINNRhsEbXaEwSajDYI2O8Jgk9EGQZsdYbDJaIOgzY4w2GS0"+
            "QdBmR5wORpcJurz+os2CNt4y2E1os6CNtwx2E9osaOMtg92ENgvaeMtgN6HN"+
            "gjbeMthNaLOgjbcOB6MfD7qM/h1tHKODwRZDG8foYLDF0MYxOhhsMbRxjA4G"+
            "WwxtHKODwRZDG8fo8CMYfTnox3Wd0cFgJUYHg5UYHQxWYnQwWInRwWAlRofH"+
            "NkrQl7UOg5UxWBmDlTFYGYOVedCHWpfByhisjMHKGKyMwcoYrIzByhisjMHK"+
            "GKyMwcoYrIzByhisjMHKGKyMwcoYrIzByhisjMHKGKyMwcr8+LuR1mawMgYr"+
            "Y7AyBitjsDIGK2OwMgYrY7AyBitjsDIGK2OwKs/XH6oIxfUWZK2QAAAAAElF"+
            "TkSuQmCC";
    private static final String BLOCK_B64 =
            "iVBORw0KGgoAAAANSUhEUgAAADMAAAAhCAYAAAB0v5O6AAAAAXNSR0IArs4c"+
            "6QAAAARnQU1BAACxjwv8YQUAAAAJcEhZcwAADsMAAA7DAcdvqGQAAADGSURB"+
            "VFhH7daxEcIwEARAmnQLNOkWaIFa5PmAxLOIN7IVeD7YzKf7Sxger3Vte89l"+
            "SVF2RLajtTfVmA9lR2Q7NCTcf8zZVKzvRtWYo2rMH+41Jluk70TZGaK7xvQo"+
            "O0N015geZWeI7im/Zln6OyPK1pgr6XBRtsZcSYeLsl/HZB+QeDRDWfWKsqHG"+
            "9OhwUVa9omyoMT06XJRVrygbOGaEDhdlR9WYHh0uyo6qMT06XJQdlR4z66C9"+
            "I7015tejZzrSe6Mxa9sAXAAsLy75PtMAAAAASUVORK5CYII=";
    private static Bitmap upTemplate, blockTemplate;
    private static boolean facingLeft=true;
    private static int missingActiveFrames=0;
    private static boolean awaitingNewSide=false;
    private static int[] upGray, blockGray;
    private static int cachedUpW=-1,cachedBlockW=-1;
    private StairVision(){}

    private static Bitmap decode(String data) {
        byte[] bytes=Base64.decode(data,Base64.DEFAULT);
        return BitmapFactory.decodeByteArray(bytes,0,bytes.length);
    }
    private static void init(float scale) {
        if(upTemplate==null) upTemplate=decode(UP_B64);
        if(blockTemplate==null) blockTemplate=decode(BLOCK_B64);
        int uw=Math.max(12,Math.round(108*scale)), uh=Math.max(12,Math.round(100*scale));
        int bw=Math.max(8,Math.round(51*scale)), bh=Math.max(8,Math.round(33*scale));
        boolean changed=false;
        if(upTemplate!=null&&(upTemplate.getWidth()!=uw||upTemplate.getHeight()!=uh)) { upTemplate=Bitmap.createScaledBitmap(upTemplate,uw,uh,true); changed=true; }
        if(blockTemplate!=null&&(blockTemplate.getWidth()!=bw||blockTemplate.getHeight()!=bh)) { blockTemplate=Bitmap.createScaledBitmap(blockTemplate,bw,bh,true); changed=true; }
        if(upGray==null||blockGray==null||cachedUpW!=uw||cachedBlockW!=bw||changed) {
            upGray=toGray(upTemplate); blockGray=toGray(blockTemplate); cachedUpW=uw; cachedBlockW=bw;
        }
    }

    public static synchronized int nextDirection(Bitmap frame) {
        if(frame==null||frame.getWidth()<200||frame.getHeight()<300)return NONE;
        // The reference project targets 720x1280. Capture is downscaled by 2.
        float scale=frame.getWidth()/720f;
        init(scale);
        if(upTemplate==null||blockTemplate==null||upGray==null||blockGray==null)return NONE;
        int sw=frame.getWidth(), sh=frame.getHeight();
        int[] pixels=new int[sw*sh];
        frame.getPixels(pixels,0,sw,0,0,sw,sh);
        int[] gray=new int[pixels.length];
        for(int i=0;i<pixels.length;i++){int p=pixels[i];gray[i]=(((p>>16)&255)*30+((p>>8)&255)*59+(p&255)*11)/100;}
        pixels=null;

        // Search lower gameplay area for the actual climb-button image anchor.
        Rect search=new Rect(0,(int)(frame.getHeight()*.58f),frame.getWidth(),frame.getHeight());
        Point up=findBest(gray,sw,sh,upGray,upTemplate.getWidth(),upTemplate.getHeight(),search,3,58);
        if(up==null)return NONE;

        int roiW=Math.max(8,Math.round(75*scale));
        int roiH=Math.max(8,Math.round(35*scale));
        int triggerY=up.y-Math.round(322*scale);
        Rect left=new Rect(up.x-Math.round(365*scale),triggerY,
                up.x-Math.round(365*scale)+roiW,triggerY+roiH);
        Rect right=new Rect(up.x-Math.round(147*scale),triggerY,
                up.x-Math.round(147*scale)+roiW,triggerY+roiH);
        boolean leftFound=match(gray,sw,sh,blockGray,blockTemplate.getWidth(),blockTemplate.getHeight(),left,.50f);
        boolean rightFound=match(gray,sw,sh,blockGray,blockTemplate.getWidth(),blockTemplate.getHeight(),right,.50f);

        // After a turn, either side may be detected first because the animation
        // and template position can lag behind the input. Re-synchronize from
        // whichever side is visible instead of waiting forever for one side.
        if(awaitingNewSide) {
            if(leftFound || rightFound) {
                facingLeft = leftFound;
                missingActiveFrames=0;
                awaitingNewSide=false;
                return CLIMB;
            }
            return NONE;
        }
        boolean activeSideFound=facingLeft?leftFound:rightFound;
        if(activeSideFound) {
            missingActiveFrames=0;
            return CLIMB;
        }
        missingActiveFrames++;
        if(missingActiveFrames>=2) {
            facingLeft=!facingLeft;
            missingActiveFrames=0;
            awaitingNewSide=true;
            return TURN;
        }
        return NONE;
    }

    private static final class Point { final int x,y; Point(int x,int y){this.x=x;this.y=y;} }

    private static int[] toGray(Bitmap bitmap) {
        if(bitmap==null)return null;
        int w=bitmap.getWidth(),h=bitmap.getHeight();
        int[] px=new int[w*h],out=new int[w*h];
        bitmap.getPixels(px,0,w,0,0,w,h);
        for(int i=0;i<px.length;i++){int p=px[i];out[i]=(((p>>16)&255)*30+((p>>8)&255)*59+(p&255)*11)/100;}
        return out;
    }

    private static Point findBest(int[] src,int sw,int sh,int[] tpl,int tw,int th,Rect area,int step,int maxMeanError) {
        area.intersect(new Rect(0,0,sw,sh));
        if(area.width()<tw||area.height()<th)return null;
        double best=1e9;int bx=-1,by=-1;
        for(int y=area.top;y<=area.bottom-th;y+=step)
            for(int x=area.left;x<=area.right-tw;x+=step) {
                double d=graySad(src,sw,tpl,tw,th,x,y,3);
                if(d<best){best=d;bx=x;by=y;}
            }
        return bx<0||best>maxMeanError?null:new Point(bx+tw/2,by+th/2);
    }

    private static boolean match(int[] src,int sw,int sh,int[] tpl,int tw,int th,Rect area,float minConfidence) {
        area.intersect(new Rect(0,0,sw,sh));
        if(area.width()<tw||area.height()<th)return false;
        double best=1e9;
        for(int y=area.top;y<=area.bottom-th;y+=2)
            for(int x=area.left;x<=area.right-tw;x+=2) {
                double d=graySad(src,sw,tpl,tw,th,x,y,1);
                if(d<best)best=d;
            }
        return best<=255.0*(1.0-minConfidence);
    }

    private static double graySad(int[] src,int stride,int[] tpl,int tw,int th,int ox,int oy,int sample) {
        long sum=0;int count=0;
        for(int y=0;y<th;y+=sample) {
            int si=(oy+y)*stride+ox,ti=y*tw;
            for(int x=0;x<tw;x+=sample){sum+=Math.abs(src[si+x]-tpl[ti+x]);count++;}
        }
        return count==0?255.0:(double)sum/count;
    }

    public static synchronized void reset(){facingLeft=true;missingActiveFrames=0;awaitingNewSide=false;}
}
