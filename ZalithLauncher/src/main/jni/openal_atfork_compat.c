/*
 * openal-soft-release.aar was built with a direct import of bionic's private
 * __register_atfork entry point, which bionic only provides from API 23.
 * Android 5/5.1 do not expose pthread_atfork either. The launcher does not
 * fork the loaded OpenAL/JVM process, so on API 21-22 this ABI-compatible
 * no-op lets OpenAL load without pretending to support post-fork recovery.
 * Keep this shim limited to those OS versions; API 23+ uses bionic's real
 * implementation.
 */
int __register_atfork(void (*prepare)(void),
                      void (*parent)(void),
                      void (*child)(void),
                      void *dso_handle) {
    (void)prepare;
    (void)parent;
    (void)child;
    (void)dso_handle;
    return 0;
}
