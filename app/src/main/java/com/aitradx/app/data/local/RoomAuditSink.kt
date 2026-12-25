package com.aitradx.app.data.local
import com.aitradx.storage.AuditRecord
import com.aitradx.storage.AuditSink
import org.json.JSONObject
class RoomAuditSink(private val dao:AuditDao):AuditSink {
 override suspend fun append(record:AuditRecord) = dao.appendChained(record)
 override suspend fun readSince(epochMillis:Long,limit:Int):List<AuditRecord> {
  require(epochMillis>=0 && limit in 1..10_000)
  return dao.since(epochMillis,limit).map { entity ->
   val json=JSONObject(entity.detailsJson)
   val details=buildMap { json.keys().forEach { key->put(key,json.optString(key)) } }
   AuditRecord(entity.id,entity.occurredAt,entity.actor,entity.action,entity.subject,details)
  }
 }
}
