#include <assert.h>
#include <stdio.h>
#include "../../main/jni/fps_counter.h"
#include "../../main/jni/fps_present.h"

int main(void) {
    const int rates[] = {1, 30, 60, 90, 120, 144, 900, 1234};
    const int64_t second = BL_FPS_SECOND_NS;
    for (unsigned r = 0; r < sizeof(rates)/sizeof(rates[0]); r++) {
        BLauncherFpsCounter counter;
        bl_fps_reset(&counter, 0);
        assert(bl_fps_read(&counter, 0) == -1);
        for (int i = 1; i <= rates[r]; i++)
            bl_fps_present(&counter, (int64_t)i * second / rates[r], 1);
        assert(bl_fps_read(&counter, second) == rates[r]);
        assert(bl_fps_read(&counter, 2 * second) == 0); // Never retain a frozen old value.
        assert(bl_fps_read(&counter, 3 * second) == 0);
    }
    BLauncherFpsCounter counter;
    bl_fps_reset(&counter, 0);
    // 90 successful frames over a delayed 1.5 s read = 60 FPS, not 90.
    for (int i = 1; i <= 90; i++) bl_fps_present(&counter, (int64_t)i * second / 60, 1);
    assert(bl_fps_read(&counter, second * 3 / 2) == 60);
    // Delayed sample with 30 frames over 2.5 s = 12, not stale 60.
    for (int i = 1; i <= 30; i++) bl_fps_present(&counter, second * 3 / 2 + (int64_t)i * second / 60, 1);
    assert(bl_fps_read(&counter, 4 * second) == 12);
    bl_fps_reset(&counter, 0);
    for (int i = 1; i <= 120; i++) bl_fps_present(&counter, (int64_t)i * second / 120, i % 2 == 0);
    assert(bl_fps_read(&counter, second) == 60); // Half the swaps failed.
    for (int i = 1; i <= 60; i++) bl_fps_present(&counter, second + (int64_t)i * second / 60, 0);
    assert(bl_fps_read(&counter, 2 * second) == 0);
    bl_fps_reset(&counter, 0);
    assert(bl_fps_read(&counter, second) == -1); // No verified presentation source.
    bl_fps_present(&counter, second + 1, 1);
    assert(bl_fps_read(&counter, second + 2) == -1); // Incomplete first window.
    assert(bl_fps_read(&counter, 2 * second) == 1);
    assert(bl_fps_read(&counter, 1) == -1); // Clock regression resets.
    bl_fps_present(&counter, 0, 1); // Regressing event resets too.
    assert(bl_fps_read(&counter, second) == 1);
    bl_fps_reset(&counter, 8 * second); // Lifecycle resume discards previous capture.
    assert(bl_fps_read(&counter, 8 * second) == -1);
    assert(bl_fps_read(&counter, 9 * second) == -1);
    assert(bl_fps_read(&counter, -1) == -1); // A failed clock is not timestamp zero.
    bl_fps_present(&counter, -1, 1);
    assert(bl_fps_read(&counter, second) == -1);
    // Nested GLFW -> SDL EGL swap reports only once; inner success cannot hide
    // outer failure. Unbalanced completion never underflows.
    unsigned depth = 0;
    assert(!bl_fps_leave_present(&depth));
    depth++; depth++;
    assert(!bl_fps_leave_present(&depth));
    assert(bl_fps_leave_present(&depth));
    assert(depth == 0);
    puts("PASS native FPS: true elapsed windows, 1..1234 FPS, failed swaps, stalls, warm-up, unknown sources, reset/clock failure and nested presentation deduplication.");
    return 0;
}
