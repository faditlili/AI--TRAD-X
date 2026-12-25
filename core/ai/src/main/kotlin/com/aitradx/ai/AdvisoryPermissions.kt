package com.aitradx.ai
/** This capability set intentionally contains no trading, risk or accounting mutation. */
enum class AdvisoryCapability { READ_MARKET_SNAPSHOT, EXPLAIN_SIGNAL, SUMMARIZE_NEWS }
data class AdvisoryPrincipal(val id:String,val capabilities:Set<AdvisoryCapability>)
fun AdvisoryPrincipal.mayExplain():Boolean = AdvisoryCapability.EXPLAIN_SIGNAL in capabilities
