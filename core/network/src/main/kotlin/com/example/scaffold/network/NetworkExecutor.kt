package com.example.scaffold.network

import com.example.scaffold.common.NoopLog
import com.example.scaffold.common.SafeLog
import com.example.scaffold.common.elapsedMillis
import com.example.scaffold.common.safeFields
import com.example.scaffold.result.AppResult
import java.io.IOException
import java.io.InterruptedIOException
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 幂等 GET：单次与整体时间预算、最多三次尝试、指数退避加 full jitter。
 * Retry-After 是最短等待时间；超出整体预算时停止，而不是截短等待后提前重试。
 */
class NetworkExecutor(
    private val client: NetworkClient,
    private val log: SafeLog = NoopLog,
    private val timeoutMillis: Long = 5_000,
    private val maxAttempts: Int = 3,
    private val retryDelayMillis: Long = 200,
    private val totalBudgetMillis: Long = 8_000,
    private val jitterMillis: (Long) -> Long = { upper -> Random.nextLong(upper + 1) },
    private val epochMillis: () -> Long = System::currentTimeMillis,
) {
    init {
        require(timeoutMillis > 0 && totalBudgetMillis > 0)
        require(maxAttempts in 1..3)
        require(retryDelayMillis in 0..10_000)
    }

    suspend fun <T> execute(
        request: NetworkRequest,
        correlationId: String,
        decode: (String) -> T,
    ): AppResult<T> {
        val started = System.nanoTime()
        var retryCount = 0
        try {
            val result = withTimeoutOrNull(totalBudgetMillis) {
                repeat(maxAttempts) { index ->
                    retryCount = index
                    log.debug("network_attempt_started", log.safeFields(
                        "correlationId" to correlationId, "operation" to "GET", "retryCount" to index,
                    ))
                    val attempt = attempt(request, correlationId, decode)
                    if (attempt.result is AppResult.Success) return@withTimeoutOrNull attempt.result
                    val failure = attempt.result as AppResult.Failure
                    // 中间失败只记结构化信息；异常栈仅在最终失败的 network_completed 输出一次。
                    log.error("network_attempt_failed", log.safeFields(
                        "correlationId" to correlationId, "result" to "failure", "errorCode" to failure.errorCode,
                        "failureReason" to (failure.cause?.javaClass?.simpleName ?: failure.errorCode),
                        "retryCount" to index, "durationMs" to elapsedMillis(started),
                    ))
                    if (index + 1 == maxAttempts || !failure.isRetryable()) return@withTimeoutOrNull failure
                    val exponential = retryDelayMillis * (1L shl index)
                    val jitter = jitterMillis(exponential).coerceIn(0, exponential)
                    val serverMinimum = attempt.retryAfterMillis ?: 0
                    // 服务端最短等待后再加抖动，避免收到同一个 Retry-After 的客户端同时回冲。
                    val waitMillis = if (serverMinimum > Long.MAX_VALUE - jitter) Long.MAX_VALUE else serverMinimum + jitter
                    log.debug("network_retry_scheduled", log.safeFields(
                        "correlationId" to correlationId, "errorCode" to failure.errorCode, "retryCount" to index + 1,
                        "retryDelayMs" to waitMillis,
                    ))
                    delay(waitMillis)
                }
                error("重试次数已校验")
            } ?: AppResult.Failure("TIMEOUT", "整体时间预算已耗尽", correlationId = correlationId)
            val fields = log.safeFields(
                "correlationId" to correlationId, "result" to if (result is AppResult.Success) "success" else "failure",
                "errorCode" to (result as? AppResult.Failure)?.errorCode,
                "failureReason" to (result as? AppResult.Failure)?.let { it.cause?.javaClass?.simpleName ?: it.errorCode },
                "retryCount" to retryCount, "durationMs" to elapsedMillis(started),
            )
            if (result is AppResult.Failure) log.error("network_completed", fields, result.cause)
            else log.debug("network_completed", fields)
            return result
        } catch (cancelled: CancellationException) {
            log.debug("network_completed", log.safeFields(
                "correlationId" to correlationId, "result" to "cancelled",
                "retryCount" to retryCount, "durationMs" to elapsedMillis(started),
            ))
            throw cancelled
        }
    }

    private data class Attempt<T>(val result: AppResult<T>, val retryAfterMillis: Long? = null)

    private suspend fun <T> attempt(
        request: NetworkRequest,
        correlationId: String,
        decode: (String) -> T,
    ): Attempt<T> = try {
        // 只消费自身的超时；外层取消/超时继续抛出 CancellationException。
        val response = withTimeoutOrNull(timeoutMillis) { client.execute(request, correlationId) }
        when {
            response == null -> Attempt(AppResult.Failure("TIMEOUT", "请求超时", correlationId = correlationId))
            response.statusCode !in 200..299 -> Attempt(
                AppResult.Failure("HTTP_" + response.statusCode, "请求未成功", correlationId = correlationId),
                retryAfterMillis(response.header("Retry-After"), epochMillis()),
            )
            else -> try {
                Attempt(AppResult.Success(decode(response.body)))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Attempt(AppResult.Failure("DECODE", "数据解析失败", error, correlationId))
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: NetworkConfigurationException) {
        Attempt(AppResult.Failure("NETWORK_NOT_CONFIGURED", "服务尚未配置", error, correlationId))
    } catch (error: InterruptedIOException) {
        Attempt(AppResult.Failure("TIMEOUT", "请求超时", error, correlationId))
    } catch (error: IOException) {
        Attempt(AppResult.Failure("NETWORK", "网络不可用", error, correlationId))
    } catch (error: Exception) {
        Attempt(AppResult.Failure("UNEXPECTED", "请求失败", error, correlationId))
    }

    private fun AppResult.Failure.isRetryable(): Boolean =
        errorCode in setOf("NETWORK", "TIMEOUT", "HTTP_429") ||
            (errorCode.removePrefix("HTTP_").toIntOrNull() in 500..599)
}
