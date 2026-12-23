package com.example.scaffold.common

import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean

/** Debug 显示完整事件流，Release 保留错误；所有字段在最终输出口再次经过白名单。 */
class AndroidLog(private val debugEnabled: Boolean, private val tag: String = "Scaffold") : SafeLog {
    private val warnedAboutFields = AtomicBoolean(false)

    override fun onFieldsRejected() {
        // 只告警一次且不打印未知字段名/值，避免将误填的敏感信息带入告警日志。
        if (debugEnabled && warnedAboutFields.compareAndSet(false, true)) {
            Log.w(tag, "log_fields_rejected: 新增日志字段须先登记 safeFields 白名单")
        }
    }
    override fun debug(event: String, fields: Map<String, Any?>) {
        if (debugEnabled) Log.d(tag, format(event, fields))
    }

    override fun error(event: String, fields: Map<String, Any?>, throwable: Throwable?) {
        // Throwable.message/cause 可能包含 URL、Token 或原始响应，不直接交给 Log 打印。
        // 保留异常类型和调用栈定位代码；原始异常只在内存中的 AppResult.cause 传递。
        val stack = throwable?.let { error ->
            "\n" + error.javaClass.simpleName + "\n" + error.stackTrace.take(12).joinToString("\n") { "at $it" }
        }.orEmpty()
        Log.e(tag, format(event, fields) + stack)
    }

    private fun format(event: String, fields: Map<String, Any?>): String {
        val sanitized = safeFields(*fields.toList().toTypedArray())
        return "$event " + sanitized.entries.joinToString(" ") { (key, value) ->
            "$key=" + value.toString().replace('\n', ' ').replace('\r', ' ').take(160)
        }
    }
}
