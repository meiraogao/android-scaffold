package com.example.scaffold.feature.home.data

import com.example.scaffold.feature.home.domain.HomeItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * home.items.v1 的本地 schema，独立于远端 DTO；服务端字段变更不会隐式改变缓存。
 * 修改本地 schema 时须迁移或提升缓存键版本，现有 id/title/subtitle 保持向后兼容。
 */
internal object HomeCacheJson {
    fun encode(items: List<HomeItem>): String = buildJsonArray {
        items.forEach { item ->
            add(buildJsonObject {
                put("id", item.id)
                put("title", item.title)
                put("subtitle", item.subtitle)
            })
        }
    }.toString()

    fun decode(body: String): List<HomeItem> = Json.parseToJsonElement(body).jsonArray.map { element ->
        val fields = element.jsonObject
        HomeItem(
            fields.getValue("id").jsonPrimitive.content,
            fields.getValue("title").jsonPrimitive.content,
            fields.getValue("subtitle").jsonPrimitive.content,
        )
    }.also { items ->
        require(items.all { it.id.isNotBlank() } && items.map { it.id }.distinct().size == items.size)
    }
}
