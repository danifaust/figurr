#include <jni.h>
#include <android/bitmap.h>
#include <webp/mux.h>
#include <webp/encode.h>
#include <webp/decode.h>
#include <webp/demux.h>
#include <opus.h>
#include <stdlib.h>
#include <stdint.h>
#include <string.h>
#include <stdio.h>
#include <time.h>

typedef struct { WebPAnimEncoder *encoder; WebPConfig config; } Animation;
static void fail(JNIEnv *env, const char *message) { jclass c=(*env)->FindClass(env,"java/io/IOException"); (*env)->ThrowNew(env,c,message); }

static uint8_t byte_clamp(int n){return n<0?0:n>255?255:(uint8_t)n;}
JNIEXPORT void JNICALL Java_com_danifaust_figurr_NativeMedia_yuv(JNIEnv *env,jclass cls,jobject target,jobject ybuf,jint yr,jint yp,jobject ubuf,jint ur,jint up,jobject vbuf,jint vr,jint vp,jint left,jint top,jint width,jint height,jboolean bt709,jboolean full) {
    AndroidBitmapInfo info;void *pixels=NULL;
    uint8_t *y=(*env)->GetDirectBufferAddress(env,ybuf),*u=(*env)->GetDirectBufferAddress(env,ubuf),*v=(*env)->GetDirectBufferAddress(env,vbuf);
    jlong yc=(*env)->GetDirectBufferCapacity(env,ybuf),uc=(*env)->GetDirectBufferCapacity(env,ubuf),vc=(*env)->GetDirectBufferCapacity(env,vbuf);
    if(!y||!u||!v||left<0||top<0||left>32768||top>32768||width<1||height<1||width>32768||height>32768||yr<1||ur<1||vr<1||yp<1||up<1||vp<1||
        (jlong)(top+height-1)*yr+(jlong)(left+width-1)*yp>=yc || (jlong)((top+height-1)/2)*ur+(jlong)((left+width-1)/2)*up>=uc || (jlong)((top+height-1)/2)*vr+(jlong)((left+width-1)/2)*vp>=vc ||
        AndroidBitmap_getInfo(env,target,&info)!=0||info.format!=ANDROID_BITMAP_FORMAT_RGBA_8888||info.width<1||info.height<1||info.width>1536||info.height>1536){fail(env,"Planos YUV inválidos.");return;}
    if(AndroidBitmap_lockPixels(env,target,&pixels)!=0){fail(env,"Não foi possível escrever o quadro.");return;}
    // Fixed point BT.601 / BT.709; respect codec range and all plane strides.
    const int cy=full?256:298,rv=bt709?(full?403:459):(full?359:409),gu=bt709?(full?48:55):(full?88:100),gv=bt709?(full?120:136):(full?183:208),bu=bt709?(full?475:541):(full?454:516);
    for(uint32_t row=0;row<info.height;row++){
        int sy=top+(int)((int64_t)row*height/info.height);uint8_t *out=(uint8_t*)pixels+row*info.stride;
        for(uint32_t col=0;col<info.width;col++){
            int sx=left+(int)((int64_t)col*width/info.width),a=cy*((int)y[(size_t)sy*yr+(size_t)sx*yp]-(full?0:16)),b=(int)u[(size_t)(sy/2)*ur+(size_t)(sx/2)*up]-128,c=(int)v[(size_t)(sy/2)*vr+(size_t)(sx/2)*vp]-128;
            out[col*4]=byte_clamp((a+rv*c+128)>>8);out[col*4+1]=byte_clamp((a-gu*b-gv*c+128)>>8);out[col*4+2]=byte_clamp((a+bu*b+128)>>8);out[col*4+3]=255;
        }
    }
    AndroidBitmap_unlockPixels(env,target);
}

