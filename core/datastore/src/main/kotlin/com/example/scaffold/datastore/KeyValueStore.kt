package com.example.scaffold.datastore

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 本地存储边界；app 默认注入 DataStore；内存实现仅供测试或明确的临时状态。 */
interface KeyValueStore {
    /**
     * correlationId 是调用方本次用户操作的关联 ID，只用于把存储日志串到同一次操作上；
     * 调用方拿不到就传 null，实现不得伪造，也不得把它写进存储内容。
     */
    suspend fun read(key: String, correlationId: String? = null): String?
    suspend fun write(key: String, value: String, correlationId: String? = null)
}

/** 所有读写经过同一把锁，允许不同 Repository 并发访问；不宣称跨进程持久化。 */
class InMemoryKeyValueStore : KeyValueStore {
    private val mutex = Mutex()
    private val values = mutableMapOf<String, String>()
    // 内存实现不产生日志，correlationId 仅保持与接口一致，忽略即可。
    override suspend fun read(key: String, correlationId: String?): String? = mutex.withLock { values[key] }
    override suspend fun write(key: String, value: String, correlationId: String?) {
        mutex.withLock { values[key] = value }
    }
}
