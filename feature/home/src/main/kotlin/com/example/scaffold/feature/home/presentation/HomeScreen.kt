package com.example.scaffold.feature.home.presentation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.scaffold.feature.home.R
import com.example.scaffold.ui.LoadingContent

@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    offlineSimulation: Boolean = false,
    onToggleOffline: (() -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(state, viewModel::reload, offlineSimulation, onToggleOffline)
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    onRetry: () -> Unit,
    offlineSimulation: Boolean = false,
    onToggleOffline: (() -> Unit)? = null,
) {
    Column(Modifier.fillMaxSize()) {
        if (onToggleOffline != null) {
            TextButton(onClick = onToggleOffline, modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(stringResource(if (offlineSimulation) R.string.mock_go_online else R.string.mock_go_offline))
            }
        }
        when (state.status) {
            HomeStatus.LOADING -> LoadingContent(Modifier.weight(1f))
            HomeStatus.ERROR -> Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, androidx.compose.ui.Alignment.CenterVertically),
            ) {
                Text(stringResource(errorText(state.errorCode)))
                CorrelationInfo(state.correlationId)
                Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
            }
            HomeStatus.CONTENT -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { Text(stringResource(R.string.home_title), style = MaterialTheme.typography.headlineMedium) }
                if (state.fromCache) {
                    item {
                        Column {
                            Text(stringResource(R.string.cached_content_notice))
                            CorrelationInfo(state.correlationId)
                            Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
                        }
                    }
                }
                items(state.items, key = { it.id }) { item ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium)
                            Text(item.subtitle, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CorrelationInfo(correlationId: String?) {
    correlationId?.let { id ->
        SelectionContainer { Text(stringResource(R.string.correlation_id, id), style = MaterialTheme.typography.bodySmall) }
    }
}

@StringRes
private fun errorText(errorCode: String?): Int = when (errorCode) {
    "NETWORK" -> R.string.error_network
    "TIMEOUT" -> R.string.error_timeout
    else -> R.string.error_generic
}
