#include <assert.h>
#include <stdio.h>
#include "../../main/jni/fps_counter.h"

int main(void) {
    const int rates[] = {1, 30, 60, 120, 900};
    const int64_t second = INT64_C(1000000000);
    for (unsigned r = 0; r < sizeof(rates)/sizeof(rates[0]); r++) {
        BLauncherFpsCounter counter = {0};
        bl_fps_frame(&counter, second);
        for (int i = 1; i <= rates[r]; i++)
            bl_fps_frame(&counter, second + (int64_t)i * second / rates[r]);
        assert(bl_fps_read(&counter, 2 * second) == rates[r]);
        assert(bl_fps_read(&counter, 4 * second) == 0); /* paused is not stale FPS */
    }
    BLauncherFpsCounter delayed = {0};
    bl_fps_frame(&delayed, second);
    for (int i = 1; i <= 90; i++) bl_fps_frame(&delayed, second + (int64_t)i * second / 60);
    assert(bl_fps_read(&delayed, second * 5 / 2) == 60);
    BLauncherFpsCounter slow = {0};
    bl_fps_frame(&slow, second);
    for (int i = 1; i <= 30; i++) bl_fps_frame(&slow, second + i * (second / 60));
    bl_fps_frame(&slow, 3 * second); /* late frame must use actual two-second interval */
    assert(bl_fps_read(&slow, 3 * second) == 16);
    bl_fps_frame(&slow, 1); /* reset safely */
    assert(bl_fps_read(&slow, 1) == 0);
    puts("Native measured-FPS tests passed: 1/30/60/120/900 frames per second, delay normalization, pause and reset.");
    return 0;
}
