package com.aitradx.trading
data class AccountBalance(val currency:String,val available:Double,val locked:Double,val updatedAt:Long) {
 init { require(currency.isNotBlank() && available.isFinite() && locked.isFinite() && available>=0 && locked>=0 && updatedAt>=0) }
 val total:Double get()=available+locked
}
