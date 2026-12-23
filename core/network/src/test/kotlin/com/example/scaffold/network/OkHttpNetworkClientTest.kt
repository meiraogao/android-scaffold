package com.example.scaffold.network

import com.example.scaffold.result.AppResult
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 所有 HTTP 请求只发向本机临时端口，不使用外部域名或服务。 */
class OkHttpNetworkClientTest {
    @get:Rule val server = MockWebServer()
    private fun client(readTimeout: Long = 1_000) = OkHttpNetworkClient(
        server.url("/api/").toString(), readTimeoutMillis = readTimeout,
        callTimeoutMillis = 2_000, allowLocalHttp = true,
    )

    @Test fun successReadsHeadersAndSendsCorrelationIdAndEncodedQuery() = runBlocking {
        server.enqueue(MockResponse().setBody("42").addHeader("Retry-After", "2"))
        client().use { client ->
            val response = client.execute(NetworkRequest("/items", mapOf("q" to "a & b")), "trace-local")
            assertEquals("42", response.body)
            assertEquals("2", response.header("retry-after"))
            val recorded = server.takeRequest(2, TimeUnit.SECONDS)!!
            assertEquals("trace-local", recorded.getHeader("X-Correlation-ID"))
            assertEquals("/api/items", recorded.requestUrl!!.encodedPath)
            assertEquals("a & b", recorded.requestUrl!!.queryParameter("q"))
        }
    }

    @Test fun non2xxIsMappedAndNotRetried() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404).setBody("private error"))
        client().use { client ->
            val result = NetworkExecutor(client).execute(NetworkRequest("/missing"), "trace-404") { it }
            assertEquals("HTTP_404", (result as AppResult.Failure).errorCode)
            assertEquals("trace-404", result.correlationId)
            assertEquals(1, server.requestCount)
        }
    }

    @Test fun nativeReadTimeoutIsMappedWithoutHanging() = runBlocking {
        server.enqueue(MockResponse().setBody("slow").setBodyDelay(400, TimeUnit.MILLISECONDS))
        client(readTimeout = 50).use { client ->
            val result = NetworkExecutor(client, maxAttempts = 1).execute(NetworkRequest("/slow"), "trace-timeout") { it }
            assertEquals("TIMEOUT", (result as AppResult.Failure).errorCode)
            assertEquals(1, server.requestCount)
        }
    }

    @Test fun rateLimitHonorsRetryAfterSecondsBeforeRetrying() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(429).addHeader("Retry-After", "1"))
        server.enqueue(MockResponse().setBody("ok"))
        client().use { client ->
            val started = System.nanoTime()
            val result = NetworkExecutor(client, retryDelayMillis = 0, totalBudgetMillis = 3_000)
                .execute(NetworkRequest("/limited"), "trace-429") { it }
            assertEquals(AppResult.Success("ok"), result)
            assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started) >= 1_000)
            assertEquals(2, server.requestCount)
        }
    }

    @Test fun retryAfterHttpDateCannotBeTruncatedToRetryBeforeTheOverallBudget() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(429).addHeader("Retry-After", "Thu, 01 Jan 1970 00:00:02 GMT"))
        server.enqueue(MockResponse().setBody("must not request"))
        client().use { client ->
            val result = NetworkExecutor(client, retryDelayMillis = 0, totalBudgetMillis = 150, epochMillis = { 0 })
                .execute(NetworkRequest("/limited"), "trace-date") { it }
            assertEquals("TIMEOUT", (result as AppResult.Failure).errorCode)
            assertEquals(1, server.requestCount)
        }
    }

    @Test fun transient5xxRetriesAndDecodeFailureDoesNotRetry() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setBody("7"))
        server.enqueue(MockResponse().setBody("bad number"))
        client().use { client ->
            val executor = NetworkExecutor(client, retryDelayMillis = 0)
            assertEquals(AppResult.Success(7), executor.execute(NetworkRequest("/items"), "trace-retry", String::toInt))
            val failed = executor.execute(NetworkRequest("/items"), "trace-decode", String::toInt)
            assertEquals("DECODE", (failed as AppResult.Failure).errorCode)
            assertEquals(3, server.requestCount)
        }
    }

    @Test fun cancellationCancelsTheUnderlyingOkHttpCall() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        client().use { client ->
            val operation = async(Dispatchers.Default) {
                NetworkExecutor(client).execute(NetworkRequest("/cancel"), "trace-cancel") { it }
            }
            assertNotNull(server.takeRequest(2, TimeUnit.SECONDS))
            assertTrue(client.activeCalls > 0)
            operation.cancel()
            operation.join()
            assertTrue(operation.isCancelled)
            // 不只验证协程取消：原生 Call 也应在远小于 call timeout 的时间内退出运行队列。
            withTimeout(1_000) { while (client.activeCalls != 0) delay(10) }
            assertEquals(1, server.requestCount)
        }
    }

    @Test fun redirectsAreSurfacedInsteadOfCreatingHiddenAttempts() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(302).addHeader("Location", server.url("/elsewhere")))
        client().use { client ->
            val result = NetworkExecutor(client).execute(NetworkRequest("/redirect"), "trace-302") { it }
            assertEquals("HTTP_302", (result as AppResult.Failure).errorCode)
            assertEquals(1, server.requestCount)
        }
    }

    @Test fun releaseUnconfiguredStubReturnsExplicitFailure() = runBlocking {
        val result = NetworkExecutor(UnconfiguredNetworkClient())
            .execute(NetworkRequest("/items"), "trace-unconfigured") { it }
        assertEquals("NETWORK_NOT_CONFIGURED", (result as AppResult.Failure).errorCode)
        assertEquals("trace-unconfigured", result.correlationId)
    }
}
