// Cube 3 Google Voice: opens Google Voice Search while the remote's Alexa button
// goes down, because the remote only sends its microphone while it is held.
//
// Fire OS keeps handling the key (it wakes the TV), but with
// debug.ignore.search_intent set it no longer calls Alexa. That property lasts
// until reboot, so without this program the button is the Alexa button again.
//
// While the Fire TV keyboard is open, the button is for dictation instead of Google, and while
// an app listens it is for that app.
//
// "voicekey open" only opens Google Voice Search, for "OK Google" (see settings.sh).
#include <android/log.h>
#include <dirent.h>
#include <errno.h>
#include <fcntl.h>
#include <linux/input.h>
#include <poll.h>
#include <signal.h>
#include <stddef.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/inotify.h>
#include <sys/ioctl.h>
#include <sys/socket.h>
#include <sys/system_properties.h>
#include <sys/time.h>
#include <sys/un.h>
#include <time.h>
#include <unistd.h>

#define LOG(...) __android_log_print(ANDROID_LOG_INFO, "Cube3GoogleVoice", __VA_ARGS__)

static constexpr int kAlexaScan = 217;
static constexpr int kTapMs = 500;  // shorter presses use the Cube's own microphones
static constexpr int kMaxDevices = 32;

struct Device { int fd; char name[32]; };
static Device devices[kMaxDevices];
static int device_count = 0;
static long long down_at = 0;

static long long now_ms() {
    timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    return t.tv_sec * 1000LL + t.tv_nsec / 1000000;
}

// Read by the Zygisk half to choose the microphone: d = down, h = held, t = tap, the time now
// and that of the press.
static void publish(char state, long long press) {
    char v[64];
    snprintf(v, sizeof(v), "%c%lld:%lld", state, now_ms(), press);
    __system_property_set("debug.cube3gv.key", v);
}

// IDreamManager.isDreaming() is call 7 and awaken() is call 2.
static bool screensaver_on() {
    FILE *f = popen("/system/bin/service call dreams 7", "re");
    if (!f) return false;
    unsigned error = 1, on = 0;
    bool parsed = fscanf(f, "Result: Parcel(%x %x", &error, &on) == 2;
    pclose(f);
    return parsed && !error && on;
}

[[noreturn]] static void open_google() {
    signal(SIGCHLD, SIG_DFL);
    // Android pauses apps behind the screensaver, and a pause makes Katniss stop
    // listening. So end the screensaver first; it is gone about 130 ms later.
    if (screensaver_on()) {
        system("/system/bin/service call dreams 2 >/dev/null");
        usleep(400000);
    }
    execl("/system/bin/cmd", "cmd", "activity", "start", "-a", "android.speech.action.WEB_SEARCH", "-n",
          "com.google.android.katniss/.search.SearchActivity", (char *) nullptr);
    _exit(127);
}

// Both are served by the Zygisk half: KeyboardVoice in the Fire TV keyboard, and app_ear.h in
// Google Voice Search, which knows whether an app listens.
static constexpr char kKeyboard[] = "cube3_google_voice_keyboard";
static constexpr char kApp[] = "cube3_google_voice_app";

// 'd' is down and 'u' is up. True when the button is theirs, so that Google is not to open.
static bool tell(const char *name, char what) {
    int fd = socket(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC, 0);
    if (fd < 0) return false;
    timeval wait = {0, 600000};
    setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, &wait, sizeof(wait));
    setsockopt(fd, SOL_SOCKET, SO_SNDTIMEO, &wait, sizeof(wait));
    sockaddr_un to = {};
    to.sun_family = AF_UNIX;
    size_t length = strlen(name);
    memcpy(to.sun_path + 1, name, length);  // an abstract name starts with a 0
    char answer = 0;
    if (!connect(fd, (sockaddr *) &to, offsetof(sockaddr_un, sun_path) + 1 + length) &&
        send(fd, &what, 1, MSG_NOSIGNAL) == 1 && what == 'd' && recv(fd, &answer, 1, 0) != 1) answer = 0;
    close(fd);
    return answer == 'y';
}

// A tap listens through the Cube, which hears nothing while its microphones are switched off.
[[noreturn]] static void explain_mute() {
    signal(SIGCHLD, SIG_DFL);
    execl("/system/bin/sh", "sh", "-c",
          "[ \"$(cmd settings get global privacy_status)\" = 1 ] && content call --user 0 "
          "--uri content://io.github.daivietpda.voicesearch --method muted >/dev/null", (char *) nullptr);
    _exit(127);
}

static void on_key(int value) {
    if (value == 1) {
        down_at = now_ms();
        publish('d', down_at);
        if (!fork()) {
            if (tell(kKeyboard, 'd') || tell(kApp, 'd')) _exit(0);
            open_google();
        }
    } else if (value == 0 && down_at) {
        long long held = now_ms() - down_at;
        publish(held < kTapMs ? 't' : 'h', down_at);
        down_at = 0;
        LOG("voice button held %lld ms", held);
        if (!fork()) {
            if (held < kTapMs) explain_mute();
            tell(kKeyboard, 'u');
            _exit(0);
        }
    }
}

