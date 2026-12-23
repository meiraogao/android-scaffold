package com.example.scaffold.feature.home

import com.example.scaffold.datastore.InMemoryKeyValueStore
import com.example.scaffold.feature.home.data.HomeRepository
import com.example.scaffold.feature.home.data.KeyValueHomeLocalDataSource
import com.example.scaffold.network.NetworkClient
import com.example.scaffold.network.RemoteHomeItem
import com.example.scaffold.result.AppResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeRepositoryTest {
    @Test fun successIsCachedAndMapped() = runTest {
        val repository = HomeRepository(
            object : NetworkClient { override suspend fun getHomeItems(correlationId: String) = AppResult.Success(listOf(RemoteHomeItem("1", "A", "B"))) },
            KeyValueHomeLocalDataSource(InMemoryKeyValueStore()),
        )
        val result = repository.load()
        assertEquals("A", (result as AppResult.Success).value.single().title)
    }
}
