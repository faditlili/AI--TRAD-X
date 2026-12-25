package com.aitradx.app.data.local
import com.aitradx.storage.AuditChain
import com.aitradx.storage.AuditRecord
import com.aitradx.storage.AuditSink
import org.json.JSONObject
class RoomAuditSink(private val dao:AuditDao):AuditSink {
 override suspend fun append(record:AuditRecord) {
  val previous=dao.latest(1).firstOrNull()?.recordHash.orEmpty()
  val sanitized=record.copy(details=record.details.mapValues{it.value.take(2048)})
  val hash=AuditChain.hash(previous,sanitized)
  dao.append(AuditEntity(sanitized.id,sanitized.occurredAt,sanitized.actor,sanitized.action,sanitized.subject,JSONObject(sanitized.details).toString(),previous,hash))
 }
 override suspend fun readSince(epochMillis:Long,limit:Int):List<AuditRecord> {
  require(epochMillis>=0 && limit in 1..10_000)
  return dao.since(epochMillis,limit).map { entity ->
   val json=JSONObject(entity.detailsJson)
   val details=buildMap { json.keys().forEach { key->put(key,json.optString(key)) } }
   AuditRecord(entity.id,entity.occurredAt,entity.actor,entity.action,entity.subject,details)
  }
 }
}
