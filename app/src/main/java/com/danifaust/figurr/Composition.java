package com.danifaust.figurr;

import android.graphics.*;
import org.json.*;
import java.io.*;
import java.util.*;

/** The editable additions to a sticker's 512 × 512 canvas. Coordinates are in output pixels. */
@SuppressWarnings("deprecation")
final class Composition implements AutoCloseable {
    static final int MAX_LAYERS=12, MAX_STAMPS=4, MAX_STROKES=64, MAX_POINTS=3600;
    private final JSONArray layers, strokes;
    private final JSONObject background;
    private final SubjectCutout cutout;
    private final SilhouetteOutline outline;
    private final int startMs;
    private final boolean baseOnly;
    private final Map<String,Stamp> stamps=new HashMap<>();
    private final RectF rect=new RectF();
    private final Paint paint=new Paint();
    private final Paint erase=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private int[] pixels;

    static JSONObject data(JSONObject settings){return settings==null?null:settings.optJSONObject("composition");}
    static String key(JSONObject settings){
        JSONObject data=data(settings);
        if(data==null)return "";
        JSONArray layers=data.optJSONArray("layers"),strokes=data.optJSONArray("strokes");
        boolean guided=SubjectCutout.ready(data.optJSONObject("cutout"));
        if((layers==null||layers.length()==0)&&(strokes==null||strokes.length()==0)&&!data.has("background")&&!data.has("outline")&&!guided)return "";
        if(!data.has("cutout")||guided)return data.toString();
        try{
            JSONObject active=new JSONObject(data.toString());active.remove("cutout");return active.toString();
        }catch(JSONException invalid){return data.toString();}
    }
    static Set<String> assets(JSONObject settings)throws JSONException{
        Set<String> names=new HashSet<>();
        JSONObject data=data(settings);
        if(data==null)return names;
        JSONArray layers=data.optJSONArray("layers");
        if(layers!=null)for(int i=0;i<layers.length();i++){
            JSONObject layer=layers.getJSONObject(i);
            if(layer.optString("kind").equals("stamp"))names.add(layer.getString("asset"));
        }
        return names;
    }
    static void validate(JSONObject settings)throws Exception{
        if(!settings.has("composition"))return;
        JSONObject data=settings.getJSONObject("composition");
        JSONArray layers=data.getJSONArray("layers"),strokes=data.getJSONArray("strokes");
        require(layers.length()<=MAX_LAYERS&&strokes.length()<=MAX_STROKES);
        int stamps=0,points=0;
        for(int i=0;i<layers.length();i++){
            JSONObject l=layers.getJSONObject(i);
            range(l,"x",0,512);range(l,"y",0,512);range(l,"angle",-180,180);range(l,"alpha",.1,1);
            if(l.has("timing")){
                JSONObject timing=l.getJSONObject("timing");
                range(timing,"from",0,9989);range(timing,"to",1,9990);
                require(timing.getInt("from")<timing.getInt("to"));
            }
            if(l.getString("kind").equals("text")){
                String text=l.getString("text");
                require(!text.trim().isEmpty()&&text.length()<=120&&text.split("\n",-1).length<=4);
                range(l,"size",16,128);colour(l);oneOf(l,"effect","plain","outline","shadow","banner");
                oneOf(l,"font","sans","serif","mono");
            }else{
                require(l.getString("kind").equals("stamp")&&++stamps<=MAX_STAMPS);
                range(l,"size",24,512);PackStore.checkStampName(l.getString("asset"));
            }
        }
        for(int i=0;i<strokes.length();i++){
            JSONObject stroke=strokes.getJSONObject(i);
            oneOf(stroke,"kind","draw","erase","mask");range(stroke,"width",2,100);
            if(stroke.getString("kind").equals("draw")){colour(stroke);oneOf(stroke,"effect","solid","marker","neon");}
            JSONArray coords=stroke.getJSONArray("points");
            require(coords.length()>=2&&coords.length()%2==0);
            points+=coords.length()/2;require(points<=MAX_POINTS);
            for(int k=0;k<coords.length();k++)require(coords.getInt(k)>=0&&coords.getInt(k)<=512);
        }
        if(data.has("outline")){
            JSONObject outline=data.getJSONObject("outline");colour(outline);range(outline,"width",2,32);
        }
        if(data.has("cutout"))validateCutout(data.getJSONObject("cutout"));
        if(data.has("background")){
            JSONObject bg=data.getJSONObject("background");
            colour(bg);range(bg,"tolerance",1,160);
        }
    }
    private static void validateCutout(JSONObject cutout)throws Exception{
        range(cutout,"referenceMs",0,Integer.MAX_VALUE);
        JSONArray marks=cutout.getJSONArray("marks");require(marks.length()<=SubjectCutout.MAX_MARKS);
        int totalPoints=0;
        for(int i=0;i<marks.length();i++){
            JSONObject mark=marks.getJSONObject(i);oneOf(mark,"kind","keep","remove");
            JSONArray points=mark.getJSONArray("points");
            require(points.length()>=2&&points.length()%2==0);
            totalPoints+=points.length()/2;require(totalPoints<=SubjectCutout.MAX_POINTS);
            for(int p=0;p<points.length();p++){int n=points.getInt(p);require(n>=0&&n<=512);}
        }
    }
    private static void require(boolean valid)throws IOException{
        if(!valid)throw new IOException(UiText.t("Confira as camadas e os traços da figurinha."));
    }
    private static void range(JSONObject obj,String key,double min,double max)throws Exception{
        double value=obj.getDouble(key);require(Double.isFinite(value)&&value>=min&&value<=max);
    }
    private static void oneOf(JSONObject obj,String key,String... values)throws Exception{
        require(Arrays.asList(values).contains(obj.getString(key)));
    }
    private static int colour(JSONObject obj)throws Exception{
        String hex=obj.getString("color");require(hex.matches("#[0-9a-fA-F]{6}"));return Color.parseColor(hex);
    }

