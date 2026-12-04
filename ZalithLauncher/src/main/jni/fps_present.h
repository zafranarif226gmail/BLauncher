#ifndef BLAUNCHER_FPS_PRESENT_H
#define BLAUNCHER_FPS_PRESENT_H
#include <stdbool.h>

/* Suppress double counting when a GLFW swap enters the SDL EGL proxy on the same
 * thread. The outer presentation owns success/failure and the sampling event. */
static inline bool bl_fps_leave_present(unsigned *depth) {
    if (*depth == 0) return false;
    return --(*depth) == 0;
}

void fpsBeginPresent(void);
void fpsEndPresent(bool success);
#endif