static jlong begin_animation(JNIEnv *env,jint quality,jboolean compact) {
    Animation *a=calloc(1,sizeof(*a));
    if(!a) { fail(env,"Sem memória para codificar a animação.");return 0; }
    WebPAnimEncoderOptions options; WebPAnimEncoderOptionsInit(&options); options.anim_params.loop_count=0;
    options.minimize_size=1;
    options.allow_mixed=compact;
    a->encoder=WebPAnimEncoderNew(512,512,&options);
    WebPConfigInit(&a->config); a->config.quality=quality; a->config.method=compact?5:4; a->config.thread_level=1;
    if(!a->encoder) {free(a);fail(env,"Não foi possível iniciar o WebP.");return 0;}
    return (jlong)(intptr_t)a;
}
JNIEXPORT jlong JNICALL Java_com_danifaust_figurr_NativeMedia_begin(JNIEnv *env,jclass cls,jint quality) {
    return begin_animation(env,quality,JNI_FALSE);
}
JNIEXPORT jlong JNICALL Java_com_danifaust_figurr_NativeMedia_beginConfigured(JNIEnv *env,jclass cls,jint quality,jboolean compact) {
    return begin_animation(env,quality,compact);
}
static void encode_frame(JNIEnv *env,jlong handle,jobject bitmap,jint timestamp,jint quality) {
    Animation *a=(Animation*)(intptr_t)handle; AndroidBitmapInfo info; void *pixels=NULL;
    if(!a || AndroidBitmap_getInfo(env,bitmap,&info)!=0 || info.width!=512 || info.height!=512 || info.format!=ANDROID_BITMAP_FORMAT_RGBA_8888) {fail(env,"Quadro inválido para WebP.");return;}
    if(AndroidBitmap_lockPixels(env,bitmap,&pixels)!=0){fail(env,"Não foi possível ler o quadro.");return;}
    uint8_t *rgba=malloc(512*512*4);
    if(!rgba){AndroidBitmap_unlockPixels(env,bitmap);fail(env,"Sem memória para o quadro.");return;}
    for(int y=0;y<512;y++)for(int x=0;x<512;x++){
        uint8_t *p=(uint8_t*)pixels+y*info.stride+x*4,*q=rgba+(y*512+x)*4; int alpha=p[3];
        q[3]=alpha;
        for(int c=0;c<3;c++){int value=alpha && alpha<255 ? (p[c]*255+alpha/2)/alpha : p[c];q[c]=(uint8_t)(value>255?255:value);}
    }
    AndroidBitmap_unlockPixels(env,bitmap);
    WebPPicture picture;WebPPictureInit(&picture);picture.width=512;picture.height=512;picture.use_argb=1;
    WebPConfig config=a->config;
    if(quality>=0)config.quality=quality;
    int ok=WebPPictureImportRGBA(&picture,rgba,512*4) && WebPAnimEncoderAdd(a->encoder,&picture,timestamp,&config);
    WebPPictureFree(&picture);free(rgba);
    if(!ok)fail(env,"Falha ao codificar um quadro da animação.");
}
JNIEXPORT void JNICALL Java_com_danifaust_figurr_NativeMedia_frame(JNIEnv *env,jclass cls,jlong handle,jobject bitmap,jint timestamp) {
    encode_frame(env,handle,bitmap,timestamp,-1);
}
JNIEXPORT void JNICALL Java_com_danifaust_figurr_NativeMedia_frameAtQuality(JNIEnv *env,jclass cls,jlong handle,jobject bitmap,jint timestamp,jint quality) {
    if(quality<20 || quality>90){fail(env,"Qualidade do quadro inválida.");return;}
    encode_frame(env,handle,bitmap,timestamp,quality);
}
JNIEXPORT jbyteArray JNICALL Java_com_danifaust_figurr_NativeMedia_finish(JNIEnv *env,jclass cls,jlong handle,jint duration) {
    Animation *a=(Animation*)(intptr_t)handle;WebPData data;WebPDataInit(&data);jbyteArray result=NULL;
    if(a && WebPAnimEncoderAdd(a->encoder,NULL,duration,NULL) && WebPAnimEncoderAssemble(a->encoder,&data)){
        result=(*env)->NewByteArray(env,(jsize)data.size);
        if(result)(*env)->SetByteArrayRegion(env,result,0,(jsize)data.size,(const jbyte*)data.bytes);
    }else fail(env,"Não foi possível finalizar o WebP.");
    WebPDataClear(&data);if(a){WebPAnimEncoderDelete(a->encoder);free(a);}return result;
}
JNIEXPORT void JNICALL Java_com_danifaust_figurr_NativeMedia_abandon(JNIEnv *env,jclass cls,jlong handle) {
    Animation *a=(Animation*)(intptr_t)handle;if(a){WebPAnimEncoderDelete(a->encoder);free(a);}
}
JNIEXPORT jintArray JNICALL Java_com_danifaust_figurr_NativeMedia_webpInfo(JNIEnv *env,jclass cls,jbyteArray bytes) {
    jsize size=(*env)->GetArrayLength(env,bytes);jbyte *p=(*env)->GetByteArrayElements(env,bytes,NULL);WebPData data={(uint8_t*)p,(size_t)size};
    WebPDemuxer *demux=WebPDemux(&data);jint values[4]={0};
    if(demux){values[0]=WebPDemuxGetI(demux,WEBP_FF_CANVAS_WIDTH);values[1]=WebPDemuxGetI(demux,WEBP_FF_CANVAS_HEIGHT);values[2]=WebPDemuxGetI(demux,WEBP_FF_FRAME_COUNT);
        WebPIterator it;if(WebPDemuxGetFrame(demux,1,&it)){do{values[3]+=it.duration;}while(WebPDemuxNextFrame(&it));WebPDemuxReleaseIterator(&it);}WebPDemuxDelete(demux);
    }
    (*env)->ReleaseByteArrayElements(env,bytes,p,JNI_ABORT);jintArray result=(*env)->NewIntArray(env,4);(*env)->SetIntArrayRegion(env,result,0,4,values);return result;
}
JNIEXPORT jbyteArray JNICALL Java_com_danifaust_figurr_NativeMedia_webpFrame(JNIEnv *env,jclass cls,jbyteArray bytes,jint at) {
    jsize size=(*env)->GetArrayLength(env,bytes);jbyte *p=(*env)->GetByteArrayElements(env,bytes,NULL);WebPData data={(uint8_t*)p,(size_t)size};
    WebPAnimDecoderOptions options;WebPAnimDecoderOptionsInit(&options);options.color_mode=MODE_rgbA;
    int width=0,height=0;WebPGetInfo((uint8_t*)p,size,&width,&height);
    WebPAnimDecoder *decoder=(width>0&&height>0&&width<=4096&&height<=4096)?WebPAnimDecoderNew(&data,&options):NULL;jbyteArray result=NULL;
    if(decoder){WebPAnimInfo info;WebPAnimDecoderGetInfo(decoder,&info);uint8_t *frame;int timestamp=0;
        if(info.canvas_width<=4096 && info.canvas_height<=4096)while(WebPAnimDecoderGetNext(decoder,&frame,&timestamp))if(timestamp>at || !WebPAnimDecoderHasMoreFrames(decoder)){
            int n=info.canvas_width*info.canvas_height*4;result=(*env)->NewByteArray(env,n);if(result)(*env)->SetByteArrayRegion(env,result,0,n,(jbyte*)frame);break;
        }
        WebPAnimDecoderDelete(decoder);
    }
    (*env)->ReleaseByteArrayElements(env,bytes,p,JNI_ABORT);if(!result)fail(env,"Não foi possível decodificar o WebP.");return result;
}

