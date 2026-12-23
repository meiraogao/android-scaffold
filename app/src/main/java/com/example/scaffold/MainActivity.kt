package com.example.scaffold

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.scaffold.designsystem.ScaffoldSurface
import com.example.scaffold.designsystem.ScaffoldTheme
import com.example.scaffold.feature.home.presentation.HomeRoute
import com.example.scaffold.feature.home.presentation.HomeViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val graph = (application as ScaffoldApplication).container
        setContent {
            ScaffoldTheme {
                ScaffoldSurface {
                    // 壳层统一消费系统栏/刘海/键盘安全区，feature 不重复叠加状态栏间距。
                    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                        val navController = rememberNavController()
                        NavHost(navController = navController, startDestination = "home") {
                            composable("home") {
                                val homeViewModel: HomeViewModel = viewModel(factory = graph.homeFactory)
                                var offline by remember { mutableStateOf(graph.mockClient.isOffline) }
                                HomeRoute(homeViewModel, offline) {
                                    offline = !offline
                                    graph.mockClient.setOffline(offline)
                                    homeViewModel.reload()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
