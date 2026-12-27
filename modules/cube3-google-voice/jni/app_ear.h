// Inside Google Voice Search: lets the button serve an app that listens. Such an app, as Nuvio
// after its voice button was chosen, uses the recognition service of Google Voice Search. When
// the button goes down meanwhile, voicekey asks here first, and Google does not open over the app.
#pragma once
#include <android/log.h>
#include <errno.h>
#include <jni.h>
#include <pthread.h>
#include <stddef.h>
#include <string.h>
#include <sys/socket.h>
#include <sys/time.h>
#include <sys/un.h>
#include <unistd.h>

namespace app_ear {

static constexpr char kSocket[] = "cube3_google_voice_app";  // as in voicekey.cpp

// Moves the recording to the remote; false when nothing records.
using Take = bool (*)();
static Take take = nullptr;
static JavaVM *vm = nullptr;

// Whether one of this process' recognition services works for an app: Android keeps the app's
// callback in the service from the start until the text, an error or a cancel.
static bool app_listens(JNIEnv *env) {
    jclass thread = env->FindClass("android/app/ActivityThread");
    jclass map = env->ExceptionCheck() ? nullptr : env->FindClass("android/util/ArrayMap");
    jclass recognition = env->ExceptionCheck() ? nullptr : env->FindClass("android/speech/RecognitionService");
    if (env->ExceptionCheck()) return false;
    jmethodID current = env->GetStaticMethodID(thread, "currentActivityThread", "()Landroid/app/ActivityThread;");
    if (env->ExceptionCheck()) return false;
    jfieldID services = env->GetFieldID(thread, "mServices", "Landroid/util/ArrayMap;");
    if (env->ExceptionCheck()) return false;
    jfieldID callback = env->GetFieldID(recognition, "mCurrentCallback",
            "Landroid/speech/RecognitionService$Callback;");
    if (env->ExceptionCheck()) return false;
    jmethodID size = env->GetMethodID(map, "size", "()I");
    jmethodID value = env->ExceptionCheck() ? nullptr : env->GetMethodID(map, "valueAt", "(I)Ljava/lang/Object;");
    if (env->ExceptionCheck()) return false;

    jobject process = env->CallStaticObjectMethod(thread, current);
    if (env->ExceptionCheck() || !process) return false;
    jobject all = env->GetObjectField(process, services);
    if (!all) return false;
    for (jint i = 0, n = env->CallIntMethod(all, size); i < n && !env->ExceptionCheck(); i++) {
        jobject service = env->CallObjectMethod(all, value, i);
        if (env->ExceptionCheck() || !service) return false;  // the services have just changed
        if (env->IsInstanceOf(service, recognition) && env->GetObjectField(service, callback)) return true;
    }
    return false;
}

static bool answer(JNIEnv *env) {
    if (env->PushLocalFrame(64)) return false;
    bool listens = app_listens(env);
    if (env->ExceptionCheck()) {
        env->ExceptionDescribe();
        env->ExceptionClear();
        listens = false;
    }
    env->PopLocalFrame(nullptr);
    return listens && take();
}

static int open_socket() {
    int fd = socket(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC, 0);
    sockaddr_un name = {};
    name.sun_family = AF_UNIX;
    memcpy(name.sun_path + 1, kSocket, sizeof(kSocket) - 1);  // an abstract name starts with a 0
    socklen_t length = offsetof(sockaddr_un, sun_path) + sizeof(kSocket);
    // The last process of the app may still have it for a moment.
    for (int i = 0; i < 50 && fd >= 0; i++) {
        if (!bind(fd, (sockaddr *) &name, length) && !listen(fd, 4)) return fd;
        usleep(100000);
    }
    if (fd >= 0) close(fd);
    return -1;
}

static void *serve(void *) {
    JNIEnv *env = nullptr;
    JavaVMAttachArgs args = {JNI_VERSION_1_6, "AppEar", nullptr};
    int server = open_socket();
    if (server < 0 || vm->AttachCurrentThreadAsDaemon(&env, &args) != JNI_OK) {
        __android_log_write(ANDROID_LOG_WARN, "Cube3GoogleVoice", "the button cannot serve apps that listen");
        return nullptr;
    }
    for (;;) {
        int caller = accept4(server, nullptr, nullptr, SOCK_CLOEXEC);
        if (caller < 0) {
            if (errno != EINTR) usleep(100000);
            continue;
        }
        ucred who = {};
        socklen_t length = sizeof(who);
        timeval wait = {0, 300000};
        setsockopt(caller, SOL_SOCKET, SO_RCVTIMEO, &wait, sizeof(wait));
        char said = 0;
        if (!getsockopt(caller, SOL_SOCKET, SO_PEERCRED, &who, &length) && who.uid == 0 &&
            recv(caller, &said, 1, 0) == 1 && said == 'd') {
            char reply = answer(env) ? 'y' : 'n';
            send(caller, &reply, 1, MSG_NOSIGNAL);
        }
        close(caller);
    }
}

static void start(JNIEnv *env, Take on_button) {
    pthread_t thread;
    take = on_button;
    if (env->GetJavaVM(&vm) != JNI_OK || pthread_create(&thread, nullptr, serve, nullptr)) return;
    pthread_detach(thread);
}

}  // namespace app_ear
