package com.example.scaffold.network

import com.example.scaffold.common.SafeLog
import com.example.scaffold.result.AppResult
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NetworkExecutorTest {
    private val request = NetworkRequest("/items")

    @Test fun retriesIoAndKeepsCorrelationIdInEveryAttemptAndCompletionLog() = runTest {
        val ids = mutableListOf<String>()
        val log = RecordingLog()
        val executor = NetworkExecutor(NetworkClient { _, id ->
            ids += id
            if (ids.size < 3) throw IOException("sensitive endpoint and token")
            NetworkResponse(200, "42")
        }, log, retryDelayMillis = 10, jitterMillis = { it })
        assertEquals(AppResult.Success(42), executor.execute(request, "trace-1", String::toInt))
        assertEquals(listOf("trace-1", "trace-1", "trace-1"), ids)
        assertEquals(30, testScheduler.currentTime)
        assertEquals(2, log.events.count { it.first == "network_retry_scheduled" })
        val completion = log.events.last()
        assertEquals("network_completed", completion.first)
        assertEquals("success", completion.second["result"])
        assertEquals("trace-1", completion.second["correlationId"])
        assertEquals(2, completion.second["retryCount"])
    }

    @Test fun timeoutIsBoundedAndMappedAfterThreeAttempts() = runTest {
        var attempts = 0
        val executor = NetworkExecutor(NetworkClient { _, _ ->
            attempts++
            delay(100)
            NetworkResponse(200, "")
        }, timeoutMillis = 10, retryDelayMillis = 0)
        val result = executor.execute(request, "trace-timeout") { it }
        assertEquals(3, attempts)
        assertEquals(30, testScheduler.currentTime)
        assertEquals("TIMEOUT", (result as AppResult.Failure).errorCode)
        assertEquals("trace-timeout", result.correlationId)
    }

    @Test fun http4xxAndDecodeErrorsAreNotRetried() = runTest {
        var attempts = 0
        val client = NetworkClient { _, _ -> attempts++; NetworkResponse(401, "private server response") }
        val failure = NetworkExecutor(client).execute(request, "trace-401") { it } as AppResult.Failure
        assertEquals("HTTP_401", failure.errorCode)
        assertEquals(1, attempts)
        val decoderFailure = NetworkExecutor(NetworkClient { _, _ ->
            attempts++; NetworkResponse(200, "bad")
        }).execute(request, "trace-decode", String::toInt) as AppResult.Failure
        assertEquals("DECODE", decoderFailure.errorCode)
        assertEquals(2, attempts)
    }

    @Test fun retryableHttp5xxIsRetriedButUnexpectedExceptionIsNot() = runTest {
        var attempts = 0
        val result = NetworkExecutor(NetworkClient { _, _ ->
            attempts++
            if (attempts == 1) NetworkResponse(503, "") else NetworkResponse(200, "ok")
        }, retryDelayMillis = 0).execute(request, "trace-503") { it }
        assertEquals(AppResult.Success("ok"), result)
        assertEquals(2, attempts)
        val failure = NetworkExecutor(NetworkClient { _, _ ->
            attempts++
            throw IllegalStateException("private detail")
        }).execute(request, "trace-error") { it } as AppResult.Failure
        assertEquals("UNEXPECTED", failure.errorCode)
        assertEquals(3, attempts)
    }

    @Test fun externalTimeoutIsRethrownAndNeverRetried() = runTest {
        var attempts = 0
        try {
            withTimeout(10) {
                NetworkExecutor(NetworkClient { _, _ -> attempts++; awaitCancellation() }, timeoutMillis = 100)
                    .execute(request, "trace-cancel") { it }
            }
            throw AssertionError("外部取消必须传播")
        } catch (_: CancellationException) {
            assertEquals(1, attempts)
        }
    }

    @Test fun explicitCancellationIsRethrown() = runTest {
        try {
            NetworkExecutor(NetworkClient { _, _ -> throw CancellationException("cancelled") })
                .execute(request, "trace-cancel") { it }
            throw AssertionError("取消必须传播")
        } catch (cancelled: CancellationException) {
            assertTrue(cancelled.message == "cancelled")
        }
    }

    private class RecordingLog : SafeLog {
        val events = mutableListOf<Pair<String, Map<String, Any?>>>()
        override fun debug(event: String, fields: Map<String, Any?>) { events += event to fields }
        override fun error(event: String, fields: Map<String, Any?>, throwable: Throwable?) { events += event to fields }
    }
}
