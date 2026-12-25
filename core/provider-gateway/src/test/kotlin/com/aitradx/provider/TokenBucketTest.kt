package com.aitradx.provider
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
class TokenBucketTest {
 @Test fun limitsRequestsAndRefills(){
  var now=0L; val bucket=TokenBucket(2,1){now}
  assertTrue(bucket.tryAcquire()); assertTrue(bucket.tryAcquire()); assertFalse(bucket.tryAcquire())
  now=1000; assertTrue(bucket.tryAcquire())
 }
 @Test fun retainsSubsecondRefillTime(){
  var now=0L; val bucket=TokenBucket(2,1){now}
  bucket.tryAcquire(); bucket.tryAcquire()
  now=500; assertFalse(bucket.tryAcquire())
  now=1000; assertTrue(bucket.tryAcquire())
 }
}
