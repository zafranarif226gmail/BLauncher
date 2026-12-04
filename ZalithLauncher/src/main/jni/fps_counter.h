#ifndef BLAUNCHER_FPS_COUNTER_H
#define BLAUNCHER_FPS_COUNTER_H
#include <stdint.h>
#include <limits.h>

/* Input is CLOCK_MONOTONIC nanoseconds, never a requested cap or wall clock. */
typedef struct {
    int initialized;
    int64_t sample_ns;
    int64_t last_frame_ns;
    uint64_t frames;
    int measured;
} BLauncherFpsCounter;

static inline void bl_fps_frame(BLauncherFpsCounter *counter, int64_t now_ns) {
    if (!counter->initialized || now_ns < counter->sample_ns) {
        *counter = (BLauncherFpsCounter){.initialized = 1, .sample_ns = now_ns, .last_frame_ns = now_ns};
        return;
    }
    counter->last_frame_ns = now_ns;
    counter->frames++;
    int64_t elapsed = now_ns - counter->sample_ns;
    if (elapsed >= INT64_C(1000000000)) {
        double rate = (double)counter->frames * 1000000000.0 / (double)elapsed;
        counter->measured = rate >= INT_MAX ? INT_MAX : (int)(rate + 0.5);
        counter->frames = 0;
        counter->sample_ns = now_ns;
    }
}

static inline int bl_fps_read(const BLauncherFpsCounter *counter, int64_t now_ns) {
    if (!counter->initialized || now_ns < counter->last_frame_ns ||
        now_ns - counter->last_frame_ns >= INT64_C(2000000000)) return 0;
    return counter->measured;
}
#endif
