package com.example.scaffold.network

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/** 同时支持 Retry-After 秒数和 RFC1123 日期；不合法的值交由本地退避策略处理。 */
internal fun retryAfterMillis(value: String?, nowMillis: Long): Long? {
    val text = value?.trim() ?: return null
    text.toLongOrNull()?.let { seconds ->
        return if (seconds >= 0) seconds.coerceAtMost(Long.MAX_VALUE / 1_000) * 1_000 else null
    }
    return try {
        (ZonedDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - nowMillis)
            .coerceAtLeast(0)
    } catch (_: DateTimeParseException) {
        null
    }
}
