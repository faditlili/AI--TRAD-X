package com.aitradx.trading
interface Ledger {
 suspend fun append(entry:TradeLedgerEntry)
 suspend fun entriesSince(timestamp:Long,limit:Int):List<TradeLedgerEntry>
}
