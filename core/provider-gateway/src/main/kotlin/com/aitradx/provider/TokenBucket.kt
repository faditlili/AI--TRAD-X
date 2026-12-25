package com.aitradx.provider
class TokenBucket(private val capacity:Long,private val refillPerSecond:Long,private val nowMillis:()->Long) {
 init { require(capacity>0 && refillPerSecond>0) }
 private var tokens=capacity
 private var last=nowMillis()
 @Synchronized fun tryAcquire(amount:Long=1):Boolean {
  require(amount>0 && amount<=capacity)
  val now=nowMillis()
  if(now>last) {
   val elapsed=now-last
   val refill=(elapsed/1000)*refillPerSecond
   if(refill>0) { tokens=(tokens+refill).coerceAtMost(capacity); last+=((refill/refillPerSecond)*1000) }
   if(tokens==capacity) last=now
  }
  if(tokens<amount) return false
  tokens-=amount
  return true
 }
}
