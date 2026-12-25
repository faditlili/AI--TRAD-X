package com.aitradx.market

enum class ExecutionMode { PAPER, LIVE }

data class ExchangePreflightResult(
    val accepted: Boolean,
    val violations: List<String>,
    val rules: SymbolTradingRules? = null
)

/**
 * Fail-closed exchange-rule boundary. Live orders require an explicit runtime
 * opt-in AND complete validation of every exchange filter; this project keeps
 * live execution disabled until account-specific filters are implemented.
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
    ): ExchangePreflightResult {
        if (!snapshot.isFresh(nowMillis, maximumSnapshotAgeMillis)) {
            return ExchangePreflightResult(false, listOf("exchange rules snapshot is stale"))
        }
        val rules = snapshot.symbols[symbol]
            ?: return ExchangePreflightResult(false, listOf("symbol missing from exchange rules snapshot"))
        if (mode == ExecutionMode.LIVE) {
            if (!liveExecutionExplicitlyEnabled) {
                return ExchangePreflightResult(false, listOf("live execution is disabled"))
            }
            if (!rules.liveOrderValidationComplete) {
                return ExchangePreflightResult(
                    false,
                    listOf("live validation incomplete: ${rules.unverifiedFilterTypes.sorted().joinToString()}"),
                    rules
                )
            }
        }
        val result = ExchangeOrderValidator.validate(rules, request)
        return ExchangePreflightResult(result.accepted, result.violations, rules)
    }
}
