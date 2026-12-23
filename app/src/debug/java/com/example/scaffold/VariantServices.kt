package com.example.scaffold

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.scaffold.feature.home.presentation.HomeRoute
import com.example.scaffold.feature.home.presentation.HomeViewModel
import com.example.scaffold.network.NetworkClient
import com.example.scaffold.network.NetworkRequest
import com.example.scaffold.network.NetworkResponse
import com.example.scaffold.network.OkHttpNetworkClient
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay

/** Debug 无配置时可运行样例；配置 HTTPS 服务后直接使用真实 OkHttp，自动隐藏离线开关。 */
class VariantServices {
    val offlineClient = if (BuildConfig.API_BASE_URL.isBlank()) MockHomeNetworkClient() else null
    val client: NetworkClient = offlineClient ?: OkHttpNetworkClient(BuildConfig.API_BASE_URL)
}

@Composable
fun VariantHomeRoute(services: VariantServices, viewModel: HomeViewModel) {
    Column(Modifier.fillMaxSize()) {
        services.offlineClient?.let { client ->
            var offline by remember { mutableStateOf(client.isOffline) }
            TextButton(onClick = {
                offline = !offline
                client.setOffline(offline)
                viewModel.reload()
            }) {
                Text(stringResource(if (offline) R.string.mock_go_online else R.string.mock_go_offline))
            }
        }
        HomeRoute(viewModel)
    }
}

/** 此类和所有样例常量只编译进入 Debug，不放入 feature/main 或发布变体。 */
class MockHomeNetworkClient : NetworkClient {
    private val offline = AtomicBoolean(false)
    val isOffline: Boolean get() = offline.get()
    fun setOffline(value: Boolean) { offline.set(value) }

    override suspend fun execute(request: NetworkRequest, correlationId: String): NetworkResponse {
        delay(30)
        if (offline.get()) throw IOException("Mock offline")
        if (request.path != "/home/items") return NetworkResponse(404, "")
        return NetworkResponse(200, """[{"id":"welcome","title":"欢迎使用脚手架","subtitle":"从这里开始编写业务功能"},{"id":"extension","title":"清晰的扩展点","subtitle":"替换数据源即可连接真实服务"}]""")
    }
}
