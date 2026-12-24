// Cube 3 Google Voice: routes Katniss' microphone capture on Fire TV Cube 3.
//
// Fire OS picks the capture device from the audio source: MIC and
// VOICE_RECOGNITION go to the Bluetooth remote, which only sends audio while
// its voice button is held. An explicit preferred device wins over that rule,
// so we set one right before Katniss starts recording, unless the button is held:
// then Katniss listens to the remote, and gets silence once the button is released,
// because the remote simply stops sending and Google waits for silence to finish.
#include <android/log.h>
#include <fcntl.h>
#include <jni.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <sys/system_properties.h>
#include <time.h>
#include <unistd.h>

#include "zygisk.hpp"

#define LOG(...) __android_log_print(ANDROID_LOG_INFO, "Cube3GoogleVoice", __VA_ARGS__)

static constexpr char kPackage[] = "com.google.android.katniss";
static constexpr jint kGetDevicesInputs = 1;  // AudioManager.GET_DEVICES_INPUTS
static constexpr jint kTypeBuiltinMic = 15;   // AudioDeviceInfo.TYPE_BUILTIN_MIC
static constexpr jlong kOpenSoundBytes = 12722;  // res/raw/voice_open.wav, no other sound has this size

static constexpr long long kHeldMs = 3000;  // a finished press still counts this long
static constexpr long long kGapMs = 300;    // no sound from the remote for this long: released

using NativeStart = jint (*)(JNIEnv *, jobject, jint, jint);
using NativeRead = jint (*)(JNIEnv *, jobject, jbyteArray, jint, jint, jboolean);
using NativeLoad = jint (*)(JNIEnv *, jobject, jobject, jlong, jlong, jint);
static NativeStart orig_start = nullptr;
static NativeRead orig_read = nullptr;
static NativeLoad orig_load = nullptr;
static int silence_fd = -1;  // silence.wav, while the opening sound is off
static bool remote_allowed = false;
static volatile bool from_remote = false;
static volatile jint sample_rate = 16000;
static volatile long long last_sound = 0;
static volatile long long remote_bytes = 0;

static long long now_ms() {
    timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    return t.tv_sec * 1000LL + t.tv_nsec / 1000000;
}

// voicekey publishes d<time> while the button is down, h<time> after a real hold
// and t<time> after a tap.
static bool button_held() {
    char v[PROP_VALUE_MAX] = {};
    if (__system_property_get("debug.cube3gv.key", v) < 2) return false;
    return v[0] == 'd' || (v[0] == 'h' && now_ms() - atoll(v + 1) < kHeldMs);
}

static bool failed(JNIEnv *env, const char *what) {
    if (!env->ExceptionCheck()) return false;
    env->ExceptionDescribe();
    env->ExceptionClear();
    LOG("%s failed", what);
    return true;
}

static jobject find_builtin_mic(JNIEnv *env) {
    jclass am = env->FindClass("android/media/AudioManager");
    if (failed(env, "find AudioManager")) return nullptr;
    jmethodID get = env->GetStaticMethodID(am, "getDevicesStatic", "(I)[Landroid/media/AudioDeviceInfo;");
    if (failed(env, "getDevicesStatic lookup")) return nullptr;
    auto list = (jobjectArray) env->CallStaticObjectMethod(am, get, kGetDevicesInputs);
    if (failed(env, "getDevicesStatic") || !list) return nullptr;
    jclass info = env->FindClass("android/media/AudioDeviceInfo");
    jmethodID type = env->GetMethodID(info, "getType", "()I");
    if (failed(env, "getType lookup")) return nullptr;
    for (jsize i = 0, n = env->GetArrayLength(list); i < n; i++) {
        jobject d = env->GetObjectArrayElement(list, i);
        if (env->CallIntMethod(d, type) == kTypeBuiltinMic && !failed(env, "getType")) return d;
        env->DeleteLocalRef(d);
    }
    return nullptr;
}

static void prefer_builtin_mic(JNIEnv *env, jobject record) {
    jobject mic = find_builtin_mic(env);
    if (!mic) {
        LOG("no built-in microphone found, keeping the default route");
        return;
    }
    jclass cls = env->FindClass("android/media/AudioRecord");
    jmethodID set = env->GetMethodID(cls, "setPreferredDevice", "(Landroid/media/AudioDeviceInfo;)Z");
    if (failed(env, "setPreferredDevice lookup")) return;
    jboolean ok = env->CallBooleanMethod(record, set, mic);
    if (!failed(env, "setPreferredDevice")) LOG("capture routed to the Cube microphones: %d", ok);
}

static void use_remote_mic(JNIEnv *env, jobject record) {
    jmethodID rate = env->GetMethodID(env->GetObjectClass(record), "getSampleRate", "()I");
    if (failed(env, "getSampleRate lookup")) return;
    jint hz = env->CallIntMethod(record, rate);
    if (failed(env, "getSampleRate") || hz <= 0) return;
    sample_rate = hz;
    remote_bytes = 0;
    last_sound = now_ms();
    from_remote = true;
    LOG("listening to the remote's microphone at %d Hz", hz);
}

