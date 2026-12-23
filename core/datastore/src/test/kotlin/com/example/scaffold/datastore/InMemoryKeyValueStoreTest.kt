package com.example.scaffold.datastore

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class InMemoryKeyValueStoreTest {
    @Test fun concurrentWritersDoNotLoseIndependentKeys() = runTest {
        val store = InMemoryKeyValueStore()
        coroutineScope {
            repeat(200) { index -> launch(Dispatchers.Default) { store.write("key-$index", "value-$index", null) } }
        }
        repeat(200) { index -> assertEquals("value-$index", store.read("key-$index", null)) }
    }
}
