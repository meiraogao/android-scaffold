package com.example.scaffold.feature.home.domain

import com.example.scaffold.result.AppResult

/** ViewModel 仅依赖加载用例契约，Repository/Mock 可单独替换和测试。 */
fun interface HomeLoader {
    suspend fun load(correlationId: String): AppResult<HomeContent>
}

/** 缓存回退保留诊断信息，防止离线数据被误认为远端新数据。 */
data class HomeContent(
    val items: List<HomeItem>,
    val fromCache: Boolean = false,
    val fallbackIssue: HomeIssue? = null,
)

data class HomeIssue(val errorCode: String, val correlationId: String)
