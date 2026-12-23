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
}
