package com.example.infinitestairsmacro;

import android.graphics.Bitmap;
import android.graphics.Color;

/** Conservative on-device image heuristic. Uncertain frames produce no input. */
public final class StairVision {
    public static final int NONE=0, LEFT=1, RIGHT=2;
    private StairVision() {}
    public static int nextDirection(Bitmap frame) {
        if(frame==null || frame.getWidth()<100 || frame.getHeight()<150) return NONE;
        int w=frame.getWidth(), h=frame.getHeight(), best=0, center=-1;
        int x0=(int)(w*.12f), x1=(int)(w*.88f), y0=(int)(h*.42f), y1=(int)(h*.82f);
        float[] hsv=new float[3];
        for(int y=y0;y<y1;y+=Math.max(2,h/180)) {
            int start=-1;
            for(int x=x0;x<=x1;x+=2) {
                boolean hit=false;
                if(x<x1) {
                    Color.colorToHSV(frame.getPixel(x,y),hsv);
                    hit=hsv[1]>.28f && hsv[2]>.28f && hsv[2]<.96f;
                }
                if(hit && start<0) start=x;
                if((!hit || x==x1) && start>=0) {
                    int end=x, len=end-start;
                    if(len>w*.075f && len<w*.62f) {
                        int score=len-Math.abs(y-(int)(h*.66f))/3;
                        if(score>best){best=score;center=(start+end)/2;}
                    }
                    start=-1;
                }
            }
        }
        if(center<0 || best<w*.045f) return NONE;
        float offset=(center-w*.5f)/(w*.5f);
        if(Math.abs(offset)<.10f) return NONE;
        return offset<0?LEFT:RIGHT;
    }
}
