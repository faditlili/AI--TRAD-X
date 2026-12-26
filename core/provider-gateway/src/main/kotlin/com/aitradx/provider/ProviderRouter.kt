package com.aitradx.provider

class ProviderRouter(private val policy: ProviderSelectionPolicy) {
    fun select(
        configs: List<ProviderConfig>,
        health: List<ProviderHealth>,
        nowMillis: Long = System.currentTimeMillis()
    ): ProviderConfig? {
        if (!policy.allowRemote || nowMillis < 0) return null

        val healthById = health.groupBy { it.providerId }
        val configCounts = configs.groupingBy { it.id }.eachCount()

        return configs.asSequence()
            .filter { it.enabled }
            .filter { configCounts[it.id] == 1 }
            .filter { it.timeoutMillis <= policy.maxLatencyMillis }
            .mapNotNull { config ->
                val entries = healthById[config.id] ?: return@mapNotNull null
                // Conflicting duplicate health reports are ambiguous: fail closed.
                if (entries.size != 1) return@mapNotNull null
                val report = entries.single()
                if (report.availability != ProviderAvailability.HEALTHY) return@mapNotNull null
                if (report.failureRate > policy.maxFailureRate) return@mapNotNull null

                val latency = report.latencyMillis ?: return@mapNotNull null
                if (latency > policy.maxLatencyMillis) return@mapNotNull null

                // Reject future-dated and stale health observations.
                if (report.observedAt > nowMillis) return@mapNotNull null
                if (nowMillis - report.observedAt > policy.maxHealthAgeMillis) return@mapNotNull null

                config to latency
            }
            .sortedWith(compareBy<Pair<ProviderConfig, Long>> { it.second }.thenBy { it.first.id })
            .map { it.first }
            .firstOrNull()
    }
}
