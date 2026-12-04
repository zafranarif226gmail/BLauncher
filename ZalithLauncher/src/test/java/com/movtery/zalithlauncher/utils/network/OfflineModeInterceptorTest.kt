package com.movtery.zalithlauncher.utils.network

import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.*
import org.junit.Test
import java.net.InetAddress

class OfflineModeInterceptorTest {
    @Test fun offlineRequestFailsBeforeDnsOrSocketTimeout() {
        var dnsCalled = false
        val client = OkHttpClient.Builder()
            .addInterceptor(OfflineModeInterceptor { throw OfflineModeException() })
            .dns(object : Dns {
                override fun lookup(hostname: String): List<InetAddress> { dnsCalled = true; error("Must not reach DNS") }
            }).build()
        try {
            client.newCall(Request.Builder().url("https://offline-test.invalid/").build()).execute().close()
            fail("Offline request should fail")
        } catch (e: OfflineModeException) {
            assertTrue(e.message!!.contains("Offline mode"))
        }
        assertFalse(dnsCalled)
    }
    @Test fun localGameBridgeStillWorksWithoutInternet() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse.Builder().body("local game bridge").build())
            server.start()
            val client = OkHttpClient.Builder().addInterceptor(OfflineModeInterceptor { error("Loopback must remain local") }).build()
            client.newCall(Request.Builder().url(server.url("/bridge")).build()).execute().use {
                assertEquals("local game bridge", it.body.string())
            }
        }
    }
    @Test fun reconnectAllowsNewRequestWithoutRestartingOrAutoRetryingPreviousRequest() {
        var connected = false
        MockWebServer().use { server ->
            server.enqueue(MockResponse.Builder().body("connected again").build())
            server.start()
            val client = OkHttpClient.Builder()
                .addInterceptor(OfflineModeInterceptor { if (!connected) throw OfflineModeException() })
                .dns(object : Dns { override fun lookup(hostname: String) = listOf(InetAddress.getByName("127.0.0.1")) })
                .build()
            val url = "http://reconnect-test.invalid:${server.port}/"
            try { client.newCall(Request.Builder().url(url).build()).execute().close(); fail("Should fail offline") }
            catch (_: OfflineModeException) { }
            assertEquals(0, server.requestCount)
            connected = true
            client.newCall(Request.Builder().url(url).build()).execute().use { assertEquals("connected again", it.body.string()) }
            assertEquals(1, server.requestCount)
        }
    }
}
