package com.aitradx.trading
enum class LedgerEvent { DEPOSIT,WITHDRAWAL,OPEN_POSITION,CLOSE_POSITION,FEE,FUNDING,ADJUSTMENT }
data class TradeLedgerEntry(val id:String,val timestamp:Long,val event:LedgerEvent,val amount:Double,val reference:String?) {
 init { require(id.isNotBlank() && timestamp>=0 && amount.isFinite()) }
}
