package com.aitradx.provider

class TokenBucket(
    private val capacity: Long,
    private val refillPerSecond: Long,
    private val nowMillis: () -> Long
) {
    init {
        require(capacity > 0 && refillPerSecond > 0)
    }

    private var tokens = capacity
    private var last = nowMillis()

    @Synchronized
    fun tryAcquire(amount: Long = 1): Boolean {
        require(amount > 0 && amount <= capacity)

        val now = nowMillis()
        if (now > last) {
            // A monotonic clock is expected. Ignore backwards movement and saturate
            // arithmetic so extreme elapsed times/rates cannot wrap the bucket.
            val elapsed = runCatching { Math.subtractExact(now, last) }
                .getOrDefault(Long.MAX_VALUE)
            val wholeSeconds = elapsed / 1_000L
            if (wholeSeconds > 0) {
                val refill = if (wholeSeconds > Long.MAX_VALUE / refillPerSecond) {
                    Long.MAX_VALUE
                } else {
                    wholeSeconds * refillPerSecond
                }
                val missing = capacity - tokens
                tokens = if (refill >= missing) capacity else tokens + refill

                if (tokens == capacity) {
                    last = now
                } else {
                    // This product cannot exceed elapsed because wholeSeconds came
                    // from elapsed / 1000.
                    last += wholeSeconds * 1_000L
                }
            }
        }

        if (tokens < amount) return false
        tokens -= amount
        return true
    }
}