    Composition(PackStore store,JSONObject settings,Bitmap reference,boolean baseOnly)throws Exception{
        JSONObject composition=data(settings);
        layers=composition==null?new JSONArray():composition.getJSONArray("layers");
        strokes=composition==null?new JSONArray():composition.getJSONArray("strokes");
        background=composition==null?null:composition.optJSONObject("background");
        JSONObject border=composition==null?null:composition.optJSONObject("outline");
        cutout=reference==null?null:new SubjectCutout(composition.getJSONObject("cutout"),reference);
        outline=border==null?null:new SilhouetteOutline(colour(border),border.getInt("width"));
        startMs=MediaPlan.startMs(settings);
        this.baseOnly=baseOnly;
        erase.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        if(baseOnly)return;
        try{
            MediaEngine engine=new MediaEngine(store);
            for(String asset:assets(settings))stamps.put(asset,new Stamp(engine,store.stampFile(asset),asset));
        }catch(Exception failure){
            close();throw failure;
        }
    }
    void apply(Bitmap base,RectF framing,int elapsedMs)throws Exception{
        if(cutout!=null)cutout.apply(base,framing,Math.abs((long)startMs+elapsedMs-cutout.referenceMs)<=32);
        if(background!=null)keyBackground(base);
        Canvas canvas=new Canvas(base);
        boolean hasInk=false,hasErasure=false;
        for(int i=0;i<strokes.length();i++){
            JSONObject stroke=strokes.getJSONObject(i);
            switch(stroke.getString("kind")){
                case "mask": stroke(canvas,stroke,erase);break;
                case "draw":hasInk=true;break;
                case "erase":hasErasure=true;break;
            }
        }
        if(outline!=null)outline.apply(base);
        if(baseOnly)return;
        for(int i=0;i<layers.length();i++){
            JSONObject layer=layers.getJSONObject(i);
            JSONObject timing=layer.optJSONObject("timing");
            int from=timing==null?0:timing.getInt("from");
            if(timing==null||elapsedMs>=from&&elapsedMs<timing.getInt("to"))drawLayer(canvas,layer,elapsedMs-from);
        }
        if(!hasInk)return;
        if(hasErasure)canvas.saveLayer(0,0,512,512,null);
        for(int i=0;i<strokes.length();i++){
            JSONObject stroke=strokes.getJSONObject(i);
            if(stroke.getString("kind").equals("mask"))continue;
            if(stroke.getString("kind").equals("erase")){stroke(canvas,stroke,erase);continue;}
            String effect=stroke.getString("effect");int color=colour(stroke);
            if(effect.equals("neon")){
                resetPaint(color,65);
                stroke(canvas,stroke,paint,2.0f);
            }
            resetPaint(color,effect.equals("marker")?100:255);
            stroke(canvas,stroke,paint);
        }
        if(hasErasure)canvas.restore();
    }
    private void keyBackground(Bitmap base)throws Exception{
        if(pixels==null)pixels=new int[512*512];
        base.getPixels(pixels,0,512,0,0,512,512);
        int key=colour(background),tolerance=background.getInt("tolerance"),feather=24;
        for(int i=0;i<pixels.length;i++){
            int p=pixels[i],alpha=Color.alpha(p);
            if(alpha==0)continue;
            int difference=Math.max(Math.abs(Color.red(p)-Color.red(key)),
                    Math.max(Math.abs(Color.green(p)-Color.green(key)),Math.abs(Color.blue(p)-Color.blue(key))));
            if(difference<tolerance+feather){
                int next=alpha*Math.max(0,difference-tolerance)/feather;
                pixels[i]=(p&0xFFFFFF)|(next<<24);
            }
        }
        base.setPixels(pixels,0,512,0,0,512,512);
    }
    private void resetPaint(int color,int opacity){
        paint.reset();paint.setAntiAlias(true);paint.setFilterBitmap(true);paint.setColor(color);paint.setAlpha(opacity);
    }
    private void stroke(Canvas canvas,JSONObject stroke,Paint brush)throws Exception{stroke(canvas,stroke,brush,1);}
    private void stroke(Canvas canvas,JSONObject stroke,Paint brush,float multiplier)throws Exception{
        JSONArray points=stroke.getJSONArray("points");float width=(float)stroke.getDouble("width")*multiplier;
        if(points.length()==2){
            brush.setStyle(Paint.Style.FILL);
            canvas.drawCircle(points.getInt(0),points.getInt(1),width/2,brush);
            return;
        }
        path.rewind();path.moveTo(points.getInt(0),points.getInt(1));
        for(int i=2;i<points.length();i+=2)path.lineTo(points.getInt(i),points.getInt(i+1));
        brush.setStyle(Paint.Style.STROKE);brush.setStrokeWidth(width);brush.setStrokeCap(Paint.Cap.ROUND);brush.setStrokeJoin(Paint.Join.ROUND);
        canvas.drawPath(path,brush);
    }
    private void drawLayer(Canvas canvas,JSONObject layer,int time)throws Exception{
        canvas.save();
        try{
            canvas.translate((float)layer.getDouble("x"),(float)layer.getDouble("y"));
            canvas.rotate((float)layer.getDouble("angle"));
            float size=(float)layer.getDouble("size");int alpha=Math.round((float)layer.getDouble("alpha")*255);
            resetPaint(Color.WHITE,alpha);
            if(layer.getString("kind").equals("stamp")){
                Stamp stamp=stamps.get(layer.getString("asset"));
                if(stamp!=null)stamp.draw(canvas,rect,paint,size,time);
                return;
            }
            drawText(canvas,layer,size,alpha);
        }finally{canvas.restore();}
    }
    private void drawText(Canvas canvas,JSONObject layer,float size,int alpha)throws Exception{
        String font=layer.getString("font"),effect=layer.getString("effect");
        paint.setTypeface(Typeface.create(font.equals("serif")?"serif":font.equals("mono")?"monospace":"sans-serif",Typeface.BOLD));
        paint.setTextSize(size);paint.setTextAlign(Paint.Align.CENTER);
        String[] lines=layer.getString("text").split("\n",-1);
        float maxWidth=1;
        for(String line:lines)maxWidth=Math.max(maxWidth,paint.measureText(line));
        float scale=Math.min(1,480/maxWidth);
        canvas.scale(scale,1);
        int color=colour(layer);
        for(int i=0;i<lines.length;i++){
            String text=lines[i];float y=(i-(lines.length-1)/2f)*size*1.22f, baseline=y+size*.34f;
            if(effect.equals("banner")&&!text.isEmpty()){
                float w=paint.measureText(text)/2+size*.20f;
                rect.set(-w,y-size*.57f,w,y+size*.61f);
                paint.setColor(0xff201637);paint.setAlpha(alpha*86/100);canvas.drawRoundRect(rect,size*.18f,size*.18f,paint);
            }
            if(effect.equals("outline")||effect.equals("shadow")){
                paint.setColor(Color.BLACK);paint.setAlpha(alpha*88/100);
                if(effect.equals("outline")){
                    paint.setStyle(Paint.Style.STROKE);paint.setStrokeJoin(Paint.Join.ROUND);paint.setStrokeWidth(size*.12f);
                    canvas.drawText(text,0,baseline,paint);paint.setStyle(Paint.Style.FILL);
                }else canvas.drawText(text,size*.06f,baseline+size*.09f,paint);
            }
            paint.setColor(color);paint.setAlpha(alpha);canvas.drawText(text,0,baseline,paint);
        }
    }
    @Override public void close(){
        for(Stamp stamp:stamps.values())stamp.close();
        if(cutout!=null)cutout.close();
        if(outline!=null)outline.close();
    }

