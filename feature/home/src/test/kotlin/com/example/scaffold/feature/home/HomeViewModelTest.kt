package com.example.scaffold.feature.home

import com.example.scaffold.feature.home.domain.HomeContent
import com.example.scaffold.feature.home.domain.HomeIssue
import com.example.scaffold.feature.home.domain.HomeItem
import com.example.scaffold.feature.home.domain.HomeLoader
import com.example.scaffold.feature.home.presentation.HomeStatus
import com.example.scaffold.feature.home.presentation.HomeViewModel
import com.example.scaffold.result.AppResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val item = HomeItem("latest", "latest", "")

    @Test fun loadingErrorRetryContentStateMachineKeepsDiagnosticIds() = runTest(main.dispatcher) {
        var count = 0
        val viewModel = HomeViewModel(HomeLoader {
            delay(10)
            if (++count == 1) AppResult.Failure("NETWORK", "must not display raw detail")
            else AppResult.Success(HomeContent(listOf(item)))
        })
        runCurrent()
        assertEquals(HomeStatus.LOADING, viewModel.uiState.value.status)
        advanceUntilIdle()
        val failed = viewModel.uiState.value
        assertEquals(HomeStatus.ERROR, failed.status)
        assertEquals("NETWORK", failed.errorCode)
        assertNotNull(failed.correlationId)
        viewModel.reload()
        runCurrent()
        assertEquals(HomeStatus.LOADING, viewModel.uiState.value.status)
        advanceUntilIdle()
        assertEquals(HomeStatus.CONTENT, viewModel.uiState.value.status)
        assertEquals(listOf(item), viewModel.uiState.value.items)
        assertNotEquals(failed.correlationId, viewModel.uiState.value.correlationId)
        assertEquals(null, viewModel.uiState.value.errorCode)
    }

    @Test fun unexpectedLoaderExceptionIsCaughtByUiBoundary() = runTest(main.dispatcher) {
        val viewModel = HomeViewModel(HomeLoader { throw IllegalStateException("private detail") })
        advanceUntilIdle()
        assertEquals(HomeStatus.ERROR, viewModel.uiState.value.status)
        assertEquals("UNEXPECTED", viewModel.uiState.value.errorCode)
        assertNotNull(viewModel.uiState.value.correlationId)
    }

    @Test fun cacheStateRetainsOfflineIssue() = runTest(main.dispatcher) {
        val viewModel = HomeViewModel(HomeLoader { id ->
            AppResult.Success(HomeContent(listOf(item), true, HomeIssue("TIMEOUT", id)))
        })
        advanceUntilIdle()
        assertEquals(HomeStatus.CONTENT, viewModel.uiState.value.status)
        assertTrue(viewModel.uiState.value.fromCache)
        assertEquals("TIMEOUT", viewModel.uiState.value.errorCode)
        assertNotNull(viewModel.uiState.value.correlationId)
    }

    @Test fun cancelledOldRequestCannotOverwriteNewResponseEvenWhenAdapterIgnoresCancellation() = runTest(main.dispatcher) {
        var count = 0
        val viewModel = HomeViewModel(HomeLoader {
            if (++count == 1) withContext(NonCancellable) {
                delay(100)
                AppResult.Success(HomeContent(listOf(HomeItem("old", "old", ""))))
            } else AppResult.Success(HomeContent(listOf(item)))
        })
        runCurrent()
        viewModel.reload()
        runCurrent()
        assertEquals(listOf(item), viewModel.uiState.value.items)
        advanceUntilIdle()
        assertEquals(listOf(item), viewModel.uiState.value.items)
        assertEquals(2, count)
    }

    @Test fun reloadCancelsPreviousLoadWithoutRenderingCancellationAsError() = runTest(main.dispatcher) {
        var cancelled = false
        var count = 0
        val viewModel = HomeViewModel(HomeLoader {
            if (++count == 1) {
                try { awaitCancellation() } catch (error: CancellationException) { cancelled = true; throw error }
            } else AppResult.Success(HomeContent(listOf(item)))
        })
        runCurrent()
        viewModel.reload()
        advanceUntilIdle()
        assertTrue(cancelled)
        assertEquals(HomeStatus.CONTENT, viewModel.uiState.value.status)
        assertEquals(null, viewModel.uiState.value.errorCode)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(val dispatcher: TestDispatcher = StandardTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) { Dispatchers.setMain(dispatcher) }
    override fun finished(description: Description) { Dispatchers.resetMain() }
}
