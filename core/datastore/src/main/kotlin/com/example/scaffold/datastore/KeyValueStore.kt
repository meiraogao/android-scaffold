package com.example.scaffold.datastore

/**
 * 本地存储边界。默认实现使用内存方便示例开箱即用；正式项目可替换为 DataStore 实现，业务层无需改动。
 */
interface KeyValueStore {
    suspend fun read(key: String): String?
    suspend fun write(key: String, value: String)
}

class InMemoryKeyValueStore : KeyValueStore {
    private val values = mutableMapOf<String, String>()
    override suspend fun read(key: String): String? = values[key]
    override suspend fun write(key: String, value: String) { values[key] = value }
}
