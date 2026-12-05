#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
/* Public LAME 3.100 API. Link to a separately supplied LGPL shared library. */
typedef struct lame_global_struct* lame_t;
extern lame_t lame_init(void);
extern int lame_set_in_samplerate(lame_t,int);
extern int lame_set_num_channels(lame_t,int);
extern int lame_set_brate(lame_t,int);
extern int lame_set_quality(lame_t,int);
extern int lame_set_bWriteVbrTag(lame_t,int);
extern int lame_init_params(lame_t);
extern int lame_encode_buffer(lame_t,const short*,const short*,int,unsigned char*,int);
extern int lame_encode_buffer_interleaved(lame_t,short*,int,unsigned char*,int);
extern int lame_encode_flush(lame_t,unsigned char*,int);
extern int lame_close(lame_t);
static void error(JNIEnv* env,const char* msg){jclass c=(*env)->FindClass(env,"java/lang/IllegalStateException");if(c)(*env)->ThrowNew(env,c,msg);}
static jbyteArray result(JNIEnv* env,unsigned char* output,int n){if(n<0){error(env,"LAME encoding failed");return NULL;}jbyteArray out=(*env)->NewByteArray(env,n);if(out&&n)(*env)->SetByteArrayRegion(env,out,0,n,(const jbyte*)output);return out;}
JNIEXPORT jlong JNICALL Java_com_yagay_ydouyin_Mp3Encoder_nOpen(JNIEnv* env,jclass cls,jint rate,jint channels,jint bitrate){(void)env;(void)cls;lame_t l=lame_init();if(!l)return 0;if(lame_set_in_samplerate(l,rate)<0||lame_set_num_channels(l,channels)<0||lame_set_brate(l,bitrate)<0||lame_set_quality(l,2)<0||lame_set_bWriteVbrTag(l,0)<0||lame_init_params(l)<0){lame_close(l);return 0;}return (jlong)(intptr_t)l;}
JNIEXPORT jbyteArray JNICALL Java_com_yagay_ydouyin_Mp3Encoder_nEncode(JNIEnv* env,jclass cls,jlong handle,jshortArray samples,jint frames,jint channels){(void)cls;if(!handle||frames<=0||frames>65536||(channels!=1&&channels!=2)||!samples||(*env)->GetArrayLength(env,samples)<frames*channels){error(env,"Invalid PCM");return NULL;}int cap=frames+frames/4+7201;unsigned char* buffer=malloc((size_t)cap);if(!buffer){error(env,"MP3 buffer allocation failed");return NULL;}jshort* pcm=(*env)->GetShortArrayElements(env,samples,NULL);if(!pcm){free(buffer);return NULL;}lame_t l=(lame_t)(intptr_t)handle;int n=channels==1?lame_encode_buffer(l,pcm,pcm,frames,buffer,cap):lame_encode_buffer_interleaved(l,pcm,frames,buffer,cap);(*env)->ReleaseShortArrayElements(env,samples,pcm,JNI_ABORT);jbyteArray out=result(env,buffer,n);free(buffer);return out;}
JNIEXPORT jbyteArray JNICALL Java_com_yagay_ydouyin_Mp3Encoder_nFinish(JNIEnv* env,jclass cls,jlong handle){(void)cls;unsigned char output[7200];if(!handle){error(env,"Encoder closed");return NULL;}return result(env,output,lame_encode_flush((lame_t)(intptr_t)handle,output,sizeof(output)));}
JNIEXPORT void JNICALL Java_com_yagay_ydouyin_Mp3Encoder_nClose(JNIEnv* env,jclass cls,jlong handle){(void)env;(void)cls;if(handle)lame_close((lame_t)(intptr_t)handle);}
