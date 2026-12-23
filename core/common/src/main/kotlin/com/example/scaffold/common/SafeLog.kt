package com.example.scaffold.common

/** 业务依赖此抽象；只有根组装点选择日志后端，不在各层重复创建日志系统。 */
interface SafeLog {
    fun debug(event: String, fields: Map<String, Any?> = emptyMap())
    fun error(event: String, fields: Map<String, Any?> = emptyMap(), throwable: Throwable? = null)
}

object NoopLog : SafeLog {
    override fun debug(event: String, fields: Map<String, Any?>) = Unit
    override fun error(event: String, fields: Map<String, Any?>, throwable: Throwable?) = Unit
}

private val allowedFields = setOf(
    "correlationId", "operation", "fromState", "toState", "result", "errorCode",
    "failureReason", "durationMs", "retryCount", "source", "count", "statusCode",
).associateBy { it.lowercase() }

/**
 * 显式白名单：未知字段（含各种大小写 Token/cookie/phone）一律丢弃，拒绝嵌套对象。
 * 白名单字段也只能传可诊断的枚举/计数/关联 ID，禁止把原始响应、URL、异常消息放入其值。
 */
fun SafeLog.safeFields(vararg fields: Pair<String, Any?>): Map<String, Any?> = buildMap {
    fields.forEach { (key, value) ->
        val canonical = allowedFields[key.lowercase()] ?: return@forEach
        if (value == null || value is String || value is Number || value is Boolean) put(canonical, value)
    }
}

/** 单调时钟用于耗时，避免系统时间校准导致负数。 */
fun elapsedMillis(startNanos: Long): Long = (System.nanoTime() - startNanos) / 1_000_000
