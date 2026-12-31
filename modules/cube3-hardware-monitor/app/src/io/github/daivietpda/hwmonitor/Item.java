package io.github.daivietpda.hwmonitor;

/** What the window can show, as bits. */
final class Item {
    static final int NETWORK = 1, IP = 1 << 1, MAC = 1 << 2, TEMPERATURE = 1 << 3, FREQUENCY = 1 << 4, LOAD = 1 << 5,
            RAM = 1 << 6, DISPLAY = 1 << 7, COLOR = 1 << 8, AUDIO = 1 << 9, UPTIME = 1 << 10, ROOT = 1 << 11,
            DOLBY = 1 << 12, APP = 1 << 13, VIDEO = 1 << 14, DROPPED = 1 << 15,
            WIFI = 1 << 16, HDCP = 1 << 17, INPUT = 1 << 18, DELAY = 1 << 19;
    static final int ALL = (1 << 20) - 1;
    static final int HDMI = DISPLAY | COLOR | AUDIO;
    static final int AT_FIRST = NETWORK | WIFI | TEMPERATURE | FREQUENCY | LOAD | RAM | APP | HDMI | VIDEO | DROPPED
            | DOLBY | INPUT | DELAY;
    /** Those there were before the settings kept which ones there are. */
    static final int OLD = (1 << 12) - 1;

    private Item() {
    }
}
