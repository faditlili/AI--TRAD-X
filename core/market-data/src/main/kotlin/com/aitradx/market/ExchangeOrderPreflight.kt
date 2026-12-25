package com.aitradx.market

enum class ExecutionMode { PAPER, LIVE }

data class ExchangePreflightResult(
    val accepted: Boolean,
    val violations: List<String>,
    val rules: SymbolTradingRules? = null
)

/**
 * Fail-closed exchange-rule boundary. Live execution is not implemented.
 * Public symbol filters cannot prove account permissions or execution safety.
 */
object ExchangeOrderPreflight {
    fun check(
        snapshot: ExchangeInfoSnapshot,
        symbol: String,
        request: OrderRuleRequest,
        nowMillis: Long,
        maximumSnapshotAgeMillis: Long,
        mode: ExecutionMode = ExecutionMode.PAPER,
        liveExecutionExplicitlyEnabled: Boolean = false
        @Suppress("UNUSED_PARAMETER") liveExecutionExplicitlyEnabled: Boolean = false
    ): ExchangePreflightResult {
        if (mode == ExecutionMode.LIVE) {
            return ExchangePreflightResult(
                false,
                listOf("live execution is not implemented; account-specific validation and execution reconciliation are incomplete")
            )
        }
        if (!snapshot.isFresh(nowMillis, maximumSnapshotAgeMillis)) {
            return ExchangePreflightResult(false, listOf("exchange rules snapshot is stale"))
        }
        val rules = snapshot.symbols[symbol]
            ?: return ExchangePreflightResult(false, listOf("symbol missing from exchange rules snapshot"))
        val result = ExchangeOrderValidator.validate(rules, request)
        return ExchangePreflightResult(result.accepted, result.violations, rules)
    }
}
