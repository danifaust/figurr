package com.danifaust.figurr;

import android.graphics.*;

// Adds an outer stroke to the alpha silhouette of the cut base image.
final class SilhouetteOutline implements AutoCloseable {
    private static final int SIDE=512, COUNT=SIDE*SIDE, FAR=160;
    private final int[] pixels=new int[COUNT], distance=new int[COUNT];
    private final Bitmap stroke=Bitmap.createBitmap(SIDE,SIDE,Bitmap.Config.ARGB_8888);
    private final Paint behind=new Paint();
    private final int rgb, radius;

    SilhouetteOutline(int color,int width){
        rgb=color&0xffffff;
        radius=width*3;
        behind.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OVER));
    }
    void apply(Bitmap frame){
        frame.getPixels(pixels,0,SIDE,0,0,SIDE,SIDE);
        boolean hasOpaque=false,hasClear=false;
        for(int i=0;i<COUNT;i++){
            boolean inside=Color.alpha(pixels[i])>=96;
            hasOpaque|=inside;hasClear|=Color.alpha(pixels[i])<255;
            distance[i]=inside?0:FAR;
        }
        if(!hasOpaque||!hasClear)return;
        for(int y=0,i=0;y<SIDE;y++)for(int x=0;x<SIDE;x++,i++){
            int d=distance[i];
            if(x>0)d=Math.min(d,distance[i-1]+3);
            if(y>0){
                d=Math.min(d,distance[i-SIDE]+3);
                if(x>0)d=Math.min(d,distance[i-SIDE-1]+4);
                if(x<SIDE-1)d=Math.min(d,distance[i-SIDE+1]+4);
            }
            distance[i]=d;
        }
        for(int y=SIDE-1,i=COUNT-1;y>=0;y--)for(int x=SIDE-1;x>=0;x--,i--){
            int d=distance[i];
            if(x<SIDE-1)d=Math.min(d,distance[i+1]+3);
            if(y<SIDE-1){
                d=Math.min(d,distance[i+SIDE]+3);
                if(x>0)d=Math.min(d,distance[i+SIDE-1]+4);
                if(x<SIDE-1)d=Math.min(d,distance[i+SIDE+1]+4);
            }
            distance[i]=d;
            int alpha=Math.min(255,Math.max(0,radius+2-d)*85);
            pixels[i]=rgb|(alpha<<24);
        }
        stroke.setPixels(pixels,0,SIDE,0,0,SIDE,SIDE);
        new Canvas(frame).drawBitmap(stroke,0,0,behind);
    }
    @Override public void close(){stroke.recycle();}
}
