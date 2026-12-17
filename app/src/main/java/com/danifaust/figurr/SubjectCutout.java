package com.danifaust.figurr;

import android.graphics.*;
import org.json.*;
import java.util.Arrays;

// A guided color and edge mask. Each frame is independent of earlier frames.
final class SubjectCutout implements AutoCloseable {
    static final int MAX_MARKS=24, MAX_POINTS=640;
    private static final int SIZE=80, COUNT=SIZE*SIZE, FAR=100_000;
    private final int[] guide=new int[COUNT], pixels=new int[COUNT], seeds=new int[COUNT];
    private final int[] scores=new int[COUNT], smooth=new int[COUNT];
    private final int[] keepDistance=new int[COUNT], removeDistance=new int[COUNT];
    private final int[] keep, remove;
    private final Bitmap grid=Bitmap.createBitmap(SIZE,SIZE,Bitmap.Config.ARGB_8888);
    private final Canvas gridCanvas=new Canvas(grid);
    private final Paint filter=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint mask=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF cellBounds=new RectF(0,0,SIZE,SIZE), outputBounds=new RectF(0,0,512,512);
    final int referenceMs;

    static boolean ready(JSONObject cutout){
        if(cutout==null)return false;
        JSONArray marks=cutout.optJSONArray("marks");
        if(marks==null)return false;
        boolean keep=false,remove=false;
        for(int i=0;i<marks.length();i++){
            JSONObject mark=marks.optJSONObject(i);
            if(mark!=null&&mark.optString("kind").equals("keep"))keep=true;
            if(mark!=null&&mark.optString("kind").equals("remove"))remove=true;
        }
        return keep&&remove;
    }
    SubjectCutout(JSONObject cutout,Bitmap reference)throws JSONException{
        referenceMs=cutout.getInt("referenceMs");
        mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        JSONArray marks=cutout.getJSONArray("marks");
        for(int i=0;i<marks.length();i++){
            JSONObject mark=marks.getJSONObject(i);
            JSONArray points=mark.getJSONArray("points");
            int label=mark.getString("kind").equals("keep")?1:-1;
            int x=gridPoint(points.getInt(0)),y=gridPoint(points.getInt(1));
            markDisk(x,y,label);
            for(int j=2;j<points.length();j+=2){
                int nx=gridPoint(points.getInt(j)),ny=gridPoint(points.getInt(j+1));
                int steps=Math.max(Math.abs(nx-x),Math.abs(ny-y));
                for(int s=1;s<=steps;s++)markDisk(x+(nx-x)*s/steps,y+(ny-y)*s/steps,label);
                x=nx;y=ny;
            }
        }
        sample(reference);
        keep=palette(1);remove=palette(-1);
    }

    private static int gridPoint(int n){return Math.min(SIZE-1,n*SIZE/512);}
    private void markDisk(int x,int y,int label){
        for(int j=Math.max(0,y-1);j<=Math.min(SIZE-1,y+1);j++)
            for(int i=Math.max(0,x-1);i<=Math.min(SIZE-1,x+1);i++)guide[j*SIZE+i]=label;
    }
    private void sample(Bitmap image){
        grid.eraseColor(Color.TRANSPARENT);
        gridCanvas.drawBitmap(image,null,cellBounds,filter);
        grid.getPixels(pixels,0,SIZE,0,0,SIZE,SIZE);
    }
    private int[] palette(int label){
        int[] histogram=new int[4096];
        for(int i=0;i<COUNT;i++){
            int p=pixels[i];
            if(guide[i]!=label||Color.alpha(p)<48)continue;
            int bin=(Color.red(p)>>4)*256+(Color.green(p)>>4)*16+(Color.blue(p)>>4);
            histogram[bin]++;
        }
        int[] colours=new int[24];int n=0;
        for(;n<colours.length;n++){
            int best=0;
            for(int i=1;i<histogram.length;i++)if(histogram[i]>histogram[best])best=i;
            if(histogram[best]==0)break;
            colours[n]=Color.rgb((best>>8)*16+8,((best>>4)&15)*16+8,(best&15)*16+8);
            histogram[best]=0;
        }
        return Arrays.copyOf(colours,n);
    }
    private static int distance(int a,int b){
        int r=Color.red(a)-Color.red(b),g=Color.green(a)-Color.green(b),v=Color.blue(a)-Color.blue(b);
        return (r*r+g*g+v*v)/3;
    }
    private static int nearest(int p,int[] colours){
        int best=65_025;
        for(int colour:colours)best=Math.min(best,distance(p,colour));
        return best;
    }

