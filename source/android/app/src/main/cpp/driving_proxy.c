/* MOAI Deluxe video/input adapter. Original runner stays unchanged; all games use the proxy.
 * The proxy installs the input callback before the core loads the game/starts its frame thread.
 * No frame-thread callback replacement, binary patching or extra downloaded native code. */
#include <stdint.h>
#include <stdbool.h>
#include <stddef.h>
#include <stdatomic.h>
#include <dlfcn.h>
#include <stdlib.h>
#include <string.h>
#ifdef __ANDROID__
#include <jni.h>
#endif

struct retro_game_info;struct retro_system_info;
struct retro_game_geometry {unsigned base_width,base_height,max_width,max_height;float aspect_ratio;};
struct retro_system_timing {double fps,sample_rate;};
struct retro_system_av_info {struct retro_game_geometry geometry;struct retro_system_timing timing;};
typedef bool (*environment_cb_t)(unsigned,void*);
typedef void (*video_cb_t)(const void*,unsigned,unsigned,size_t);
typedef void (*audio_cb_t)(int16_t,int16_t);
typedef size_t (*batch_cb_t)(const int16_t*,size_t);
typedef void (*poll_cb_t)(void);
static void *core;
static bool driving_mode=true;
static bool warm_boot;
static unsigned boot_frames;
static _Atomic bool reset_requested;
void moai_first_boot(bool enabled){warm_boot=enabled;boot_frames=0;}
static unsigned rotation,pixel_format;
static environment_cb_t environment;
static video_cb_t video;
static unsigned char *frame;
static size_t capacity;
static _Atomic int aspect_micros;
void moai_driving_mode(bool enabled){driving_mode=enabled;}
int moai_video_aspect(void){return atomic_load(&aspect_micros);}
static void geometry(struct retro_game_geometry *g){
    if(rotation&1){unsigned tmp=g->base_width;g->base_width=g->base_height;g->base_height=tmp;tmp=g->max_width;g->max_width=g->max_height;g->max_height=tmp;}
    float ratio=g->aspect_ratio;
    if(!(ratio>0)&&g->base_height)ratio=(float)g->base_width/g->base_height;
    if(ratio>0&&ratio<20)atomic_store(&aspect_micros,(int)(ratio*1000000));
}
static bool environment_proxy(unsigned command,void *data){
    if(command==1&&data){unsigned r=*(unsigned*)data;if(r>3)return false;rotation=r;return true;}
    if(command==10&&data){unsigned fmt=*(unsigned*)data;if(fmt>2)return false;bool ok=environment&&environment(command,data);if(ok)pixel_format=fmt;return ok;}
    if(command==37&&data){struct retro_game_geometry g=*(struct retro_game_geometry*)data;geometry(&g);return environment&&environment(command,&g);}
    if(command==32&&data){struct retro_system_av_info a=*(struct retro_system_av_info*)data;geometry(&a.geometry);return environment&&environment(command,&a);}
    return environment&&environment(command,data);
}
static void video_proxy(const void *data,unsigned w,unsigned h,size_t pitch){
    if(!video)return;
    unsigned r=rotation,bpp=pixel_format==1?4:2;
    unsigned outw=(r&1)?h:w,outh=(r&1)?w:h;
    if(!r){video(data,w,h,pitch);return;}
    if(!data){video(NULL,outw,outh,(size_t)outw*bpp);return;}
    if(data==(void*)(intptr_t)-1||!w||!h||w>8192||h>8192||pitch<(size_t)w*bpp)return;
    size_t bytes=(size_t)outw*outh*bpp;
    if(bytes>capacity){void *next=realloc(frame,bytes);if(!next)return;frame=next;capacity=bytes;}
    for(unsigned y=0;y<h;y++)for(unsigned x=0;x<w;x++){
        unsigned dx,dy;
        if(r==1){dx=y;dy=w-1-x;} /* libretro rotations are counter-clockwise */
        else if(r==2){dx=w-1-x;dy=h-1-y;}
        else {dx=h-1-y;dy=x;}
        memcpy(frame+((size_t)dy*outw+dx)*bpp,(const unsigned char*)data+(size_t)y*pitch+(size_t)x*bpp,bpp);
    }
    video(frame,outw,outh,(size_t)outw*bpp);
}
typedef int16_t (*input_cb_t)(unsigned,unsigned,unsigned,unsigned);
static input_cb_t fallback;
static _Atomic int masks[2], steering[2], throttle[2], brake[2];
static void (*f_init)(void),(*f_deinit)(void),(*f_run)(void),(*f_reset)(void),(*f_unload)(void);
static bool (*f_load)(const struct retro_game_info *);
static void (*f_av)(struct retro_system_av_info *);
static void (*f_info)(struct retro_system_info *);
static void (*f_env)(environment_cb_t);static void (*f_video)(video_cb_t);
static void (*f_audio)(audio_cb_t);static void (*f_batch)(batch_cb_t);static void (*f_poll)(poll_cb_t);
static void (*f_input)(input_cb_t);
static void (*f_controller)(unsigned,unsigned);
static int clamp(int value,int low,int high){return value<low?low:value>high?high:value;}
void moai_driving_state(unsigned port,int mask,int wheel,int gas,int stop){
    if(port>=2)return;
    atomic_store(&masks[port],mask);atomic_store(&steering[port],clamp(wheel,-32767,32767));
    atomic_store(&throttle[port],clamp(gas,0,32767));atomic_store(&brake[port],clamp(stop,0,32767));
}
int16_t moai_driving_input(unsigned port,unsigned device,unsigned index,unsigned id){
    if(!driving_mode)return fallback?fallback(port,device,index,id):0;
    if(port>=2)return 0;
    device&=255;
    if(device==5){ /* RETRO_DEVICE_ANALOG */
        if(index==0&&id==0)return (int16_t)atomic_load(&steering[port]);
        if(index==2&&id==13)return (int16_t)atomic_load(&throttle[port]);
        if(index==2&&id==12)return (int16_t)atomic_load(&brake[port]);
        return 0;
    }
    if(device==1){ /* RETRO_DEVICE_JOYPAD */
        if(id==6||id==7)return 0; /* Steering is already analog; avoid FBNeo digital saturation. */
        if(id==13)return atomic_load(&throttle[port])>0; /* R2 accelerator */
        if(id==12)return atomic_load(&brake[port])>0;    /* L2 brake */
        if(id==0)return (atomic_load(&masks[port])&(64|128|256))!=0; /* B gear: Android X/Y/shoulder */
        if(fallback)return fallback(port,device,index,id);
    }
    return 0;
}
/* Resolve every required symbol before exposing the proxy to the runner. */
bool moai_driving_open(const char *path){
    if(core)return false;
    void *handle=dlopen(path,RTLD_NOW|RTLD_LOCAL);if(!handle)return false;
#define GET(field,name) *(void **)(&field)=dlsym(handle,name)
    GET(f_init,"retro_init");GET(f_deinit,"retro_deinit");GET(f_run,"retro_run");GET(f_reset,"retro_reset");
    GET(f_unload,"retro_unload_game");GET(f_load,"retro_load_game");GET(f_av,"retro_get_system_av_info");
    GET(f_info,"retro_get_system_info");GET(f_env,"retro_set_environment");GET(f_video,"retro_set_video_refresh");
    GET(f_audio,"retro_set_audio_sample");GET(f_batch,"retro_set_audio_sample_batch");GET(f_poll,"retro_set_input_poll");
    GET(f_input,"retro_set_input_state");GET(f_controller,"retro_set_controller_port_device");
#undef GET
    if(!f_init||!f_deinit||!f_run||!f_reset||!f_unload||!f_load||!f_av||!f_env||!f_video||!f_audio||!f_batch||!f_poll||!f_input){dlclose(handle);return false;}
    for(unsigned p=0;p<2;p++)moai_driving_state(p,0,0,0,0);
    rotation=0;pixel_format=0;atomic_store(&aspect_micros,0);core=handle;return true;
}
void retro_init(void){f_init();}
void retro_deinit(void){f_deinit();free(frame);frame=NULL;capacity=0;}
void retro_run(void){
    if(atomic_exchange(&reset_requested,false))f_reset();
    f_run();
    /* Pac-Man 25th initializes EEPROM then waits for a warm reset. Run it on this thread. */
    if(warm_boot&&++boot_frames>=600){warm_boot=false;f_reset();}
}
void retro_reset(void){atomic_store(&reset_requested,true);}
void retro_unload_game(void){f_unload();}
bool retro_load_game(const struct retro_game_info *info){return f_load(info);}
void retro_get_system_av_info(struct retro_system_av_info *info){f_av(info);geometry(&info->geometry);}
void retro_get_system_info(struct retro_system_info *info){if(f_info)f_info(info);}
void retro_set_environment(environment_cb_t cb){environment=cb;f_env(environment_proxy);}
void retro_set_video_refresh(video_cb_t cb){video=cb;f_video(video_proxy);}
void retro_set_audio_sample(audio_cb_t cb){f_audio(cb);}
void retro_set_audio_sample_batch(batch_cb_t cb){f_batch(cb);}
void retro_set_input_poll(poll_cb_t cb){f_poll(cb);}
void retro_set_input_state(input_cb_t cb){fallback=cb;f_input(moai_driving_input);}
void retro_set_controller_port_device(unsigned port,unsigned device){if(f_controller)f_controller(port,device);}
#ifdef __ANDROID__
JNIEXPORT jboolean JNICALL Java_com_infomak_moailite_ArcadeDrivingBridge_nativePrepare(JNIEnv *env,jclass type,jstring path,jboolean driving,jboolean firstBoot){
    (void)type;const char *text=(*env)->GetStringUTFChars(env,path,0);if(!text)return JNI_FALSE;
    driving_mode=driving==JNI_TRUE;moai_first_boot(firstBoot==JNI_TRUE);bool ok=moai_driving_open(text);(*env)->ReleaseStringUTFChars(env,path,text);return ok?JNI_TRUE:JNI_FALSE;
}
JNIEXPORT jint JNICALL Java_com_infomak_moailite_ArcadeDrivingBridge_nativeAspect(JNIEnv *env,jclass type){(void)env;(void)type;return moai_video_aspect();}
JNIEXPORT void JNICALL Java_com_infomak_moailite_ArcadeDrivingBridge_nativeState(JNIEnv *env,jclass type,jint player,jint mask,jint wheel,jint gas,jint stop){
    (void)env;(void)type;moai_driving_state((unsigned)player,mask,wheel,gas,stop);
}
#endif
