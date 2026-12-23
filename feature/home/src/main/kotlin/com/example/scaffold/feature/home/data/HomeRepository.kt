package com.example.scaffold.feature.home.data

import com.example.scaffold.common.NoopLog
import com.example.scaffold.common.SafeLog
import com.example.scaffold.common.newCorrelationId
import com.example.scaffold.datastore.KeyValueStore
import com.example.scaffold.feature.home.domain.HomeItem
import com.example.scaffold.network.NetworkClient
import com.example.scaffold.result.AppResult

interface HomeLocalDataSource {
    suspend fun read(): List<HomeItem>
    suspend fun save(items: List<HomeItem>)
}

/** 使用通用键值存储保存最小缓存，真实项目可以在此替换为 Room/DataStore 结构化实现。 */
class KeyValueHomeLocalDataSource(private val store: KeyValueStore) : HomeLocalDataSource {
    private var memoryCache: List<HomeItem> = emptyList()
    override suspend fun read(): List<HomeItem> = memoryCache.ifEmpty {
        if (store.read("home.cached") == "true") memoryCache else emptyList()
    }
    override suspend fun save(items: List<HomeItem>) {
        memoryCache = items
        store.write("home.cached", "true")
    }
}

class HomeRepository(
    private val remote: NetworkClient,
    private val local: HomeLocalDataSource,
    private val log: SafeLog = NoopLog,
) {
    suspend fun load(): AppResult<List<HomeItem>> {
        val correlationId = newCorrelationId()
        return when (val result = remote.getHomeItems(correlationId)) {
            is AppResult.Success -> {
                val items = result.value.map { HomeItem(it.id, it.title, it.subtitle) }
                local.save(items)
                log.debug("home_repository_completed", mapOf("correlationId" to correlationId, "source" to "remote"))
                AppResult.Success(items)
            }
            is AppResult.Failure -> {
                val cached = local.read()
                if (cached.isNotEmpty()) {
                    log.debug("home_repository_fallback_cache", mapOf("correlationId" to correlationId, "count" to cached.size))
                    AppResult.Success(cached)
                } else result
            }
        }
    }
}
