package com.example.scaffold.network

import com.example.scaffold.common.NoopLog
import com.example.scaffold.common.SafeLog
import com.example.scaffold.common.elapsedMillis
import com.example.scaffold.common.safeFields
import com.example.scaffold.result.AppResult
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 统一超时、解码和有界重试。只重试幂等 GET 的 IO/超时/429/5xx，解析错误及其他 4xx 不重试。
 * 总共最多三次尝试，默认每次 5 秒、退避 200→400 毫秒；调用者取消必须穿透到传输层。
 */
class NetworkExecutor(
    private val client: NetworkClient,
    private val log: SafeLog = NoopLog,
    private val timeoutMillis: Long = 5_000,
    private val maxAttempts: Int = 3,
    private val retryDelayMillis: Long = 200,
) {
    init {
        require(timeoutMillis > 0)
        require(maxAttempts in 1..3)
        require(retryDelayMillis in 0..10_000)
    }

    suspend fun <T> execute(
        request: NetworkRequest,
        correlationId: String,
        decode: (String) -> T,
    ): AppResult<T> {
        val started = System.nanoTime()
        try {
            repeat(maxAttempts) { retryCount ->
                log.debug("network_attempt_started", log.safeFields(
                    "correlationId" to correlationId, "operation" to "GET", "retryCount" to retryCount,
                ))
                val result = attempt(request, correlationId, decode)
                if (result is AppResult.Success) {
                    log.debug("network_completed", log.safeFields(
                        "correlationId" to correlationId, "result" to "success",
                        "retryCount" to retryCount, "durationMs" to elapsedMillis(started),
                    ))
                    return result
                }
                result as AppResult.Failure
                log.error("network_attempt_failed", log.safeFields(
                    "correlationId" to correlationId, "result" to "failure", "errorCode" to result.errorCode,
                    "failureReason" to (result.cause?.javaClass?.simpleName ?: result.errorCode),
                    "retryCount" to retryCount, "durationMs" to elapsedMillis(started),
                ), result.cause)
                if (retryCount + 1 == maxAttempts || !result.isRetryable()) {
                    log.debug("network_completed", log.safeFields(
                        "correlationId" to correlationId, "result" to "failure", "errorCode" to result.errorCode,
                        "retryCount" to retryCount, "durationMs" to elapsedMillis(started),
                    ))
                    return result
                }
                log.debug("network_retry_scheduled", log.safeFields(
                    "correlationId" to correlationId, "errorCode" to result.errorCode,
                    "retryCount" to retryCount + 1,
                ))
                delay(retryDelayMillis * (1L shl retryCount))
            }
            error("重试次数已在构造时校验")
        } catch (cancelled: CancellationException) {
            log.debug("network_completed", log.safeFields(
                "correlationId" to correlationId, "result" to "cancelled", "durationMs" to elapsedMillis(started),
            ))
            throw cancelled
        }
    }

    private suspend fun <T> attempt(
        request: NetworkRequest,
        correlationId: String,
        decode: (String) -> T,
    ): AppResult<T> = try {
        // withTimeoutOrNull 仅消费自身超时，外层超时/取消仍会抛 CancellationException。
        val response = withTimeoutOrNull(timeoutMillis) { client.execute(request, correlationId) }
        if (response == null) {
            AppResult.Failure("TIMEOUT", "请求超时", correlationId = correlationId)
        } else if (response.statusCode !in 200..299) {
            AppResult.Failure("HTTP_" + response.statusCode, "请求未成功", correlationId = correlationId)
        } else {
            try {
                AppResult.Success(decode(response.body))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                AppResult.Failure("DECODE", "数据解析失败", error, correlationId)
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: IOException) {
        AppResult.Failure("NETWORK", "网络不可用", error, correlationId)
    } catch (error: Exception) {
        AppResult.Failure("UNEXPECTED", "请求失败", error, correlationId)
    }

    private fun AppResult.Failure.isRetryable(): Boolean =
        errorCode in setOf("NETWORK", "TIMEOUT", "HTTP_429") ||
            (errorCode.removePrefix("HTTP_").toIntOrNull() in 500..599)
}
