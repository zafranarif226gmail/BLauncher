/* Verify the minimal Rust platform ABI against the actual installed Android headers.
 * This file is an audit only: not linked into the application. Application code is Rust.
 */
#include <android/native_activity.h>
#include <android/native_window.h>
#include <stddef.h>
_Static_assert(sizeof(ANativeActivity) == 10 * sizeof(void *), "activity size");
_Static_assert(sizeof(ANativeActivityCallbacks) == 16 * sizeof(void *), "callbacks size");
_Static_assert(offsetof(ANativeActivity, instance) == 7 * sizeof(void *), "instance offset");
_Static_assert(offsetof(ANativeActivityCallbacks, onNativeWindowCreated) == 7 * sizeof(void *), "window callback");
_Static_assert(offsetof(ANativeActivityCallbacks, onInputQueueCreated) == 11 * sizeof(void *), "input callback");
_Static_assert(sizeof(ANativeWindow_Buffer) == 40 + sizeof(void *), "buffer size");
_Static_assert(offsetof(ANativeWindow_Buffer, bits) == 16, "buffer pixel pointer");
_Static_assert(WINDOW_FORMAT_RGBA_8888 == 1, "pixel format");
