package io.github.daivietpda.hwmonitor;

/** Tells once of a change, and only when it lasts: HDMI goes through other modes on its way. */
final class Settled {
    private String told;
    private String seen;

    boolean changed(String now) {
        boolean lasts = now.equals(seen);
        seen = now;
        if (told == null) told = now;  // where it starts is nothing to tell of
        if (!lasts || now.equals(told)) return false;
        told = now;
        return true;
    }
}
