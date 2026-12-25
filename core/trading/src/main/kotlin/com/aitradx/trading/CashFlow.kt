package com.aitradx.trading
enum class CashFlowType { DEPOSIT,WITHDRAWAL,REALIZED_PNL,FEES,FUNDING }
data class CashFlow(val id:String,val type:CashFlowType,val amount:Double,val currency:String,val timestamp:Long) {
 init { require(id.isNotBlank() && amount.isFinite() && currency.isNotBlank() && timestamp>=0) }
}
