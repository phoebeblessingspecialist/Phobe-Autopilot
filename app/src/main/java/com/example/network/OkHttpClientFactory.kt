package com.example.network

import com.example.core.ProxyType
import com.example.data.db.NetworkConnectionEntity
import okhttp3.Authenticator
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val PHOBE_USER_AGENT = "PhobeAutopilot/1.0 (Android; Read-Only Verified Domain Monitor)"

object OkHttpClientFactory {
    fun create(
        connection: NetworkConnectionEntity?,
        timeoutSeconds: Long = 20L,
        followRedirects: Boolean = true,
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .followRedirects(followRedirects)
            .followSslRedirects(followRedirects)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", PHOBE_USER_AGENT)
                    .header("Accept", "text/html,application/xhtml+xml,text/plain;q=0.9,*/*;q=0.5")
                    .build()
                chain.proceed(req)
            }

        if (connection != null) {
            val type = ProxyType.entries.firstOrNull { it.name == connection.type } ?: ProxyType.NONE
            if (type != ProxyType.NONE && connection.host.isNotBlank() && connection.port in 1..65535) {
                val javaProxyType = if (type == ProxyType.HTTP) Proxy.Type.HTTP else Proxy.Type.SOCKS
                builder.proxy(Proxy(javaProxyType, InetSocketAddress(connection.host.trim(), connection.port)))

                if (type == ProxyType.HTTP && connection.username.isNotBlank()) {
                    val credential = Credentials.basic(connection.username, connection.password)
                    builder.proxyAuthenticator(object : Authenticator {
                        override fun authenticate(route: Route?, response: Response): Request? {
                            if (response.request.header("Proxy-Authorization") != null) return null
                            return response.request.newBuilder()
                                .header("Proxy-Authorization", credential)
                                .build()
                        }
                    })
                }
            }
        }

        return builder.build()
    }

    suspend fun testConnection(connection: NetworkConnectionEntity): Pair<Boolean, String> =
        withContext(Dispatchers.IO) {
            val type = ProxyType.entries.firstOrNull { it.name == connection.type } ?: ProxyType.NONE
            if (type != ProxyType.NONE && (connection.host.isBlank() || connection.port !in 1..65535)) {
                return@withContext false to "Enter a valid proxy host and port (1–65535)."
            }
            val start = System.currentTimeMillis()
            try {
                val client = create(connection, timeoutSeconds = 12L)
                val request = Request.Builder()
                    .url("https://example.com/")
                    .head()
                    .build()
                client.newCall(request).execute().use { resp ->
                    val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                    if (resp.isSuccessful || resp.code in 200..405) {
                        true to "Reachable (HTTP ${resp.code} · ${elapsed} ms)"
                    } else {
                        false to "Unexpected HTTP ${resp.code} (${elapsed} ms)"
                    }
                }
            } catch (e: Exception) {
                false to (e.message ?: "Unable to connect")
            }
        }
}
