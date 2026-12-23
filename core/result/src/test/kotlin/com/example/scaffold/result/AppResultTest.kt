package com.example.scaffold.result

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppResultTest {
    @Test fun mapTransformsSuccess() {
        assertEquals(AppResult.Success(2), AppResult.Success(1).map { it + 1 })
    }

    @Test fun mapKeepsFailureContext() {
        val result: AppResult<Int> = AppResult.Failure("NETWORK", "offline", correlationId = "c-1")
        val mapped = result.map { it + 1 }
        assertTrue(mapped is AppResult.Failure)
        assertEquals("c-1", (mapped as AppResult.Failure).correlationId)
    }
}