// Katniss reads 16-bit mono.
static jint hooked_read(JNIEnv *env, jobject self, jbyteArray out, jint offset, jint size, jboolean blocking) {
    if (!from_remote || !blocking) return orig_read(env, self, out, offset, size, blocking);
    jint got = 0;
    while (got < size) {
        jint n = orig_read(env, self, out, offset + got, size - got, JNI_FALSE);
        if (n < 0) return got ? got : n;
        if (n > 0) {
            got += n;
            remote_bytes = remote_bytes + n;
            last_sound = now_ms();
            continue;
        }
        if (now_ms() - last_sound <= kGapMs) {
            usleep(10000);
            continue;
        }
        if (remote_bytes) {
            LOG("the remote sent %lld ms of sound", remote_bytes * 500 / sample_rate);
            remote_bytes = 0;
        }
        static const jbyte silence[1024] = {};
        usleep((size - got) * 500000LL / sample_rate);
        while (got < size) {
            jint part = size - got < (jint) sizeof(silence) ? size - got : (jint) sizeof(silence);
            env->SetByteArrayRegion(out, offset + got, part, silence);
            if (env->ExceptionCheck()) return got;
            got += part;
        }
    }
    return got;
}

static jint hooked_start(JNIEnv *env, jobject self, jint sync_event, jint session) {
    env->PushLocalFrame(32);
    from_remote = false;
    if (remote_allowed && button_held()) use_remote_mic(env, self);
    if (!from_remote) prefer_builtin_mic(env, self);
    env->PopLocalFrame(nullptr);
    return orig_start(env, self, sync_event, session);
}

// Loads silence.wav in place of the opening sound, so Katniss carries on as usual.
static jint hooked_load(JNIEnv *env, jobject self, jobject fd, jlong offset, jlong length, jint priority) {
    struct stat st;
    if (length == kOpenSoundBytes && !fstat(silence_fd, &st)) {
        jclass cls = env->FindClass("java/io/FileDescriptor");
        jobject silence = env->NewObject(cls, env->GetMethodID(cls, "<init>", "()V"));
        jfieldID descriptor = env->GetFieldID(cls, "descriptor", "I");
        if (!failed(env, "FileDescriptor")) {
            env->SetIntField(silence, descriptor, silence_fd);
            jint id = orig_load(env, self, silence, 0, st.st_size, priority);
            LOG("opening sound replaced by silence: %s", id ? "ok" : "FAILED");
            return id;
        }
    }
    return orig_load(env, self, fd, offset, length, priority);
}

class GoogleVoice : public zygisk::ModuleBase {
public:
    void onLoad(zygisk::Api *a, JNIEnv *e) override { api = a; env = e; }

    void preAppSpecialize(zygisk::AppSpecializeArgs *args) override {
        const char *name = args->nice_name ? env->GetStringUTFChars(args->nice_name, nullptr) : nullptr;
        if (name) {
            // The app also runs :hotword, :interactor and :session processes.
            size_t n = sizeof(kPackage) - 1;
            target = !strncmp(name, kPackage, n) && (name[n] == '\0' || name[n] == ':');
            main_process = target && name[n] == '\0';
            env->ReleaseStringUTFChars(args->nice_name, name);
        }
        // mic.conf: "remote" (default) listens to the remote while its button is held
        // and to the Cube otherwise, "cube" always listens to the Cube.
        if (main_process) remote_allowed = !conf_is("mic.conf", "cube");
        // sound.conf: "off" silences the sound Katniss makes when it opens.
        if (target && conf_is("sound.conf", "off")) {
            silence_fd = open_file("silence.wav");
            if (silence_fd >= 0) api->exemptFd(silence_fd);
        }
        if (!target) api->setOption(zygisk::Option::DLCLOSE_MODULE_LIBRARY);
    }

    void postAppSpecialize(const zygisk::AppSpecializeArgs *) override {
        if (!target) return;
        JNINativeMethod m[] = {{"native_start", "(II)I", (void *) hooked_start},
                               {"native_read_in_byte_array", "([BIIZ)I", (void *) hooked_read}};
        api->hookJniNativeMethods(env, "android/media/AudioRecord", m, 2);
        orig_start = (NativeStart) m[0].fnPtr;
        orig_read = (NativeRead) m[1].fnPtr;
        // Without the read hook the remote would leave Google waiting for silence.
        if (!orig_read) remote_allowed = false;
        LOG("AudioRecord hooks: start %s, read %s", orig_start ? "ok" : "FAILED", orig_read ? "ok" : "FAILED");
        if (silence_fd >= 0) hook_sounds();
        if (!orig_start && !orig_read && !orig_load) api->setOption(zygisk::Option::DLCLOSE_MODULE_LIBRARY);
    }

private:
    void hook_sounds() {
        // Looking up a method initialises SoundPool, which registers the functions to hook.
        static constexpr char kLoad[] = "(Ljava/io/FileDescriptor;JJI)I";
        jclass pool = env->FindClass("android/media/SoundPool");
        if (failed(env, "find SoundPool")) return;
        env->GetMethodID(pool, "_load", kLoad);
        if (failed(env, "SoundPool._load lookup")) return;
        JNINativeMethod m[] = {{"_load", kLoad, (void *) hooked_load}};
        api->hookJniNativeMethods(env, "android/media/SoundPool", m, 1);
        orig_load = (NativeLoad) m[0].fnPtr;
        if (!orig_load) LOG("SoundPool hook FAILED");
    }

    // Opens a file in the module folder.
    int open_file(const char *file) {
        int dir = api->getModuleDir();
        if (dir < 0) return -1;
        int fd = openat(dir, file, O_RDONLY | O_CLOEXEC);
        close(dir);
        return fd;
    }

    // Whether a settings file in the module folder starts with this value.
    bool conf_is(const char *file, const char *value) {
        int fd = open_file(file);
        if (fd < 0) return false;
        char buf[16] = {};
        ssize_t n = read(fd, buf, sizeof(buf) - 1);
        close(fd);
        return n > 0 && !strncmp(buf, value, strlen(value));
    }

    zygisk::Api *api = nullptr;
    JNIEnv *env = nullptr;
    bool target = false;
    bool main_process = false;
};

REGISTER_ZYGISK_MODULE(GoogleVoice)
