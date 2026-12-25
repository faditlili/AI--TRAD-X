package com.aitradx.storage
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
class BackupVerifierTest {
 @Test fun verifiesPayloadHash(){ val data="backup".toByteArray(); val manifest=BackupManifest(1,1,"0.1",BackupVerifier.sha256(data),true); assertTrue(BackupVerifier.verify(data,manifest)); assertFalse(BackupVerifier.verify("tampered".toByteArray(),manifest)) }
}
