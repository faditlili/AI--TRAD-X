package com.aitradx.provider
import kotlin.test.Test
import kotlin.test.assertFailsWith
class ProviderConfigTest {
 @Test fun rejectsPlainHttp(){ assertFailsWith<IllegalArgumentException>{ProviderConfig("p","http://example.com","m",true,1000)} }
}
