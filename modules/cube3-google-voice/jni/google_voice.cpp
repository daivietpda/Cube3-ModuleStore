// Cube 3 Google Voice: routes Katniss' microphone capture on Fire TV Cube 3.
//
// Fire OS picks the capture device from the audio source: MIC and
// VOICE_RECOGNITION go to the Bluetooth remote, which only sends audio while
// its voice button is held. An explicit preferred device wins over that rule,
// so we set one right before Katniss starts recording, unless the button is down:
// then Katniss listens to the remote, and gets silence once the button is released,
// because the remote simply stops sending and Google waits for silence to finish.
// When the release shows that it was only a tap, the running recording moves to the
// Cube's microphones: Katniss often starts recording before a tap is over. The other way round,
// a recording for an app moves to the remote when the button goes down, see app_ear.h.
//
// The Cube's microphones are made louder, and QuietGate gives Google the same silence once
// the user has finished, because the room and the TV never fall silent. If Google still
// waits, the sound ends as if Katniss had stopped the recording. The Voice Search app is told
// while Katniss records, so that it does not listen for "OK Google" meanwhile.
//
// In the Fire TV keyboard this library only starts a class of the Voice Search app, see keyboard.h.
#include <android/log.h>
#include <fcntl.h>
#include <jni.h>
#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <sys/system_properties.h>
#include <time.h>
#include <unistd.h>

#include "amplifier.h"
#include "app_ear.h"
#include "keyboard.h"
#include "quiet_gate.h"
#include "zygisk.hpp"

#define LOG(...) __android_log_print(ANDROID_LOG_INFO, "Cube3GoogleVoice", __VA_ARGS__)

static constexpr char kPackage[] = "com.google.android.katniss";
static constexpr jint kGetDevicesInputs = 1;  // AudioManager.GET_DEVICES_INPUTS
static constexpr jint kTypeBuiltinMic = 15;   // AudioDeviceInfo.TYPE_BUILTIN_MIC
static constexpr jint kNoMoreSound = -1;      // AudioRecord.ERROR
static constexpr jlong kOpenSoundBytes = 12722;  // res/raw/voice_open.wav, no other sound has this size

static constexpr long long kHeldMs = 3000;  // a finished press still counts this long
// For the Cube's microphones. The properties are for trying other values without a restart.
static constexpr char kGainProperty[] = "debug.cube3gv.gain";
static constexpr char kEndProperty[] = "debug.cube3gv.end";
static constexpr int kGain = 10;
static constexpr int kEndMs = 1200;  // of quiet, if Google has not ended by itself

static constexpr long long kStartingMs = 400;  // voicekey waits for 600
static constexpr long long kReadingMs = 1000;  // without a read for longer, nothing records
static constexpr long long kGapMs = 300;    // no sound from the remote for this long: released

using NativeStart = jint (*)(JNIEnv *, jobject, jint, jint);
using NativeRead = jint (*)(JNIEnv *, jobject, jbyteArray, jint, jint, jboolean);
using NativeStop = void (*)(JNIEnv *, jobject);
using NativeLoad = jint (*)(JNIEnv *, jobject, jobject, jlong, jlong, jint);
static NativeStart orig_start = nullptr;
static NativeRead orig_read = nullptr;
static NativeStop orig_stop = nullptr;
static NativeLoad orig_load = nullptr;
static int silence_fd = -1;  // silence.wav, while the opening sound is off
static bool remote_allowed = false;
static volatile bool from_remote = false;
static volatile jint sample_rate = 16000;
static volatile long long last_sound = 0;
static volatile long long remote_bytes = 0;
static volatile long long pressed_at = 0;
static volatile long long used_press = 0;  // the last press whose sound was recorded
static volatile long long last_read = 0;
static volatile bool to_remote = false;
static pthread_mutex_t tell_lock = PTHREAD_MUTEX_INITIALIZER;
static volatile bool recording_now = false;
static bool told_app = false;
static bool telling = false;
static QuietGate gate;  // these two are only used by the thread that reads
static Amplifier amplifier;
static int end_ms = kEndMs;
static volatile bool ended = false;
static volatile bool new_recording = false;

