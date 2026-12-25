package com.aitradx.storage
data class AuditRecord(val id:String,val occurredAt:Long,val actor:String,val action:String,
 val subject:String?,val details:Map<String,String>)
interface AuditSink {
 suspend fun append(record:AuditRecord)
 suspend fun readSince(epochMillis:Long,limit:Int):List<AuditRecord>
}
