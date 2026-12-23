package com.example.scaffold.result

/**
 * 统一表达业务结果，调用方只需要处理成功和失败两个分支，避免跨层传播异常。
 * 错误消息由上层决定是否展示；底层日志应使用 errorCode 和 correlationId，避免泄露敏感信息。
 */
sealed interface AppResult<out T> {
    data class Success<T>(val value: T) : AppResult<T>
    data class Failure(
        val errorCode: String,
        val message: String,
        val cause: Throwable? = null,
        val correlationId: String? = null,
    ) : AppResult<Nothing>

    fun <R> map(transform: (T) -> R): AppResult<R> = when (this) {
        is Success -> Success(transform(value))
        is Failure -> this
    }

    fun fold(onSuccess: (T) -> Unit, onFailure: (Failure) -> Unit) = when (this) {
        is Success -> onSuccess(value)
        is Failure -> onFailure(this)
    }
}
