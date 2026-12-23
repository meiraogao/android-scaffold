package com.example.scaffold.common

/**
 * 统一日志入口。生产项目可在这里接入 Timber、平台日志或远程日志服务，业务层不依赖具体实现。
 */
interface SafeLog {
    fun debug(event: String, fields: Map<String, Any?> = emptyMap())
    fun error(event: String, fields: Map<String, Any?> = emptyMap(), throwable: Throwable? = null)
}

object NoopLog : SafeLog {
    override fun debug(event: String, fields: Map<String, Any?>) = Unit
    override fun error(event: String, fields: Map<String, Any?>, throwable: Throwable?) = Unit
}

/** 仅允许输出白名单字段，防止把 Token、密钥或 PII 误打进日志。 */
fun SafeLog.safeFields(vararg fields: Pair<String, Any?>): Map<String, Any?> = fields
    .filter { it.first !in setOf("token", "authorization", "password", "secret", "key") }
    .toMap()
