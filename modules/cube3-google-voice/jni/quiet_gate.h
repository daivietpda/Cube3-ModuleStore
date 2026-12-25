// Tells when the user has finished talking to the Cube's microphones.
//
// Google waits for silence before it answers. The remote sends none after the button is
// released, but the room and the TV go on, and Google may wait for many seconds. So once the
// user has spoken and then been quiet for kHangMs, the sound is replaced by silence, until
// somebody speaks up again.
#pragma once
#include <math.h>
#include <stdint.h>

class QuietGate {
public:
    void start(int hz) {
        *this = QuietGate();
        frame_size = hz / (1000 / kFrameMs);
    }

    // Looks at the sound and silences it in place. Returns whether anything was silenced.
    bool process(int16_t *sound, int count) {
        bool silenced = false;
        for (int i = 0; i < count && frame_size; ) {
            int part = count - i < frame_size - filled ? count - i : frame_size - filled;
            for (int k = i; k < i + part; k++) squares += (double) sound[k] * sound[k];
            filled += part;
            if (filled == frame_size) frame((float) sqrt(squares / frame_size));
            if (closed) {
                for (int k = i; k < i + part; k++) sound[k] = 0;
                silenced = true;
            }
            i += part;
        }
        return silenced;
    }

    bool is_closed() const { return closed; }
    // Whether the user has surely talked and then been quiet for this long.
    bool finished(int ms) const { return closed && spoken >= kSurelySpokenMs && quiet >= ms; }
    int time_ms() const { return time; }
    float voice_level() const { return voice; }
    float room_level() const { return room; }

private:
    static constexpr int kFrameMs = 20;
    static constexpr int kOpeningMs = 500;   // the opening sound, not the user
    static constexpr int kSpokenMs = 240;    // shorter noises are not speech
    static constexpr int kSurelySpokenMs = 400;
    static constexpr int kHangMs = 600;      // a pause between words is shorter
    static constexpr float kLeast = 30;      // quieter than anybody talking to the Cube
    static constexpr float kAboveRoom = 3;
    static constexpr float kOfVoice = 0.35f;  // the TV and other people are quieter than the user

    void frame(float level) {
        filled = 0;
        squares = 0;
        time += kFrameMs;
        // The room: falls at once to the quietest sound, rises slowly (doubles in 3 s).
        smooth += (level - smooth) * 0.3f;
        if (time <= 100 || smooth < room) room = smooth;
        else room *= 1.0046f;
        if (time <= kOpeningMs) return;

        bool loud = level > kLeast && level > kAboveRoom * room && level > kOfVoice * voice;
        if (loud) {
            // The voice: the level of its louder parts, forgotten slowly (half in 7 s).
            voice += (level - voice) * (level > voice ? 0.3f : 0.0f);
            spoken += kFrameMs;
            quiet = 0;
            closed = false;
        } else {
            quiet += kFrameMs;
            if (quiet >= kHangMs) {
                if (spoken >= kSpokenMs) closed = true;
                else spoken = 0;
            }
        }
        voice *= 0.998f;
    }

    int frame_size = 0;
    int filled = 0;
    double squares = 0;
    int time = 0;
    float smooth = 0;
    float room = 0;
    float voice = 0;
    int spoken = 0;
    int quiet = 0;
    bool closed = false;
};
