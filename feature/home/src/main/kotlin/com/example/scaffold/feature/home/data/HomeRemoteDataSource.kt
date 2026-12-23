package com.example.scaffold.feature.home.data

import com.example.scaffold.network.NetworkExecutor
import com.example.scaffold.network.NetworkRequest
import com.example.scaffold.result.AppResult
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** 业务接口和 DTO 仅属于 Home；core 不需要为新增业务添加任何方法。 */
fun interface HomeRemoteDataSource {
    suspend fun fetch(correlationId: String): AppResult<List<RemoteHomeItem>>
}

data class RemoteHomeItem(val id: String, val title: String, val subtitle: String)

/** 显式 JSON 适配器不依赖反射/生成插件；仅用于远端响应，缓存使用独立的本地 schema。 */
internal object HomeItemJson {
    fun decode(body: String): List<RemoteHomeItem> =
        Json.parseToJsonElement(body).jsonArray.map { element ->
            val fields = element.jsonObject
            RemoteHomeItem(
                fields.getValue("id").jsonPrimitive.content,
                fields.getValue("title").jsonPrimitive.content,
                fields.getValue("subtitle").jsonPrimitive.content,
            )
        }.also { items ->
            // Compose 列表以 id 为稳定 key，空值/重复值必须在数据边界拒绝。
            require(items.all { it.id.isNotBlank() } && items.map { it.id }.distinct().size == items.size)
        }
}

class NetworkHomeRemoteDataSource(private val executor: NetworkExecutor) : HomeRemoteDataSource {
    override suspend fun fetch(correlationId: String): AppResult<List<RemoteHomeItem>> =
        executor.execute(NetworkRequest("/home/items"), correlationId, HomeItemJson::decode)
}