static void le32(uint8_t *p,uint32_t v){for(int i=0;i<4;i++)p[i]=(v>>(8*i))&255;}
static void le64(uint8_t *p,uint64_t v){for(int i=0;i<8;i++)p[i]=(v>>(8*i))&255;}
static int page(FILE *out,const uint8_t *packet,int length,int flags,uint64_t granule,uint32_t serial,uint32_t sequence){
    int segments=length/255+1,total=27+segments+length;uint8_t *bytes=calloc(1,total);if(!bytes)return 0;
    memcpy(bytes,"OggS",4);bytes[5]=flags;le64(bytes+6,granule);le32(bytes+14,serial);le32(bytes+18,sequence);bytes[26]=segments;
    for(int i=0;i<segments;i++)bytes[27+i]=i<segments-1?255:length%255;
    memcpy(bytes+27+segments,packet,length);uint32_t crc=0;
    for(int i=0;i<total;i++){crc^=(uint32_t)bytes[i]<<24;for(int bit=0;bit<8;bit++)crc=(crc<<1)^((crc&0x80000000)?0x04c11db7:0);}
    le32(bytes+22,crc);int ok=fwrite(bytes,1,total,out)==(size_t)total;free(bytes);return ok;
}
JNIEXPORT void JNICALL Java_com_danifaust_figurr_NativeMedia_opus(JNIEnv *env,jclass cls,jshortArray pcm,jint bitrate,jstring destination){
    if(bitrate<16||bitrate>64||(*env)->GetArrayLength(env,pcm)>480000){fail(env,"Parâmetros de áudio inválidos.");return;}
    const char *path=(*env)->GetStringUTFChars(env,destination,NULL);FILE *out=fopen(path,"wb");(*env)->ReleaseStringUTFChars(env,destination,path);
    if(!out){fail(env,"Não foi possível criar o áudio.");return;}
    int error;OpusEncoder *encoder=opus_encoder_create(48000,1,OPUS_APPLICATION_AUDIO,&error);
    if(error!=OPUS_OK){fclose(out);fail(env,"Não foi possível iniciar Opus.");return;}
    opus_encoder_ctl(encoder,OPUS_SET_BITRATE(bitrate*1000));opus_encoder_ctl(encoder,OPUS_SET_COMPLEXITY(5));int skip=0;opus_encoder_ctl(encoder,OPUS_GET_LOOKAHEAD(&skip));
    uint8_t head[19]={0};memcpy(head,"OpusHead",8);head[8]=1;head[9]=1;head[10]=skip&255;head[11]=(skip>>8)&255;le32(head+12,48000);
    uint8_t tags[34]={0};memcpy(tags,"OpusTags",8);le32(tags+8,18);memcpy(tags+12,"Figurinhas Android",18);le32(tags+30,0);
    uint32_t serial=(uint32_t)time(NULL)^0x1a2b3c4d,sequence=0;int ok=page(out,head,19,2,0,serial,sequence++)&&page(out,tags,34,0,0,serial,sequence++);
    int count=(*env)->GetArrayLength(env,pcm);jshort *samples=(*env)->GetShortArrayElements(env,pcm,NULL);
    int packets=(count+skip+959)/960;uint8_t packet[4096];opus_int16 frame[960];
    for(int index=0;ok && index<packets;index++){
        memset(frame,0,sizeof(frame));for(int i=0;i<960 && index*960+i<count;i++)frame[i]=samples[index*960+i];
        int length=opus_encode(encoder,frame,960,packet,sizeof(packet));int last=index==packets-1;
        uint64_t granule=last?(uint64_t)count+skip:(uint64_t)(index+1)*960;
        ok=length>0 && page(out,packet,length,last?4:0,granule,serial,sequence++);
    }
    (*env)->ReleaseShortArrayElements(env,pcm,samples,JNI_ABORT);opus_encoder_destroy(encoder);if(fclose(out)!=0)ok=0;
    if(!ok)fail(env,"Falha ao codificar áudio Opus.");
}
