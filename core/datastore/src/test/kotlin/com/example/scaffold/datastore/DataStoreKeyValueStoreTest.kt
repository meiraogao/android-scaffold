package com.example.scaffold.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.scaffold.common.NoopLog
import com.example.scaffold.common.SafeLog
import com.example.scaffold.result.AppResult
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** 使用真实 Preferences 文件和 IO dispatcher，不以同一个内存对象冒充重建后的持久化。 */
class DataStoreKeyValueStoreTest {
    @get:Rule val directory = TemporaryFolder()

    private class Handle(file: File, log: SafeLog = NoopLog) {
        val job = SupervisorJob()
        val store = DataStoreKeyValueStore(PreferenceDataStoreFactory.create(
            scope = CoroutineScope(job + Dispatchers.IO), produceFile = { file },
        ), log)
        suspend fun close() = job.cancelAndJoin()
    }

    private class RecordingLog : SafeLog {
        val events = mutableListOf<Pair<String, Map<String, Any?>>>()
        override fun debug(event: String, fields: Map<String, Any?>) { events += event to fields }
        override fun error(event: String, fields: Map<String, Any?>, throwable: Throwable?) { events += event to fields }
    }

    @Test fun writesAndReadsActualPreferenceFile() = runBlocking {
        val file = File(directory.root, "settings.preferences_pb")
        val handle = Handle(file)
        try {
            assertEquals(AppResult.Success(null), handle.store.readResult("missing"))
            assertEquals(AppResult.Success(Unit), handle.store.writeResult("home.items.v1", "[中文]"))
            assertEquals("[中文]", handle.store.read("home.items.v1", null))
            assertTrue(file.isFile && file.length() > 0)
        } finally { handle.close() }
    }

    @Test fun fullyRecreatedDataStoreReadsCommittedData() = runBlocking {
        val file = File(directory.root, "settings.preferences_pb")
        val first = Handle(file)
        first.store.write("home.items.v1", "persisted", null)
        first.close()
        val second = Handle(file)
        try { assertEquals("persisted", second.store.read("home.items.v1", null)) } finally { second.close() }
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
                    launch(Dispatchers.Default) { first.store.write("key-$index", "value-$index", null) }
                }
            }
        } finally { first.close() }
        val second = Handle(file)
        try {
            repeat(40) { index -> assertEquals("value-$index", second.store.read("key-$index", null)) }
        } finally { second.close() }
    }

    @Test fun diskWriteFailureIsReturnedAsAppResult() = runBlocking {
        val blocker = File(directory.root, "parent-is-file").also { it.writeText("blocked") }
        val log = RecordingLog()
        val handle = Handle(File(blocker, "settings.preferences_pb"), log)
        try {
            val result = handle.store.writeResult("key", "value", "trace-storage-failure")
            assertTrue(result is AppResult.Failure)
            assertEquals("STORAGE_IO", (result as AppResult.Failure).errorCode)
            val failure = log.events.single { it.first == "storage_completed" }.second
            assertEquals("write", failure["operation"])
            assertEquals("failure", failure["result"])
            assertEquals("trace-storage-failure", failure["correlationId"])
        } finally { handle.close() }
    }

    @Test fun storageLogsCarryCorrelationIdOnlyWhenCallerProvidesIt() = runBlocking {
        val log = RecordingLog()
        val handle = Handle(File(directory.root, "logs.preferences_pb"), log)
        try {
            handle.store.write("home.items.v1", "[]", "trace-storage")
            handle.store.read("home.items.v1", null)
            val completed = log.events.filter { it.first == "storage_completed" }
            assertEquals(2, completed.size)
            assertEquals("write", completed[0].second["operation"])
            assertEquals("trace-storage", completed[0].second["correlationId"])
            assertEquals("read", completed[1].second["operation"])
            // 调用方没给关联 ID 时不写这个字段，不伪造。
            assertFalse(completed[1].second.containsKey("correlationId"))
        } finally { handle.close() }
    }

    @Test fun cancelledWriteDoesNotTouchPreferenceFile() = runBlocking {
        val file = File(directory.root, "cancelled.preferences_pb")
        val handle = Handle(file)
        try {
            val job = launch(Dispatchers.Default) {
                // 取消已生效后再调用写入：不能留下任何落盘副作用。
                currentCoroutineContext().cancel()
                handle.store.write("home.items.v1", "should not land", "trace-cancel")
            }
            job.join()
            assertTrue(job.isCancelled)
            assertFalse(file.exists())
        } finally { handle.close() }
    }
}