    void apply(Bitmap frame,RectF framing,boolean atReference){
        if(keep.length==0||remove.length==0)return;
        sample(frame);
        if(atReference){
            for(int y=0,i=0;y<SIZE;y++)for(int x=0;x<SIZE;x++,i++){
                float u=((x+.5f)*512/SIZE-framing.left)/framing.width();
                float v=((y+.5f)*512/SIZE-framing.top)/framing.height();
                if(u>=0&&u<1&&v>=0&&v<1)seeds[i]=guide[(int)(v*SIZE)*SIZE+(int)(u*SIZE)];
                else seeds[i]=0;
                keepDistance[i]=seeds[i]>0?0:FAR;
                removeDistance[i]=seeds[i]<0?0:FAR;
            }
            trace(keepDistance);trace(removeDistance);
        }
        for(int i=0;i<COUNT;i++){
            if(Color.alpha(pixels[i])<24){scores[i]=-250;continue;}
            int foreground=nearest(pixels[i],keep),background=nearest(pixels[i],remove);
            int score=(background-foreground)*110/(background+foreground+400);
            if(atReference){
                int a=keepDistance[i],b=removeDistance[i];
                score+=(120-Math.abs(score))*(b-a)/(a+b+25);
                if(seeds[i]!=0)score=seeds[i]*250;
            }
            scores[i]=score;
        }
        // Smooth within regions while retaining boundaries and the painted constraints.
        for(int pass=0;pass<2;pass++){
            for(int y=0,i=0;y<SIZE;y++)for(int x=0;x<SIZE;x++,i++){
                int total=scores[i]*4,weight=4;
                if(Color.alpha(pixels[i])>=24&&(!atReference||seeds[i]==0)){
                    if(x>0&&distance(pixels[i],pixels[i-1])<950){total+=scores[i-1];weight++;}
                    if(x+1<SIZE&&distance(pixels[i],pixels[i+1])<950){total+=scores[i+1];weight++;}
                    if(y>0&&distance(pixels[i],pixels[i-SIZE])<950){total+=scores[i-SIZE];weight++;}
                    if(y+1<SIZE&&distance(pixels[i],pixels[i+SIZE])<950){total+=scores[i+SIZE];weight++;}
                }
                smooth[i]=total/weight;
            }
            System.arraycopy(smooth,0,scores,0,COUNT);
        }
        for(int i=0;i<COUNT;i++){
            int alpha=Math.max(0,Math.min(255,(scores[i]+12)*255/24));
            smooth[i]=Color.argb(alpha,255,255,255);
        }
        grid.setPixels(smooth,0,SIZE,0,0,SIZE,SIZE);
        new Canvas(frame).drawBitmap(grid,null,outputBounds,mask);
    }

    // Raster sweeps approximate travel through similarly colored pixels.
    private void trace(int[] values){
        for(int pass=0;pass<2;pass++){
            for(int y=0,i=0;y<SIZE;y++)for(int x=0;x<SIZE;x++,i++){
                if(x>0)relax(values,i,i-1);
                if(y>0)relax(values,i,i-SIZE);
            }
            for(int y=SIZE-1,i=COUNT-1;y>=0;y--)for(int x=SIZE-1;x>=0;x--,i--){
                if(x<SIZE-1)relax(values,i,i+1);
                if(y<SIZE-1)relax(values,i,i+SIZE);
            }
        }
    }
    private void relax(int[] values,int value,int from){
        values[value]=Math.min(values[value],values[from]+2+distance(pixels[value],pixels[from])/80);
    }
    @Override public void close(){grid.recycle();}
}
