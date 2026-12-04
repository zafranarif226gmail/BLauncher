#ifndef BLAUNCHER_FPS_COUNTER_H
#define BLAUNCHER_FPS_COUNTER_H
#include <stdint.h>
#include <limits.h>

#define BL_FPS_SECOND_NS INT64_C(1000000000)
#define BL_FPS_UNAVAILABLE (-1)

/* Successful presentation submissions per real sampling interval, not a cap,
 * display refresh rate, swap attempt, Java tick or physical scanout measurement.
 * Callers serialize all access. Reads, not incoming frames, close the window:
 * a stalled renderer therefore produces zero instead of retaining old FPS. */
typedef struct {
    int initialized;
    int source_available;
    int64_t sample_ns;
    int64_t last_event_ns;
    uint64_t frames;
    int measured;
} BLauncherFpsCounter;

static inline void bl_fps_reset(BLauncherFpsCounter *counter, int64_t now_ns) {
    *counter = (BLauncherFpsCounter){
        .initialized = now_ns >= 0, .sample_ns = now_ns,
        .last_event_ns = now_ns, .measured = BL_FPS_UNAVAILABLE
    };
}

/* A verified presentation API was called; failed submissions do not add frames. */
static inline void bl_fps_present(BLauncherFpsCounter *counter, int64_t now_ns, int success) {
    if (now_ns < 0) { bl_fps_reset(counter, now_ns); return; }
    if (!counter->initialized || now_ns < counter->last_event_ns)
        bl_fps_reset(counter, now_ns);
    counter->source_available = 1;
    counter->last_event_ns = now_ns;
    if (success) {
        if (counter->frames == UINT64_MAX) { bl_fps_reset(counter, now_ns); return; }
        counter->frames++;
    }
}

static inline int bl_fps_read(BLauncherFpsCounter *counter, int64_t now_ns) {
    if (now_ns < 0 || !counter->initialized || now_ns < counter->last_event_ns) {
        bl_fps_reset(counter, now_ns);
        return BL_FPS_UNAVAILABLE;
    }
    counter->last_event_ns = now_ns;
    int64_t elapsed = now_ns - counter->sample_ns;
    if (elapsed >= BL_FPS_SECOND_NS) {
        double rate = (double)counter->frames * (double)BL_FPS_SECOND_NS / (double)elapsed;
        counter->measured = !counter->source_available || rate > (double)INT_MAX - 0.5
            ? BL_FPS_UNAVAILABLE : (int)(rate + 0.5);
        counter->frames = 0;
        counter->sample_ns = now_ns;
    }
    return counter->measured;
}
#endif