    private static final class Stamp {
        private final MediaEngine.FrameSource frames;
        private final Bitmap still;
        private final int duration;

        Stamp(MediaEngine engine,File file,String name)throws Exception{
            JSONObject info=inspect(engine,file,name);
            boolean animated=info.getString("kind").equals("animation");
            frames=animated?new MediaEngine.FrameSource(file,name,info):null;
            still=animated?null:engine.decodeImage(file,512);
            duration=Math.max(1,info.optInt("durationMs"));
        }
        static JSONObject inspect(MediaEngine engine,File file,String name)throws Exception{
            if(!file.isFile()||file.length()>8_000_000||!Rules.image(name))
                throw new IOException(UiText.t("Escolha uma imagem, figurinha WebP ou GIF de até 8 MB."));
            JSONObject info=engine.inspect(file,name);
            String kind=info.getString("kind");
            if(!kind.equals("image")&&(!kind.equals("animation")||Math.max(info.getInt("width"),info.getInt("height"))>1024))
                throw new IOException(UiText.t("Use um carimbo animado de até 1024 pixels."));
            return info;
        }
        void draw(Canvas c,RectF bounds,Paint paint,float size,int elapsed)throws Exception{
            Bitmap bitmap=still!=null?still:frames.at(elapsed%duration);
            try{
                float scale=size/Math.max(bitmap.getWidth(),bitmap.getHeight());
                float w=bitmap.getWidth()*scale/2,h=bitmap.getHeight()*scale/2;
                bounds.set(-w,-h,w,h);c.drawBitmap(bitmap,null,bounds,paint);
            }finally{if(still==null)bitmap.recycle();}
        }
        void close(){
            if(still!=null)still.recycle();
            if(frames!=null)try{frames.close();}catch(Exception ignored){}
        }
    }
    static JSONObject inspectStamp(PackStore store,File file,String name)throws Exception{
        return Stamp.inspect(new MediaEngine(store),file,name);
    }
}
