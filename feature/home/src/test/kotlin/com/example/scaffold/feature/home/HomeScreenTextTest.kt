package com.example.scaffold.feature.home

import com.example.scaffold.feature.home.presentation.errorText
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 错误态与缓存兜底态的错误文案保持资源化映射；错误码文本由页面用 R.string.error_code 单独渲染，
 * 这里锁定「已知错误码 → 专属文案，未知/空错误码 → 通用文案」的规则。
 */
class HomeScreenTextTest {
    @Test fun errorTextMapsKnownCodesAndFallsBackToGeneric() {
        assertEquals(R.string.error_network, errorText("NETWORK"))
        assertEquals(R.string.error_timeout, errorText("TIMEOUT"))
        assertEquals(R.string.error_generic, errorText("HTTP_503"))
        assertEquals(R.string.error_generic, errorText(null))
    }
}
