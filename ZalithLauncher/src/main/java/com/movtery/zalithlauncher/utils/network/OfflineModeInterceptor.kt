package com.movtery.zalithlauncher.utils.network

import okhttp3.Interceptor
import okhttp3.Response

/** Fails before DNS/socket timeouts. Loopback game bridges do not require internet. */
class OfflineModeInterceptor(
    private val requireInternet: () -> Unit = ConnectivityStatus::requireInternet
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        if (!OfflinePolicy.isLoopback(chain.request().url.host)) requireInternet()
        return chain.proceed(chain.request())
    }
}
