package com.example.scaffold.network

/** 仅表达幂等 GET；写操作需独立设计幂等键与重试策略，不直接套用此执行器。 */
fun interface NetworkClient {
    suspend fun execute(request: NetworkRequest, correlationId: String): NetworkResponse
}

/** 相对资源路径与 query 分开，防止调用方覆盖服务地址；headers 从不写入日志。 */
data class NetworkRequest(
    val path: String,
    val query: Map<String, String> = emptyMap(),
    val headers: Map<String, String> = emptyMap(),
) {
    init {
        require(path.startsWith("/") && !path.startsWith("//") && path.none { it in "\\?#" }) {
            "请求需要不含 query/fragment 的相对资源路径"
        }
    }
}

data class NetworkResponse(
    val statusCode: Int,
    val body: String,
    val headers: Map<String, String> = emptyMap(),
) {
    fun header(name: String): String? = headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
}

/** 未配置的发布包显式失败，而不是悄悄返回样例数据。 */
class NetworkConfigurationException : IllegalStateException("服务地址尚未配置")

class UnconfiguredNetworkClient : NetworkClient {
    override suspend fun execute(request: NetworkRequest, correlationId: String): NetworkResponse =
        throw NetworkConfigurationException()
}
