// Starts KeyboardVoice of the Voice Search app inside the Fire TV keyboard, which lets the
// keyboard take dictation. All it does is in that class, so an update of the app updates it too.
#pragma once
#include <android/log.h>
#include <jni.h>
#include <pthread.h>
#include <unistd.h>

namespace keyboard {

static constexpr char kPackage[] = "com.amazon.tv.ime";

// The app that this process runs, or null while it is not there yet.
static jobject application(JNIEnv *env) {
    jclass thread = env->FindClass("android/app/ActivityThread");
    if (!thread) return nullptr;
    jmethodID current = env->GetStaticMethodID(thread, "currentApplication", "()Landroid/app/Application;");
    return current ? env->CallStaticObjectMethod(thread, current) : nullptr;
}

// KeyboardVoice.start(app), from the app's APK. It returns when the class has nothing to do any more.
static void run(JNIEnv *env, jobject app) {
    jclass context = env->FindClass("android/content/Context");
    jclass packages = env->FindClass("android/content/pm/PackageManager");
    jclass info = env->FindClass("android/content/pm/ApplicationInfo");
    jclass path_loader = env->FindClass("dalvik/system/PathClassLoader");
    jclass loader = env->FindClass("java/lang/ClassLoader");
    if (env->ExceptionCheck()) return;
    jmethodID get_packages = env->GetMethodID(context, "getPackageManager", "()Landroid/content/pm/PackageManager;");
    jmethodID get_loader = env->GetMethodID(context, "getClassLoader", "()Ljava/lang/ClassLoader;");
    jmethodID get_info = env->GetMethodID(packages, "getApplicationInfo",
            "(Ljava/lang/String;I)Landroid/content/pm/ApplicationInfo;");
    jfieldID source = env->GetFieldID(info, "sourceDir", "Ljava/lang/String;");
    jmethodID create = env->GetMethodID(path_loader, "<init>", "(Ljava/lang/String;Ljava/lang/ClassLoader;)V");
    jmethodID load = env->GetMethodID(loader, "loadClass", "(Ljava/lang/String;)Ljava/lang/Class;");
    if (env->ExceptionCheck()) return;

    jobject manager = env->CallObjectMethod(app, get_packages);
    if (env->ExceptionCheck()) return;
    jobject found = env->CallObjectMethod(manager, get_info, env->NewStringUTF("io.github.daivietpda.voicesearch"), 0);
    if (env->ExceptionCheck()) return;
    jobject parent = env->CallObjectMethod(app, get_loader);
    if (env->ExceptionCheck()) return;
    jobject ours = env->NewObject(path_loader, create, env->GetObjectField(found, source), parent);
    if (env->ExceptionCheck()) return;
    auto voice = (jclass) env->CallObjectMethod(ours, load,
            env->NewStringUTF("io.github.daivietpda.voicesearch.KeyboardVoice"));
    if (env->ExceptionCheck()) return;
    jmethodID start = env->GetStaticMethodID(voice, "start", "(Landroid/content/Context;)V");
    if (env->ExceptionCheck()) return;
    env->CallStaticVoidMethod(voice, start, app);
}

static void *thread(void *arg) {
    auto *vm = (JavaVM *) arg;
    JNIEnv *env = nullptr;
    usleep(200000);  // the process has only just been made: let Android finish that first
    JavaVMAttachArgs args = {JNI_VERSION_1_6, "KeyboardVoice", nullptr};
    if (vm->AttachCurrentThread(&env, &args) != JNI_OK) return nullptr;
    jobject app = nullptr;
    for (int i = 0; i < 600 && !app && !env->ExceptionCheck(); i++) {
        usleep(100000);
        app = application(env);
    }
    if (app) run(env, app);
    if (env->ExceptionCheck()) {
        env->ExceptionDescribe();
        env->ExceptionClear();
    }
    __android_log_write(ANDROID_LOG_INFO, "Cube3GoogleVoice", "the keyboard's helper has ended");
    vm->DetachCurrentThread();
    return nullptr;
}

// False when this library is not needed in the process after all.
static bool start(JNIEnv *env) {
    JavaVM *vm = nullptr;
    pthread_t t;
    if (env->GetJavaVM(&vm) != JNI_OK || pthread_create(&t, nullptr, thread, vm)) return false;
    pthread_detach(t);
    return true;
}

}  // namespace keyboard
