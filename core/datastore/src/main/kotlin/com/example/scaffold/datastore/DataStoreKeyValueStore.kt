package com.example.scaffold.datastore

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.scaffold.common.NoopLog
import com.example.scaffold.common.SafeLog
import com.example.scaffold.common.elapsedMillis
import com.example.scaffold.common.safeFields
import com.example.scaffold.result.AppResult
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class KeyValueStoreException(val errorCode: String, cause: Exception) : IOException("本地存储操作失败", cause)

/**
 * DataStore 的事务写入保证磁盘原子性；Mutex 使本实例的读写也遵循串行约束。
 * 不把损坏文件悄悄重置为空：保留文件并返回类型化错误，由仓库决定兜底/重建策略。
 */
class DataStoreKeyValueStore(
    private val dataStore: DataStore<Preferences>,
    private val log: SafeLog = NoopLog,
) : KeyValueStore {
    private val mutex = Mutex()

    override suspend fun read(key: String): String? = access("read") {
        mutex.withLock { dataStore.data.first()[stringPreferencesKey(key)] }
    }

    override suspend fun write(key: String, value: String) {
        access("write") { mutex.withLock { dataStore.edit { it[stringPreferencesKey(key)] = value }; Unit } }
    }

    private suspend fun <T> access(operation: String, block: suspend () -> T): T {
        val started = System.nanoTime()
        try {
            return block().also {
                log.debug("storage_completed", log.safeFields(
                    "operation" to operation, "result" to "success", "durationMs" to elapsedMillis(started),
                ))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val code = when (error) {
                is CorruptionException -> "STORAGE_CORRUPT"
                is IOException -> "STORAGE_IO"
                else -> "STORAGE_UNEXPECTED"
            }
            // KeyValueStore 不传关联 ID，不伪造；调用方 Repository 记录带操作 ID 的失败与异常栈。
            log.error("storage_completed", log.safeFields(
                "operation" to operation, "result" to "failure", "errorCode" to code,
                "failureReason" to error.javaClass.simpleName, "durationMs" to elapsedMillis(started),
            ))
            throw KeyValueStoreException(code, error)
        }
    }
}

/**
 * 应用上下文 + 文件路径单例，避免对同一文件创建多个活动 DataStore。
 * name 由构建类型区分，可防止调试数据复用于发布包；禁止将用户输入直接作为文件名。
 */
fun persistentKeyValueStore(context: Context, name: String = "scaffold", log: SafeLog = NoopLog): KeyValueStore {
    require(name.matches(Regex("[a-zA-Z0-9_-]+")))
    val file = context.applicationContext.preferencesDataStoreFile(name)
    return DataStoreKeyValueStore(PreferenceStores.get(file), log)
}

private object PreferenceStores {
    private val stores = mutableMapOf<String, DataStore<Preferences>>()
    @Synchronized fun get(file: File): DataStore<Preferences> =
        stores.getOrPut(file.absolutePath) { PreferenceDataStoreFactory.create { file } }
}

/** 保持原接口兼容；希望直接消费 AppResult 的调用者可使用这两个扩展，取消不转成失败。 */
suspend fun KeyValueStore.readResult(key: String): AppResult<String?> = storeResult { read(key) }
suspend fun KeyValueStore.writeResult(key: String, value: String): AppResult<Unit> = storeResult { write(key, value) }

private suspend fun <T> storeResult(block: suspend () -> T): AppResult<T> = try {
    AppResult.Success(block())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: KeyValueStoreException) {
    AppResult.Failure(error.errorCode, "本地存储暂不可用", error)
} catch (error: Exception) {
    AppResult.Failure("STORAGE_UNEXPECTED", "本地存储暂不可用", error)
}
