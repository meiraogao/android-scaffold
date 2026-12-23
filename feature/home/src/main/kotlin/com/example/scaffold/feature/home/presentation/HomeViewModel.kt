package com.example.scaffold.feature.home.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.scaffold.common.NoopLog
import com.example.scaffold.common.SafeLog
import com.example.scaffold.common.elapsedMillis
import com.example.scaffold.common.newCorrelationId
import com.example.scaffold.common.safeFields
import com.example.scaffold.feature.home.domain.HomeItem
import com.example.scaffold.feature.home.domain.HomeLoader
import com.example.scaffold.result.AppResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class HomeStatus { LOADING, CONTENT, ERROR }

data class HomeUiState(
    val status: HomeStatus = HomeStatus.LOADING,
    val items: List<HomeItem> = emptyList(),
    val errorCode: String? = null,
    val correlationId: String? = null,
    val fromCache: Boolean = false,
)

/** 同一次用户操作共用 ViewModel → Repository → 网络层的关联 ID。 */
class HomeViewModel(
    private val loader: HomeLoader,
    private val log: SafeLog = NoopLog,
) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()
    private var reloadJob: Job? = null

    init { reload() }

    /** UI 主线程调用；取消上次加载，旧响应即使忽略取消也不能覆盖最新状态。 */
    fun reload() {
        reloadJob?.cancel()
        val correlationId = newCorrelationId()
        reloadJob = viewModelScope.launch {
            val started = System.nanoTime()
            var outcome = "cancelled"
            transition(correlationId) { HomeUiState(correlationId = correlationId) }
            try {
                val result = loader.load(correlationId)
                currentCoroutineContext().ensureActive()
                when (result) {
                    is AppResult.Success -> {
                        outcome = if (result.value.fromCache) "cache" else "success"
                        transition(correlationId) {
                            HomeUiState(
                                status = HomeStatus.CONTENT,
                                items = result.value.items,
                                fromCache = result.value.fromCache,
                                errorCode = result.value.fallbackIssue?.errorCode,
                                correlationId = result.value.fallbackIssue?.correlationId ?: correlationId,
                            )
                        }
                    }
                    is AppResult.Failure -> {
                        outcome = "failure"
                        showFailure(result.copy(correlationId = correlationId))
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // 最后防线保护页面状态机；不把异常消息/后端原始文案直接显示给用户。
                currentCoroutineContext().ensureActive()
                outcome = "failure"
                log.error("home_ui_exception", log.safeFields(
                    "correlationId" to correlationId, "errorCode" to "UNEXPECTED",
                    "failureReason" to error.javaClass.simpleName,
                ), error)
                showFailure(AppResult.Failure("UNEXPECTED", "加载失败", error, correlationId))
            } finally {
                log.debug("home_ui_completed", log.safeFields(
                    "correlationId" to correlationId, "result" to outcome, "durationMs" to elapsedMillis(started),
                ))
            }
        }
    }

    private fun showFailure(failure: AppResult.Failure) {
        log.error("home_ui_failed", log.safeFields(
            "correlationId" to failure.correlationId, "errorCode" to failure.errorCode,
            "result" to "failure", "failureReason" to failure.errorCode,
        ))
        transition(failure.correlationId.orEmpty()) {
            HomeUiState(status = HomeStatus.ERROR, errorCode = failure.errorCode, correlationId = failure.correlationId)
        }
    }

    private fun transition(correlationId: String, transform: (HomeUiState) -> HomeUiState) {
        val previous = _uiState.value.status
        // update 中不写日志，避免 CAS 重试导致重复事件。
        _uiState.update(transform)
        log.debug("home_ui_state_changed", log.safeFields(
            "correlationId" to correlationId, "fromState" to previous.name, "toState" to _uiState.value.status.name,
        ))
    }
}
