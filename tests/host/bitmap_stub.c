#include "android/bitmap.h"
static jbyteArray bytes;static jbyte *pixels;
int AndroidBitmap_getInfo(JNIEnv *e,jobject b,AndroidBitmapInfo *i){jclass c=(*e)->GetObjectClass(e,b);i->width=(*e)->GetIntField(e,b,(*e)->GetFieldID(e,c,"width","I"));i->height=(*e)->GetIntField(e,b,(*e)->GetFieldID(e,c,"height","I"));i->stride=i->width*4;i->format=1;return 0;}
int AndroidBitmap_lockPixels(JNIEnv *e,jobject b,void **p){jclass c=(*e)->GetObjectClass(e,b);bytes=(*e)->GetObjectField(e,b,(*e)->GetFieldID(e,c,"pixels","[B"));pixels=(*e)->GetByteArrayElements(e,bytes,0);*p=pixels;return pixels?0:-1;}
int AndroidBitmap_unlockPixels(JNIEnv *e,jobject b){(*e)->ReleaseByteArrayElements(e,bytes,pixels,JNI_ABORT);return 0;}
