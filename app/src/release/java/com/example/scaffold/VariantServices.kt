package com.example.scaffold

import androidx.compose.runtime.Composable
import com.example.scaffold.feature.home.presentation.HomeRoute
import com.example.scaffold.feature.home.presentation.HomeViewModel
import com.example.scaffold.network.NetworkClient
import com.example.scaffold.network.OkHttpNetworkClient
import com.example.scaffold.network.UnconfiguredNetworkClient

/** 发布包必须显式配置服务；空配置返回 NETWORK_NOT_CONFIGURED，永不返回样例数据。 */
class VariantServices {
    val client: NetworkClient = if (BuildConfig.API_BASE_URL.isBlank()) {
        UnconfiguredNetworkClient()
    } else {
        OkHttpNetworkClient(BuildConfig.API_BASE_URL)
    }
}

@Composable
fun VariantHomeRoute(services: VariantServices, viewModel: HomeViewModel) {
    HomeRoute(viewModel)
}
