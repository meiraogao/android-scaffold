package com.example.scaffold.common

import android.util.Log

/** Debug 显示完整事件流，Release 保留错误；所有字段在最终输出口再次经过白名单。 */
class AndroidLog(private val debugEnabled: Boolean, private val tag: String = "Scaffold") : SafeLog {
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
