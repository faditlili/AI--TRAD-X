package com.aitradx.security
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
class UnlockPolicyTest {
 @Test fun secureDefaultsRequireAuthentication() {
  assertTrue(UnlockPolicy().requireUserAuthentication)
  assertTrue(UnlockPolicy().invalidateOnBiometricEnrollment)
 }
 @Test fun negativeAuthenticationWindowIsRejected() {
  assertFailsWith<IllegalArgumentException> { UnlockPolicy(authenticationValiditySeconds=-1) }
 }
}
