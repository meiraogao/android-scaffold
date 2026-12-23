package com.example.scaffold.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.scaffold.result.AppResult
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** 使用真实 Preferences 文件和 IO dispatcher，不以同一个内存对象冒充重建后的持久化。 */
class DataStoreKeyValueStoreTest {
    @get:Rule val directory = TemporaryFolder()

    private class Handle(file: File) {
        val job = SupervisorJob()
        val store = DataStoreKeyValueStore(PreferenceDataStoreFactory.create(
            scope = CoroutineScope(job + Dispatchers.IO), produceFile = { file },
        ))
        suspend fun close() = job.cancelAndJoin()
    }

    @Test fun writesAndReadsActualPreferenceFile() = runBlocking {
        val file = File(directory.root, "settings.preferences_pb")
        val handle = Handle(file)
        try {
            assertEquals(AppResult.Success(null), handle.store.readResult("missing"))
            assertEquals(AppResult.Success(Unit), handle.store.writeResult("home.items.v1", "[中文]"))
            assertEquals("[中文]", handle.store.read("home.items.v1"))
            assertTrue(file.isFile && file.length() > 0)
        } finally { handle.close() }
    }

    @Test fun fullyRecreatedDataStoreReadsCommittedData() = runBlocking {
        val file = File(directory.root, "settings.preferences_pb")
        val first = Handle(file)
        first.store.write("home.items.v1", "persisted")
        first.close()
        val second = Handle(file)
        try { assertEquals("persisted", second.store.read("home.items.v1")) } finally { second.close() }
    }

    @Test fun corruptPreferenceFileReturnsTypedFailureAndIsNotSilentlyErased() = runBlocking {
        val file = File(directory.root, "corrupt.preferences_pb").also { it.writeText("invalid protobuf") }
        val handle = Handle(file)
        try {
            val result = handle.store.readResult("home.items.v1") as AppResult.Failure
            assertEquals("STORAGE_CORRUPT", result.errorCode)
            assertEquals("invalid protobuf", file.readText())
        } finally { handle.close() }
    }

    @Test fun concurrentWritesRemainReadableAfterRecreation() = runBlocking {
        val file = File(directory.root, "parallel.preferences_pb")
        val first = Handle(file)
        try {
            coroutineScope {
                repeat(40) { index ->
                    launch(Dispatchers.Default) { first.store.write("key-$index", "value-$index") }
                }
            }
        } finally { first.close() }
        val second = Handle(file)
        try {
            repeat(40) { index -> assertEquals("value-$index", second.store.read("key-$index")) }
        } finally { second.close() }
    }

    @Test fun diskWriteFailureIsReturnedAsAppResult() = runBlocking {
        val blocker = File(directory.root, "parent-is-file").also { it.writeText("blocked") }
        val handle = Handle(File(blocker, "settings.preferences_pb"))
        try {
            val result = handle.store.writeResult("key", "value")
            assertTrue(result is AppResult.Failure)
            assertEquals("STORAGE_IO", (result as AppResult.Failure).errorCode)
        } finally { handle.close() }
    }
}
