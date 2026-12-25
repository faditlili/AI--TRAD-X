package com.aitradx.trading
data class PaperAccountState(val accountId:String,val currency:String,val cash:Double,val updatedAt:Long) {
 init { require(accountId.isNotBlank() && currency.isNotBlank() && cash.isFinite() && updatedAt>=0) }
}
