package com.example.scaffold.feature.home.data

import com.example.scaffold.common.NoopLog
import com.example.scaffold.common.SafeLog
import com.example.scaffold.common.elapsedMillis
import com.example.scaffold.common.safeFields
import com.example.scaffold.datastore.KeyValueStore
import com.example.scaffold.feature.home.domain.HomeContent
import com.example.scaffold.feature.home.domain.HomeIssue
import com.example.scaffold.feature.home.domain.HomeItem
import com.example.scaffold.feature.home.domain.HomeLoader
import com.example.scaffold.result.AppResult
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

interface HomeLocalDataSource {
    /** correlationId 只用于把存储日志串到本次用户操作上；拿不到就传 null，不伪造。 */
    suspend fun read(correlationId: String? = null): List<HomeItem>
    suspend fun save(items: List<HomeItem>, correlationId: String? = null)
}

/** 真正读写条目 JSON；重建 data source 也能从同一 store 恢复，不依赖额外内存缓存。 */
class KeyValueHomeLocalDataSource(private val store: KeyValueStore) : HomeLocalDataSource {
    override suspend fun read(correlationId: String?): List<HomeItem> = store.read("home.items.v1", correlationId)
        ?.let(HomeCacheJson::decode).orEmpty()

    override suspend fun save(items: List<HomeItem>, correlationId: String?) {
        store.write("home.items.v1", HomeCacheJson.encode(items), correlationId)
    }
}

class HomeRepository(
    private val remote: HomeRemoteDataSource,
    private val local: HomeLocalDataSource,
    private val log: SafeLog = NoopLog,
) : HomeLoader {
    override suspend fun load(correlationId: String): AppResult<HomeContent> {
        val started = System.nanoTime()
        var outcome = "cancelled"
        log.debug("home_load_started", log.safeFields("correlationId" to correlationId, "operation" to "loadHome"))
        try {
            // 防御适配器未按约定封装异常；取消始终重抛，避免旧请求继续读取缓存并覆盖新状态。
            val result = try {
                remote.fetch(correlationId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                log.error("home_remote_exception", log.safeFields(
                    "correlationId" to correlationId, "result" to "failure",
                    "errorCode" to error.code(), "failureReason" to error.javaClass.simpleName,
                ), error)
                AppResult.Failure(error.code(), "加载失败", error, correlationId)
            }
            return when (result) {
                is AppResult.Success -> {
                    val items = result.value.map { HomeItem(it.id, it.title, it.subtitle) }
                    try {
                        // 远端已返回但本次操作被取消时不能再落盘：被取消的请求不能留下缓存副作用，
                        // 否则后续离线加载会读到一次已经作废的响应。
                        currentCoroutineContext().ensureActive()
                        local.save(items, correlationId)
                        // 写入期间被取消同样按取消处理，不能把已取消的加载记成缓存写入成功。
                        currentCoroutineContext().ensureActive()
                        log.debug("home_cache_saved", log.safeFields(
                            "correlationId" to correlationId, "count" to items.size, "result" to "success",
                        ))
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        // 缓存写入失败不抹掉已取得的远端数据；独立事件保留异常栈用于排障。
                        log.error("home_cache_write_failed", log.safeFields(
                            "correlationId" to correlationId, "errorCode" to "CACHE_WRITE",
                            "failureReason" to error.javaClass.simpleName,
                        ), error)
                    }
                    outcome = "remote"
                    AppResult.Success(HomeContent(items))
                }
                is AppResult.Failure -> {
                    // 全链路使用本次用户操作的 ID，不能接受适配器遗漏或错误沿用旧请求的 ID。
                    val failure = result.copy(correlationId = correlationId)
                    log.error("home_remote_failed", log.safeFields(
                        "correlationId" to correlationId, "errorCode" to failure.errorCode,
                        "result" to "failure", "failureReason" to failure.errorCode,
                    ))
                    val cached = try {
                        local.read(correlationId)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        log.error("home_cache_read_failed", log.safeFields(
                            "correlationId" to correlationId, "errorCode" to "CACHE_READ",
                            "failureReason" to error.javaClass.simpleName,
                        ), error)
                        emptyList()
                    }
                    if (cached.isNotEmpty()) {
                        outcome = "cache"
                        AppResult.Success(HomeContent(cached, fromCache = true, HomeIssue(failure.errorCode, correlationId)))
                    } else {
                        outcome = "failure"
                        failure
                    }
                }
            }
        } finally {
            log.debug("home_load_completed", log.safeFields(
                "correlationId" to correlationId, "result" to outcome, "durationMs" to elapsedMillis(started),
            ))
        }
    }

    private fun Exception.code() = if (this is IOException) "NETWORK" else "UNEXPECTED"
}
