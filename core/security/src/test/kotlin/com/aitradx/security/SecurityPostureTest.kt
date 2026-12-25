package com.aitradx.security
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
class SecurityPostureTest {
 @Test fun requiresAllCriticalControls(){ assertTrue(SecurityPosture(true,KeyProtection.TEE,true,true,false).protectedForSensitiveOperations) }
 @Test fun softwareKeyIsNotHardwareProtected(){ assertFalse(SecurityPosture(true,KeyProtection.SOFTWARE,true,true,false).protectedForSensitiveOperations) }
}
