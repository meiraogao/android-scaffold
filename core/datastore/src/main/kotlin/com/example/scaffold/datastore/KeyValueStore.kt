package com.example.scaffold.datastore

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 本地存储边界；首版内存实现只存活于进程，后续可用 DataStore/Room 实现持久化。 */
interface KeyValueStore {
    suspend fun read(key: String): String?
    suspend fun write(key: String, value: String)
}

/** 所有读写经过同一把锁，允许不同 Repository 并发访问；不宣称跨进程持久化。 */
class InMemoryKeyValueStore : KeyValueStore {
    private val mutex = Mutex()
    private val values = mutableMapOf<String, String>()
    override suspend fun read(key: String): String? = mutex.withLock { values[key] }
    override suspend fun write(key: String, value: String) {
        mutex.withLock { values[key] = value }
    }
}
