package com.example.infinitestairsmacro;

import android.graphics.Bitmap;
import android.graphics.Color;

/** Detects the gray, speckled stair tiles in the two next-step regions. */
public final class StairVision {
    public static final int NONE=0, TURN=1, CLIMB=2;
    private StairVision() {}

    public static int nextDirection(Bitmap frame) {
        if(frame==null || frame.getWidth()<160 || frame.getHeight()<300) return NONE;
        // Positions are normalized to the captured display and calibrated from
        // the supplied gameplay screenshots (not the bottom control buttons).
        float left=tileScore(frame,.255f,.635f,.435f,.735f);
        float right=tileScore(frame,.565f,.535f,.755f,.645f);
        if(Math.max(left,right)<.115f || Math.abs(left-right)<.025f) return NONE;
        return right>left ? CLIMB : TURN;
    }

    private static float tileScore(Bitmap b,float x0,float y0,float x1,float y1) {
        int w=b.getWidth(),h=b.getHeight();
        int xa=Math.max(0,(int)(w*x0)),xb=Math.min(w,(int)(w*x1));
        int ya=Math.max(0,(int)(h*y0)),yb=Math.min(h,(int)(h*y1));
        if(xb<=xa||yb<=ya)return 0f;
        int neutral=0,dark=0,texture=0,total=0;
        int step=Math.max(1,Math.min(w,h)/360);
        for(int y=ya;y<yb;y+=step) for(int x=xa;x<xb;x+=step) {
            int c=b.getPixel(x,y),r=Color.red(c),g=Color.green(c),bl=Color.blue(c);
            int max=Math.max(r,Math.max(g,bl)),min=Math.min(r,Math.min(g,bl));
            int lum=(r+g+bl)/3; total++;
            if(max-min<42 && lum>72 && lum<218) {
                neutral++;
                if(lum<125)dark++;
                if(x+step<xb&&y+step<yb) {
                    int n=b.getPixel(x+step,y+step);
                    int nl=(Color.red(n)+Color.green(n)+Color.blue(n))/3;
                    if(Math.abs(lum-nl)>13)texture++;
                }
            }
        }
        if(total==0)return 0f;
        float fill=(float)neutral/total;
        float edge=(float)dark/Math.max(1,neutral);
        float detail=(float)texture/Math.max(1,neutral);
        return fill*(.75f+Math.min(.25f,edge*.35f+detail*.35f));
    }
}
