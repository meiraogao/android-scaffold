package com.example.scaffold.network

import java.io.IOException
import java.io.Closeable
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * OkHttp 的异步调用不阻塞主线程；取消协程会立即取消 Call，读取响应期间也能解除阻塞。
 * 禁用内部重试/重定向，所有可观察尝试由 NetworkExecutor 统一管理，避免隐式放大请求次数。
 */
class OkHttpNetworkClient(
    baseUrl: String,
    connectTimeoutMillis: Long = 5_000,
    readTimeoutMillis: Long = 5_000,
    writeTimeoutMillis: Long = 5_000,
    callTimeoutMillis: Long = 5_000,
    allowLocalHttp: Boolean = false,
) : NetworkClient, Closeable {
    private val endpoint: HttpUrl = baseUrl.toHttpUrl().also { url ->
        require(url.username.isEmpty() && url.password.isEmpty() && url.query == null && url.fragment == null) {
            "服务地址不得包含凭据、query 或 fragment"
        }
        require(url.isHttps || (allowLocalHttp && url.host in setOf("localhost", "127.0.0.1", "::1"))) {
            "真实服务必须使用 HTTPS；明文仅允许显式开启的本地测试"
        }
    }
    private val client = OkHttpClient.Builder()
        .connectTimeout(connectTimeoutMillis.positive(), TimeUnit.MILLISECONDS)
        .readTimeout(readTimeoutMillis.positive(), TimeUnit.MILLISECONDS)
        .writeTimeout(writeTimeoutMillis.positive(), TimeUnit.MILLISECONDS)
        .callTimeout(callTimeoutMillis.positive(), TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    internal val activeCalls: Int get() = client.dispatcher.runningCallsCount()

    /** 应用级实例随进程持有；短生命周期宿主/测试必须在所有请求结束后释放线程池与连接。 */
    override fun close() {
        client.dispatcher.cancelAll()
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }

    override suspend fun execute(request: NetworkRequest, correlationId: String): NetworkResponse {
        val url = endpoint.newBuilder()
            .addEncodedPathSegments(request.path.removePrefix("/"))
            .apply { request.query.forEach { (key, value) -> addQueryParameter(key, value) } }
            .build()
        val httpRequest = Request.Builder().url(url).get().apply {
            request.headers.forEach { (name, value) -> header(name, value) }
            header("X-Correlation-ID", correlationId)
        }.build()
        return suspendCancellableCoroutine { continuation ->
            val call = client.newCall(httpRequest)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, error: IOException) {
                    // 取消由 continuation 保持 CancellationException 语义，不转换成可重试 IO 错误。
                    if (continuation.isActive) continuation.resumeWithException(error)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use {
                        if (!continuation.isActive) return
                        try {
                            val value = NetworkResponse(
                                response.code,
                                response.body?.string().orEmpty(),
                                response.headers.names().associateWith { name -> response.header(name).orEmpty() },
                            )
                            if (continuation.isActive) continuation.resume(value)
                        } catch (error: Exception) {
                            if (continuation.isActive) continuation.resumeWithException(error)
                        }
                    }
                }
            })
        }
    }

    private fun Long.positive(): Long = also { require(it > 0) { "超时必须大于零" } }
}
