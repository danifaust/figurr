package br.com.figurinhas.audio;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.test.InstrumentationTestCase;
import java.io.File;

/** Checks permission boundaries without granting permissions or opening a microphone. */
public class RecorderInstrumentationTest extends InstrumentationTestCase {
    public void testDeniedMicrophoneNeverStartsCapture()throws Exception{
        Context denied=new ContextWrapper(getInstrumentation().getTargetContext()){
            @Override public int checkSelfPermission(String permission){return PackageManager.PERMISSION_DENIED;}
        };
        VoiceRecorder recorder=new VoiceRecorder(denied);
        try{recorder.start(new VoiceRecorder.Listener(){public void started(){fail("Microphone started without permission");}public void finished(File f){fail("Unexpected recording");}public void failed(String message){fail("Permission must be rejected before capture");}});fail("Permission was not checked");}
        catch(SecurityException expected){assertFalse(recorder.isRecording());}
        finally{recorder.cancel();}
    }
    public void testOnlyMicrophonePermissionIsRequested()throws Exception{
        Context c=getInstrumentation().getTargetContext();PackageInfo info=c.getPackageManager().getPackageInfo(c.getPackageName(),PackageManager.GET_PERMISSIONS);
        assertNotNull(info.requestedPermissions);assertEquals(1,info.requestedPermissions.length);assertEquals("android.permission.RECORD_AUDIO",info.requestedPermissions[0]);
    }
}
