package com.example.scaffold.feature.home.data

import com.example.scaffold.network.NetworkClient
import com.example.scaffold.network.NetworkExecutor
import com.example.scaffold.network.NetworkRequest
import com.example.scaffold.network.NetworkResponse
import com.example.scaffold.result.AppResult
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** 业务接口和 DTO 仅属于 Home；core 不需要为新增业务添加任何方法。 */
fun interface HomeRemoteDataSource {
    suspend fun fetch(correlationId: String): AppResult<List<RemoteHomeItem>>
}

data class RemoteHomeItem(val id: String, val title: String, val subtitle: String)

/** 显式 JSON 适配器不依赖反射/生成插件；同一格式用于 Mock 响应和本地缓存。 */
internal object HomeItemJson {
    fun encode(items: List<RemoteHomeItem>): String = buildJsonArray {
        items.forEach { item ->
            add(buildJsonObject {
                put("id", item.id)
                put("title", item.title)
                put("subtitle", item.subtitle)
            })
        }
    }.toString()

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

/** 演示数据仅在 feature 内，离线开关可触发真实失败/重试/缓存分支；不访问任何域名。 */
class MockHomeNetworkClient : NetworkClient {
    private val offline = AtomicBoolean(false)
    val isOffline: Boolean get() = offline.get()
    fun setOffline(value: Boolean) { offline.set(value) }

    override suspend fun execute(request: NetworkRequest, correlationId: String): NetworkResponse {
        delay(30)
        if (offline.get()) throw IOException("Mock offline")
        if (request.path != "/home/items") return NetworkResponse(404, "")
        return NetworkResponse(200, HomeItemJson.encode(listOf(
            RemoteHomeItem("welcome", "欢迎使用脚手架", "从这里开始编写你的业务功能"),
            RemoteHomeItem("extension", "清晰的扩展点", "替换数据源即可连接真实服务"),
        )))
    }
}
