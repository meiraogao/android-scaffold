package com.example.scaffold.common

import java.util.UUID

/** 为一次用户操作生成可贯穿日志和网络层的关联标识。 */
fun newCorrelationId(): String = UUID.randomUUID().toString()
