package com.aitradx.common
sealed interface DomainResult<out T> {
 data class Success<T>(val value:T):DomainResult<T>
 data class Failure(val code:String,val message:String,val cause:Throwable?=null):DomainResult<Nothing>
}