// Other keyboards use the same scancode for Search: ask the layout Android uses.
static bool has_alexa_button(int fd) {
    unsigned char bits[KEY_MAX / 8 + 1] = {};
    input_id id;
    if (ioctl(fd, EVIOCGBIT(EV_KEY, sizeof(bits)), bits) < 0 || ioctl(fd, EVIOCGID, &id) < 0) return false;
    if (!(bits[kAlexaScan / 8] & (1 << (kAlexaScan % 8)))) return false;
    char path[2][128];
    snprintf(path[0], sizeof(path[0]), "/system/usr/keylayout/Vendor_%04x_Product_%04x_Version_%04x.kl",
             id.vendor, id.product, id.version);
    snprintf(path[1], sizeof(path[1]), "/system/usr/keylayout/Vendor_%04x_Product_%04x.kl", id.vendor, id.product);
    for (auto &p : path) {
        FILE *f = fopen(p, "re");
        if (!f) continue;
        char line[256], label[64];
        int scan;
        bool found = false;
        while (!found && fgets(line, sizeof(line), f))
            found = sscanf(line, "key %d %63s", &scan, label) == 2 && scan == kAlexaScan && !strcmp(label, "ALEXA");
        fclose(f);
        return found;
    }
    return false;
}

static void add_device(const char *name) {
    if (strncmp(name, "event", 5) || device_count == kMaxDevices) return;
    for (int i = 0; i < device_count; i++)
        if (!strcmp(devices[i].name, name)) return;
    char path[64];
    snprintf(path, sizeof(path), "/dev/input/%s", name);
    int fd = open(path, O_RDONLY | O_NONBLOCK | O_CLOEXEC);
    if (fd < 0) return;
    if (!has_alexa_button(fd)) {
        close(fd);
        return;
    }
    Device &d = devices[device_count++];
    d.fd = fd;
    strlcpy(d.name, name, sizeof(d.name));
    LOG("watching the voice button on %s", path);
    // A sleeping remote reconnects because of the press: it may be down already.
    unsigned char keys[KEY_MAX / 8 + 1] = {};
    if (ioctl(fd, EVIOCGKEY(sizeof(keys)), keys) >= 0 && (keys[kAlexaScan / 8] & (1 << (kAlexaScan % 8)))) on_key(1);
}

static void remove_device(int i) {
    LOG("%s is gone", devices[i].name);
    close(devices[i].fd);
    devices[i] = devices[--device_count];
    on_key(0);
}

// Fire OS loads its security policy again just after booting, and refuses the property in that
// moment. Without it the button would call Alexa until the next restart.
static bool button_is_ours() {
    char value[PROP_VALUE_MAX] = "";
    __system_property_set("debug.ignore.search_intent", "true");
    __system_property_get("debug.ignore.search_intent", value);
    if (strcmp(value, "true")) {
        LOG("Could not take the button from Alexa, trying again");
        return false;
    }
    LOG("Alexa button now opens Google Voice Search");
    return true;
}

int main(int argc, char **argv) {
    if (argc > 1) {
        if (!strcmp(argv[1], "open")) open_google();
        return 2;
    }
    signal(SIGCHLD, SIG_IGN);  // no zombies
    int watch = inotify_init1(IN_NONBLOCK | IN_CLOEXEC);
    if (watch < 0 || inotify_add_watch(watch, "/dev/input", IN_CREATE) < 0) return 1;
    if (DIR *dir = opendir("/dev/input")) {
        while (dirent *e = readdir(dir)) add_device(e->d_name);
        closedir(dir);
    }
    bool ours = button_is_ours();
    for (;;) {
        pollfd p[kMaxDevices + 1];
        int n = device_count;
        for (int i = 0; i < n; i++) p[i] = {devices[i].fd, POLLIN, 0};
        p[n] = {watch, POLLIN, 0};
        if (poll(p, n + 1, ours ? -1 : 500) < 0) {
            if (errno == EINTR) continue;
            return 1;
        }
        if (!ours) ours = button_is_ours();
        // Backwards, since removing a device moves the last one into its place.
        for (int i = n - 1; i >= 0; i--) {
            if (!p[i].revents) continue;
            input_event ev[32];
            ssize_t got = read(p[i].fd, ev, sizeof(ev));
            if (got < 0 && (errno == EAGAIN || errno == EINTR)) continue;
            if (got <= 0) {
                remove_device(i);
                continue;
            }
            for (size_t k = 0; k < got / sizeof(input_event); k++)
                if (ev[k].type == EV_KEY && ev[k].code == kAlexaScan) on_key(ev[k].value);
        }
        if (p[n].revents) {
            alignas(inotify_event) char buf[4096];
            ssize_t got = read(watch, buf, sizeof(buf));
            for (ssize_t at = 0; at < got;) {
                auto *e = (inotify_event *) (buf + at);
                if (e->len) add_device(e->name);
                at += sizeof(inotify_event) + e->len;
            }
        }
    }
}
