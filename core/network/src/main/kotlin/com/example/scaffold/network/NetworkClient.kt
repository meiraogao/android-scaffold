package com.example.scaffold.network

import com.example.scaffold.common.NoopLog
import com.example.scaffold.common.SafeLog
import com.example.scaffold.result.AppResult
import kotlinx.coroutines.delay

/**
 * 网络边界只暴露业务无关的请求方法；替换 Mock 时实现此接口即可接入 Retrofit/Ktor。
 */
interface NetworkClient {
    suspend fun getHomeItems(correlationId: String): AppResult<List<RemoteHomeItem>>
}

data class RemoteHomeItem(val id: String, val title: String, val subtitle: String)

/** 可重复运行的本地 Mock，演示网络结果封装及链路日志，不写死真实域名。 */
class MockNetworkClient(private val log: SafeLog = NoopLog) : NetworkClient {
    override suspend fun getHomeItems(correlationId: String): AppResult<List<RemoteHomeItem>> {
        log.debug("home_request_started", mapOf("correlationId" to correlationId, "operation" to "getHomeItems"))
        delay(30)
        val items = listOf(
            RemoteHomeItem("welcome", "欢迎使用脚手架", "从这里开始编写你的业务功能"),
            RemoteHomeItem("extension", "清晰的扩展点", "替换数据源即可连接真实服务"),
        )
        log.debug("home_request_succeeded", mapOf("correlationId" to correlationId, "count" to items.size))
        return AppResult.Success(items)
    }
}
