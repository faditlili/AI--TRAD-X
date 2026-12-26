package com.aitradx.provider

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TokenBucketTest {
    @Test
    fun limitsRequestsAndRefills() {
        var now = 0L
        val bucket = TokenBucket(2, 1) { now }
        assertTrue(bucket.tryAcquire())
        assertTrue(bucket.tryAcquire())
        assertFalse(bucket.tryAcquire())
        now = 1_000
        assertTrue(bucket.tryAcquire())
    }

    @Test
    fun retainsSubsecondRefillTime() {
        var now = 0L
        val bucket = TokenBucket(2, 1) { now }
        bucket.tryAcquire()
        bucket.tryAcquire()
        now = 500
        assertFalse(bucket.tryAcquire())
        now = 1_000
        assertTrue(bucket.tryAcquire())
    }

    @Test
    fun ignoresClockMovingBackwards() {
        var now = 1_000L
        val bucket = TokenBucket(1, 1) { now }
        assertTrue(bucket.tryAcquire())
        now = 500
        assertFalse(bucket.tryAcquire())
        now = 2_000
        assertTrue(bucket.tryAcquire())
    }

    @Test
    fun saturatesOnExtremeElapsedTimeAndRefillRate() {
        var now = 0L
        val bucket = TokenBucket(Long.MAX_VALUE, Long.MAX_VALUE) { now }
        assertTrue(bucket.tryAcquire())
        now = Long.MAX_VALUE
        assertTrue(bucket.tryAcquire(Long.MAX_VALUE))
    }
}
