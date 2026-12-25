// Makes the Cube's microphones louder for Google.
//
// Somebody talking across the room is about 100 of 32768 loud there. Google mostly understands
// that, but does not notice when it ends, and then waits for 8 seconds or more.
#pragma once
#include <math.h>
#include <stdint.h>

class Amplifier {
public:
    static constexpr float kPeak = 24000;

    void start(float wanted) { most = gain = wanted; }

    // Turns down at once for sound that would be too loud, and up again within seconds.
    void process(int16_t *sound, int count) {
        for (int i = 0; i < count; i++) {
            float value = fabsf((float) sound[i]);
            if (value * gain > kPeak) gain = kPeak / value;
            else if (gain < most) gain *= 1.00003f;
            sound[i] = (int16_t) lrintf(sound[i] * gain);
        }
    }

private:
    float most = 1;
    float gain = 1;
};
