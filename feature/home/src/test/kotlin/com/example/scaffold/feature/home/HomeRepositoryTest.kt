package com.example.scaffold.feature.home

import com.example.scaffold.datastore.InMemoryKeyValueStore
import com.example.scaffold.datastore.KeyValueStore
import com.example.scaffold.feature.home.data.HomeLocalDataSource
import com.example.scaffold.feature.home.data.HomeRemoteDataSource
import com.example.scaffold.feature.home.data.HomeRepository
import com.example.scaffold.feature.home.data.KeyValueHomeLocalDataSource
import com.example.scaffold.feature.home.data.RemoteHomeItem
import com.example.scaffold.feature.home.domain.HomeContent
import com.example.scaffold.feature.home.domain.HomeItem
import com.example.scaffold.result.AppResult
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeRepositoryTest {
    private val item = HomeItem("1", "标题 \"引号\"\n中文", "包含 | 分隔符")
    private fun local() = KeyValueHomeLocalDataSource(InMemoryKeyValueStore())
    private fun failure() = HomeRemoteDataSource { AppResult.Failure("HTTP_503", "private response", correlationId = "wrong-id") }
    private fun success() = HomeRemoteDataSource { AppResult.Success(listOf(RemoteHomeItem(item.id, item.title, item.subtitle))) }

    @Test fun successIsMappedAndJsonSurvivesDataSourceRecreation() = runTest {
        val store = InMemoryKeyValueStore()
        val repository = HomeRepository(success(), KeyValueHomeLocalDataSource(store))
        val result = repository.load("trace-1") as AppResult.Success<HomeContent>
        assertEquals(listOf(item), result.value.items)
        assertFalse(result.value.fromCache)
        assertNotNull(store.read("home.items.v1", null))
        assertEquals(listOf(item), KeyValueHomeLocalDataSource(store).read(null))
    }

    @Test fun failureFallsBackToCacheAndKeepsErrorAndCurrentCorrelationId() = runTest {
        val cache = local().also { it.save(listOf(item), null) }
        val result = HomeRepository(failure(), cache).load("trace-2") as AppResult.Success<HomeContent>
        assertTrue(result.value.fromCache)
        assertEquals(listOf(item), result.value.items)
        assertEquals("HTTP_503", result.value.fallbackIssue?.errorCode)
        assertEquals("trace-2", result.value.fallbackIssue?.correlationId)
    }

    @Test fun failureWithoutCacheKeepsErrorAndAddsCurrentCorrelationId() = runTest {
        val result = HomeRepository(failure(), local()).load("trace-3") as AppResult.Failure
        assertEquals("HTTP_503", result.errorCode)
        assertEquals("trace-3", result.correlationId)
    }

    @Test fun thrownIoExceptionBecomesFailureAndCanFallBack() = runTest {
        val remote = HomeRemoteDataSource { throw IOException("raw private detail") }
        val result = HomeRepository(remote, local()).load("trace-io") as AppResult.Failure
        assertEquals("NETWORK", result.errorCode)
        assertEquals("trace-io", result.correlationId)
        assertTrue(result.cause is IOException)
        val cache = local().also { it.save(listOf(item), null) }
        assertTrue((HomeRepository(remote, cache).load("trace-cache") as AppResult.Success).value.fromCache)
    }

    @Test fun corruptCacheKeepsOriginalRemoteErrorInsteadOfCrashing() = runTest {
        val store = InMemoryKeyValueStore().also { it.write("home.items.v1", "not json", null) }
        val result = HomeRepository(failure(), KeyValueHomeLocalDataSource(store)).load("trace-corrupt") as AppResult.Failure
        assertEquals("HTTP_503", result.errorCode)
        assertEquals("trace-corrupt", result.correlationId)
    }

    @Test fun cacheWriteFailureDoesNotDiscardRemoteData() = runTest {
        val store = object : KeyValueStore {
            override suspend fun read(key: String, correlationId: String?): String? = null
            override suspend fun write(key: String, value: String, correlationId: String?) { throw IOException("disk failure") }
        }
        val result = HomeRepository(success(), KeyValueHomeLocalDataSource(store)).load("trace-write") as AppResult.Success
        assertEquals(listOf(item), result.value.items)
    }

    @Test fun cancellationNeverFallsBackToCache() = runTest {
        val cache = object : HomeLocalDataSource {
            override suspend fun read(correlationId: String?): List<HomeItem> = throw AssertionError("取消后不能读缓存")
            override suspend fun save(items: List<HomeItem>, correlationId: String?) = Unit
        }
        try {
            HomeRepository(HomeRemoteDataSource { throw CancellationException("cancelled") }, cache).load("trace-cancel")
            throw AssertionError("取消必须传播")
        } catch (cancelled: CancellationException) {
            assertEquals("cancelled", cancelled.message)
        }
    }

    @Test fun cancelledLoadDoesNotWriteCache() = runTest {
        val store = InMemoryKeyValueStore()
        // 远端已返回成功但本次加载已被取消：不能落盘，否则后续离线加载会读到一次作废的响应。
        val remote = HomeRemoteDataSource {
            currentCoroutineContext().cancel()
            AppResult.Success(listOf(RemoteHomeItem(item.id, item.title, item.subtitle)))
        }
        val job = launch { HomeRepository(remote, KeyValueHomeLocalDataSource(store)).load("trace-cancel-write") }
        job.join()
        assertTrue(job.isCancelled)
        assertNull(store.read("home.items.v1", null))
    }

    @Test fun storageOperationsReceiveTheCurrentCorrelationId() = runTest {
        val seen = mutableListOf<Pair<String, String?>>()
        val store = object : KeyValueStore {
            override suspend fun read(key: String, correlationId: String?): String? {
                seen += "read" to correlationId
                return null
            }
            override suspend fun write(key: String, value: String, correlationId: String?) {
                seen += "write" to correlationId
            }
        }
        val local = KeyValueHomeLocalDataSource(store)
        HomeRepository(success(), local).load("trace-write-id")
        HomeRepository(failure(), local).load("trace-read-id")
        assertEquals(listOf("write" to "trace-write-id", "read" to "trace-read-id"), seen)
    }

    @Test fun unexpectedAdapterExceptionIsMapped() = runTest {
        val result = HomeRepository(HomeRemoteDataSource { throw IllegalArgumentException("unexpected") }, local())
            .load("trace-unexpected") as AppResult.Failure
        assertEquals("UNEXPECTED", result.errorCode)
        assertEquals("trace-unexpected", result.correlationId)
    }
}
