package com.example.scaffold.network

/**
 * 与业务无关的传输适配器，仅定义幂等 GET；实现者负责切换 IO dispatcher、关闭响应资源。
 * 真实客户端须将 correlationId 写入双方约定的请求头，不能只放在本地日志中。
 */
fun interface NetworkClient {
    suspend fun execute(request: NetworkRequest, correlationId: String): NetworkResponse
}

/** 仅接收相对资源路径；域名、认证等配置由传输实现持有，不进入业务模型或日志。 */
data class NetworkRequest(val path: String) {
    init { require(path.startsWith("/") && !path.startsWith("//")) { "请求需要相对资源路径" } }
}

data class NetworkResponse(val statusCode: Int, val body: String)
