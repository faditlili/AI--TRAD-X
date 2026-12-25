package com.aitradx.storage
object AuditVerifier {
 fun verify(records:List<AuditRecord>,hashes:List<String>):Boolean {
  if(records.size!=hashes.size) return false
  var previous=""
  records.indices.forEach { i ->
   val calculated=AuditChain.hash(previous,records[i])
   if(!calculated.equals(hashes[i],ignoreCase=true)) return false
   previous=calculated
  }
  return true
 }
}