static long long now_ms() {
    timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    return t.tv_sec * 1000LL + t.tv_nsec / 1000000;
}

// voicekey publishes d while the button is down, h after a real hold and t after a tap, each
// with the time of that and of the press.
struct Button { char state; long long when; long long press; };

static Button button() {
    Button b = {};
    char v[PROP_VALUE_MAX] = {};
    if (__system_property_get("debug.cube3gv.key", v) < 2 ||
        sscanf(v, "%c%lld:%lld", &b.state, &b.when, &b.press) != 3) return {};
    return b;
}

// Whether to listen to the remote. A press that is over counts for one recording only: the next
// one may be for an app, whose own voice button was chosen right after.
static bool button_held() {
    Button b = button();
    pressed_at = b.state == 'd' ? b.when : 0;
    if (b.state != 'd' && (b.state != 'h' || b.press == used_press || now_ms() - b.when >= kHeldMs)) return false;
    used_press = b.press;
    return true;
}

// Whether the press that chose the remote has turned out to be a tap.
static bool was_tap() {
    Button b = button();
    return pressed_at && b.state == 't' && b.when >= pressed_at;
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

// Without a microphone Fire OS chooses, and that is the remote.
static bool prefer(JNIEnv *env, jobject record, jobject mic) {
    jclass cls = env->FindClass("android/media/AudioRecord");
    jmethodID set = env->GetMethodID(cls, "setPreferredDevice", "(Landroid/media/AudioDeviceInfo;)Z");
    if (failed(env, "setPreferredDevice lookup")) return false;
    jboolean ok = env->CallBooleanMethod(record, set, mic);
    return !failed(env, "setPreferredDevice") && ok;
}

static void prefer_builtin_mic(JNIEnv *env, jobject record) {
    jobject mic = find_builtin_mic(env);
    if (!mic) LOG("no built-in microphone found, keeping the default route");
    else LOG("capture routed to the Cube microphones: %d", prefer(env, record, mic));
}

static jint get_sample_rate(JNIEnv *env, jobject record) {
    jmethodID rate = env->GetMethodID(env->GetObjectClass(record), "getSampleRate", "()I");
    if (failed(env, "getSampleRate lookup")) return 0;
    jint hz = env->CallIntMethod(record, rate);
    return failed(env, "getSampleRate") ? 0 : hz;
}

static void use_remote_mic() {
    remote_bytes = 0;
    last_sound = now_ms();
    from_remote = true;
    LOG("listening to the remote's microphone at %d Hz", sample_rate);
}

// Tells the Voice Search app whether Katniss records (WakeWordService.googleListens).
static void call_app(JNIEnv *env, const char *state) {
    jclass thread = env->FindClass("android/app/ActivityThread");
    if (failed(env, "find ActivityThread")) return;
    jmethodID current = env->GetStaticMethodID(thread, "currentApplication", "()Landroid/app/Application;");
    if (failed(env, "currentApplication lookup")) return;
    jobject app = env->CallStaticObjectMethod(thread, current);
    if (failed(env, "currentApplication") || !app) return;
    jclass uri = env->FindClass("android/net/Uri");
    if (failed(env, "find Uri")) return;
    jmethodID parse = env->GetStaticMethodID(uri, "parse", "(Ljava/lang/String;)Landroid/net/Uri;");
    if (failed(env, "Uri.parse lookup")) return;
    jobject where = env->CallStaticObjectMethod(uri, parse, env->NewStringUTF("content://io.github.daivietpda.voicesearch"));
    if (failed(env, "Uri.parse")) return;
    jmethodID get = env->GetMethodID(env->GetObjectClass(app), "getContentResolver", "()Landroid/content/ContentResolver;");
    if (failed(env, "getContentResolver lookup")) return;
    jobject resolver = env->CallObjectMethod(app, get);
    if (failed(env, "getContentResolver") || !resolver) return;
    jmethodID call = env->GetMethodID(env->GetObjectClass(resolver), "call",
            "(Landroid/net/Uri;Ljava/lang/String;Ljava/lang/String;Landroid/os/Bundle;)Landroid/os/Bundle;");
    if (failed(env, "ContentResolver.call lookup")) return;
    env->CallObjectMethod(resolver, call, where, env->NewStringUTF("google"), env->NewStringUTF(state), nullptr);
    failed(env, "telling the Voice Search app");
}

static void *tell_loop(void *arg) {
    auto *vm = (JavaVM *) arg;
    JNIEnv *env = nullptr;
    bool attached = vm->AttachCurrentThread(&env, nullptr) == JNI_OK;
    pthread_mutex_lock(&tell_lock);
    while (attached && told_app != recording_now) {
        bool state = told_app = recording_now;
        pthread_mutex_unlock(&tell_lock);
        if (!env->PushLocalFrame(32)) {
            call_app(env, state ? "on" : "off");
            env->PopLocalFrame(nullptr);
        }
        pthread_mutex_lock(&tell_lock);
    }
    telling = false;
    pthread_mutex_unlock(&tell_lock);
    if (attached) vm->DetachCurrentThread();
    return nullptr;
}

// On its own thread: the app may have to start first, and the sound must not wait for that.
static void tell_app(JNIEnv *env, bool recording) {
    if (!orig_stop || recording_now == recording) return;
    JavaVM *vm = nullptr;
    if (env->GetJavaVM(&vm) != JNI_OK) return;
    pthread_mutex_lock(&tell_lock);
    recording_now = recording;
    if (!telling) {
        pthread_t thread;
        telling = !pthread_create(&thread, nullptr, tell_loop, vm);
        if (telling) pthread_detach(thread);
    }
    pthread_mutex_unlock(&tell_lock);
}

static int number(const char *property, int otherwise) {
    char v[PROP_VALUE_MAX] = {};
    int n = __system_property_get(property, v) > 0 ? atoi(v) : 0;
    return n > 0 ? n : otherwise;
}

// Makes the Cube's microphones louder, and silent after the user has finished.
static void improve(JNIEnv *env, jbyteArray out, jint offset, jint size) {
    static int16_t sound[2048];
    if (new_recording) {
        new_recording = false;
        gate.start(sample_rate);
        amplifier.start(number(kGainProperty, kGain));
        end_ms = number(kEndProperty, kEndMs);
        ended = false;
    }
    bool was_closed = gate.is_closed();
    for (jint done = 0; done + 1 < size; ) {
        jint part = size - done < (jint) sizeof(sound) ? (size - done) & ~1 : (jint) sizeof(sound);
        env->GetByteArrayRegion(out, offset + done, part, (jbyte *) sound);
        if (env->ExceptionCheck()) return;
        gate.process(sound, part / 2);
        amplifier.process(sound, part / 2);
        env->SetByteArrayRegion(out, offset + done, part, (jbyte *) sound);
        done += part;
    }
    if (gate.is_closed() != was_closed)
        LOG("%s after %d ms, voice %.0f, room %.0f", was_closed ? "talking again" : "finished talking",
            gate.time_ms(), gate.voice_level(), gate.room_level());
}

static jint read_cube(JNIEnv *env, jobject self, jbyteArray out, jint offset, jint size, jboolean blocking) {
    jint n = orig_read(env, self, out, offset, size, blocking);
    if (n > 0) improve(env, out, offset, n);
    if (n <= 0 || !gate.finished(end_ms)) return n;
    // Katniss gets the same when it stops a recording itself. It asks Google for the result then.
    if (!ended) LOG("ended after %d ms", gate.time_ms());
    ended = true;
    return kNoMoreSound;
}

// The button went down while an app listens: true when the remote is recorded from now on.
// The recording may only just be starting.
static bool take_remote() {
    for (long long end = now_ms() + kStartingMs; now_ms() < end; usleep(10000)) {
        if (!recording_now || now_ms() - last_read > kReadingMs) continue;
        if (ended) return false;
        if (!from_remote) to_remote = true;
        return true;
    }
    return false;
}

static void move_to_remote(JNIEnv *env, jobject record) {
    to_remote = false;
    if (from_remote || !button_held()) return;
    env->PushLocalFrame(32);
    // Android opens the recording again on the other device, during the next read.
    if (prefer(env, record, nullptr)) use_remote_mic();
    else LOG("could not move to the remote");
    env->PopLocalFrame(nullptr);
}

// Katniss reads 16-bit mono.
static jint hooked_read(JNIEnv *env, jobject self, jbyteArray out, jint offset, jint size, jboolean blocking) {
    last_read = now_ms();
    tell_app(env, true);
    if (to_remote) move_to_remote(env, self);
    if (!from_remote) return read_cube(env, self, out, offset, size, blocking);
    if (!blocking) return orig_read(env, self, out, offset, size, blocking);
    jint got = 0;
    while (got < size) {
        if (was_tap()) {
            // Android opens the recording again on the other device, during the next read.
            LOG("only a tap");
            from_remote = false;
            env->PushLocalFrame(32);
            prefer_builtin_mic(env, self);
            env->PopLocalFrame(nullptr);
            jint n = read_cube(env, self, out, offset + got, size - got, blocking);
            return n < 0 ? (got ? got : n) : got + n;
        }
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
    to_remote = false;
    ended = false;
    sample_rate = get_sample_rate(env, self);
    new_recording = true;
    if (remote_allowed && sample_rate > 0 && button_held()) use_remote_mic();
    if (!from_remote) prefer_builtin_mic(env, self);
    env->PopLocalFrame(nullptr);
    return orig_start(env, self, sync_event, session);
}

static void hooked_stop(JNIEnv *env, jobject self) {
    orig_stop(env, self);
    tell_app(env, false);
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
            in_keyboard = !strcmp(name, keyboard::kPackage);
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
        if (!target && !in_keyboard) api->setOption(zygisk::Option::DLCLOSE_MODULE_LIBRARY);
    }

    void preServerSpecialize(zygisk::ServerSpecializeArgs *) override {
        api->setOption(zygisk::Option::DLCLOSE_MODULE_LIBRARY);
    }

    void postAppSpecialize(const zygisk::AppSpecializeArgs *) override {
        if (in_keyboard && !keyboard::start(env)) api->setOption(zygisk::Option::DLCLOSE_MODULE_LIBRARY);
        if (!target) return;
        JNINativeMethod m[] = {{"native_start", "(II)I", (void *) hooked_start},
                               {"native_read_in_byte_array", "([BIIZ)I", (void *) hooked_read},
                               {"native_stop", "()V", (void *) hooked_stop}};
        api->hookJniNativeMethods(env, "android/media/AudioRecord", m, 3);
        orig_start = (NativeStart) m[0].fnPtr;
        orig_read = (NativeRead) m[1].fnPtr;
        orig_stop = (NativeStop) m[2].fnPtr;
        // Without the read hook the remote would leave Google waiting for silence.
        if (!orig_read) remote_allowed = false;
        // hooked_start and hooked_stop tell when something records.
        if (remote_allowed && orig_start && orig_stop) app_ear::start(env, take_remote);
        LOG("AudioRecord hooks: start %s, read %s, stop %s", orig_start ? "ok" : "FAILED",
            orig_read ? "ok" : "FAILED", orig_stop ? "ok" : "FAILED");
        if (silence_fd >= 0) hook_sounds();
        if (!orig_start && !orig_read && !orig_stop && !orig_load) api->setOption(zygisk::Option::DLCLOSE_MODULE_LIBRARY);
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
    bool in_keyboard = false;
};

REGISTER_ZYGISK_MODULE(GoogleVoice)
