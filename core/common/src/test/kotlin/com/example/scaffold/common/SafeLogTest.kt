package com.example.scaffold.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SafeLogTest {
    @Test fun whitelistRejectsSensitiveAndUnknownKeysRegardlessOfCase() {
        val fields = NoopLog.safeFields(
            "Authorization" to "Bearer secret", "access_token" to "secret", "refreshToken" to "secret",
            "cookie" to "secret", "phone" to "private", "Password" to "secret", "key" to "secret",
            "payload" to "private", "CORRELATIONID" to "trace-1", "retryCount" to 2,
        )
        assertEquals(mapOf("correlationId" to "trace-1", "retryCount" to 2), fields)
    }

    @Test fun whitelistRejectsNestedObjectsEvenUnderAllowedKeys() {
        val fields = NoopLog.safeFields("result" to mapOf("token" to "secret"), "count" to 3)
        assertFalse(fields.containsKey("result"))
        assertEquals(3, fields["count"])
    }

    @Test fun rejectedFieldsNotifyLoggerOncePerBatchWithoutPassingTheirNamesOrValues() {
        var notices = 0
        val log = object : SafeLog {
            override fun onFieldsRejected() { notices++ }
            override fun debug(event: String, fields: Map<String, Any?>) = Unit
            override fun error(event: String, fields: Map<String, Any?>, throwable: Throwable?) = Unit
        }
        assertEquals(emptyMap<String, Any?>(), log.safeFields("token" to "secret", "screen" to "home"))
        assertEquals(1, notices)
        log.safeFields("count" to 1)
        assertEquals(1, notices)
    }
}
