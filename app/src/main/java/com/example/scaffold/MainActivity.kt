package com.example.scaffold

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.scaffold.datastore.InMemoryKeyValueStore
import com.example.scaffold.designsystem.ScaffoldSurface
import com.example.scaffold.designsystem.ScaffoldTheme
import com.example.scaffold.feature.home.data.HomeRepository
import com.example.scaffold.feature.home.data.KeyValueHomeLocalDataSource
import com.example.scaffold.feature.home.presentation.HomeRoute
import com.example.scaffold.feature.home.presentation.HomeViewModel
import com.example.scaffold.network.MockNetworkClient

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ScaffoldTheme {
                ScaffoldSurface {
                    val navController = rememberNavController()
                    NavHost(navController = navController, startDestination = "home") {
                        composable("home") {
                            val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModelFactory())
                            HomeRoute(homeViewModel)
                        }
                    }
                }
            }
        }
    }
}

/**
 * 首版使用手写组装根依赖，便于学习和替换；规模增大时可在此接入 Hilt/Koin，feature 无需改变。
 */
private class HomeViewModelFactory : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val local = KeyValueHomeLocalDataSource(InMemoryKeyValueStore())
        val repository = HomeRepository(MockNetworkClient(), local)
        @Suppress("UNCHECKED_CAST")
        return HomeViewModel(repository) as T
    }
}
