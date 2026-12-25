package com.aitradx.security
import kotlin.test.Test
import kotlin.test.assertFalse
class SecretRedactorTest {
 @Test fun removesApiKeyValue(){ assertFalse(SecretRedactor.redact("api_key=secret123").contains("secret123")) }
}
