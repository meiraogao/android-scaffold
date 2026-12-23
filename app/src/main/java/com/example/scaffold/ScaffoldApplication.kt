package com.example.scaffold

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.scaffold.common.AndroidLog
import com.example.scaffold.common.SafeLog
import com.example.scaffold.datastore.persistentKeyValueStore
import com.example.scaffold.feature.home.data.HomeRepository
import com.example.scaffold.feature.home.data.KeyValueHomeLocalDataSource
import com.example.scaffold.feature.home.data.NetworkHomeRemoteDataSource
import com.example.scaffold.feature.home.domain.HomeLoader
import com.example.scaffold.feature.home.presentation.HomeViewModel
import com.example.scaffold.network.NetworkExecutor

/** 应用级根组装点保留 store/客户端实例，缓存真实落盘，Activity/进程重建后均可读取。 */
class ScaffoldApplication : Application() {
    val container by lazy { AppContainer(this) }
}

class AppContainer(context: Context) {
    private val log: SafeLog = AndroidLog(debugEnabled = BuildConfig.DEBUG)
    private val store = persistentKeyValueStore(context, "scaffold_" + BuildConfig.BUILD_TYPE, log)
    val variantServices = VariantServices()
    private val repository = HomeRepository(
        NetworkHomeRemoteDataSource(NetworkExecutor(variantServices.client, log)),
        KeyValueHomeLocalDataSource(store),
        log,
    )
    val homeFactory: ViewModelProvider.Factory = HomeViewModelFactory(repository, log)
}

/** 只在 app 选择实现；以后接 Hilt/Koin 不需要改 feature 的依赖契约。 */
private class HomeViewModelFactory(
    private val loader: HomeLoader,
    private val log: SafeLog,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass == HomeViewModel::class.java)
        @Suppress("UNCHECKED_CAST")
        return HomeViewModel(loader, log) as T
    }
}
