package com.example.scaffold.network

import com.example.scaffold.common.SafeLog
import com.example.scaffold.result.AppResult
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RetryPolicyTest {
    @Test fun retryAfterParsesSecondsDatesAndInvalidValues() {
        assertEquals(2_000L, retryAfterMillis("2", 0))
        assertEquals(1_000L, retryAfterMillis("Thu, 01 Jan 1970 00:00:02 GMT", 1_000))
        assertEquals(0L, retryAfterMillis("Thu, 01 Jan 1970 00:00:02 GMT", 3_000))
        assertEquals(null, retryAfterMillis("-1", 0))
        assertEquals(null, retryAfterMillis("not a date", 0))
    }

    @Test fun jitterUsesExponentialCapsAndOnlyFinalFailureContainsStack() = runTest {
        val caps = mutableListOf<Long>()
        val log = RecordingLog()
        val executor = NetworkExecutor(NetworkClient { _, _ -> throw IOException("private") }, log,
            retryDelayMillis = 100, jitterMillis = { cap -> caps += cap; cap / 2 })
        val result = executor.execute(NetworkRequest("/items"), "trace-jitter") { it }
        assertTrue(result is AppResult.Failure)
        assertEquals(listOf(100L, 200L), caps)
        assertEquals(150L, testScheduler.currentTime)
        assertEquals(listOf("network_completed"), log.eventsWithStack)
    }

    @Test fun overallBudgetStopsAttemptsAndRetryWaits() = runTest {
        var attempts = 0
        val executor = NetworkExecutor(NetworkClient { _, _ ->
            attempts++
            delay(200)
            NetworkResponse(200, "")
        }, timeoutMillis = 100, totalBudgetMillis = 150, retryDelayMillis = 0)
        val result = executor.execute(NetworkRequest("/slow"), "trace-budget") { it }
        assertEquals("TIMEOUT", (result as AppResult.Failure).errorCode)
        assertEquals(150L, testScheduler.currentTime)
        assertEquals(2, attempts)
    }

    @Test fun serverMinimumStillGetsAdditionalJitter() = runTest {
        var attempts = 0
        val executor = NetworkExecutor(NetworkClient { _, _ ->
            if (++attempts == 1) NetworkResponse(429, "", mapOf("Retry-After" to "1"))
            else NetworkResponse(200, "ok")
        }, retryDelayMillis = 100, jitterMillis = { it / 2 })
        assertEquals(AppResult.Success("ok"), executor.execute(NetworkRequest("/limited"), "trace-spread") { it })
        assertEquals(1_050L, testScheduler.currentTime)
        assertEquals(2, attempts)
    }

    private class RecordingLog : SafeLog {
        val eventsWithStack = mutableListOf<String>()
        override fun debug(event: String, fields: Map<String, Any?>) = Unit
        override fun error(event: String, fields: Map<String, Any?>, throwable: Throwable?) {
            if (throwable != null) eventsWithStack += event
        }
    }
}
