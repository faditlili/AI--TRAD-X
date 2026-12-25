package com.aitradx.security
import kotlin.test.Test
import kotlin.test.assertFalse
class SecretRedactorTest {
 @Test fun removesApiKeyValue(){ assertFalse(SecretRedactor.redact("api_key=secret123").contains("secret123")) }
 @Test fun removesColonDelimitedAuthorization(){ assertFalse(SecretRedactor.redact("Authorization: BearerToken123").contains("BearerToken123")) }
}
