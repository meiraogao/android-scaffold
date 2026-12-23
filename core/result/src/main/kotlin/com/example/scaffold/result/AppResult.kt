package com.example.scaffold.result

/**
 * 统一表达可恢复业务结果；IO/解析异常由执行器和仓库转换，取消及致命 Error 不应被吞掉。
 * message/cause 仅供内部处理，UI 根据 errorCode 显示本地文案，用 correlationId 关联排障。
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
