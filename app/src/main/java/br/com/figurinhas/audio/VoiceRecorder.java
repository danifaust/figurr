package br.com.figurinhas.audio;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.MediaRecorder;
import android.os.*;
import java.io.*;
import java.util.UUID;

/** Foreground, explicit-start microphone capture. Drafts never leave private cache. */
final class VoiceRecorder {
    interface Listener {void started();void finished(File file);void failed(String message);}
    private final Context context;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private MediaRecorder recorder;
    private File file;
    private Listener listener;
    private final Runnable limit=()->stop();
    VoiceRecorder(Context context){this.context=context;}
    boolean isRecording(){return recorder!=null;}
    void start(Listener callback)throws Exception{
        if(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)throw new SecurityException(UiText.t("Permita o microfone para gravar sua voz."));
        if(recorder!=null)throw new IOException(UiText.t("Uma gravação já está em andamento."));
        listener=callback;file=new File(context.getCacheDir(),"voice-"+UUID.randomUUID()+".m4a");
        try{
            recorder=Build.VERSION.SDK_INT>=31?new MediaRecorder(context):new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioChannels(1);recorder.setAudioSamplingRate(48000);recorder.setAudioEncodingBitRate(64000);
            recorder.setMaxDuration(10000);recorder.setMaxFileSize(1000000);recorder.setOutputFile(file.getPath());
            recorder.setOnInfoListener((r,what,extra)->{if(r==recorder&&(what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED||what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED))stop();});
            recorder.setOnErrorListener((r,what,extra)->{if(r!=recorder)return;Listener l=listener;cancel();if(l!=null)l.failed(UiText.t("A gravação foi interrompida. Tente novamente."));});
            recorder.prepare();recorder.start();handler.postDelayed(limit,10000);callback.started();
        }catch(Exception e){cancel();throw e;}
    }
    void stop(){
        if(recorder==null)return;
        handler.removeCallbacks(limit);MediaRecorder active=recorder;recorder=null;File completed=file;Listener callback=listener;file=null;listener=null;
        boolean valid=true;try{active.stop();}catch(RuntimeException e){valid=false;}finally{active.release();}
        if(valid&&completed!=null&&completed.length()>128){if(callback!=null)callback.finished(completed);}
        else{if(completed!=null)completed.delete();if(callback!=null)callback.failed(UiText.t("A gravação ficou curta demais. Grave pelo menos meio segundo."));}
    }
    void cancel(){
        handler.removeCallbacks(limit);if(recorder!=null){try{recorder.stop();}catch(RuntimeException ignored){}recorder.release();recorder=null;}
        if(file!=null){file.delete();file=null;}listener=null;
    }
}
