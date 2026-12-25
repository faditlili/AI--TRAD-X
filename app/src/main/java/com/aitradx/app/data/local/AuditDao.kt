package com.aitradx.app.data.local
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import com.aitradx.storage.AuditChain
import com.aitradx.storage.AuditRecord
import com.aitradx.storage.AuditRecordSanitizer
import org.json.JSONObject

@Dao interface AuditDao {
 @Insert suspend fun append(record:AuditEntity)
 @Query("SELECT * FROM audit_records WHERE occurredAt >= :since ORDER BY occurredAt ASC LIMIT :limit")
 suspend fun since(since:Long,limit:Int):List<AuditEntity>
 @Query("SELECT * FROM audit_records ORDER BY occurredAt DESC LIMIT :limit")
 suspend fun latest(limit:Int):List<AuditEntity>

 @Transaction
 suspend fun appendChained(record:AuditRecord) {
  val safe=AuditRecordSanitizer.sanitize(record)
  val previous=latest(1).firstOrNull()?.recordHash.orEmpty()
  val hash=AuditChain.hash(previous,safe)
  append(AuditEntity(safe.id,safe.occurredAt,safe.actor,safe.action,safe.subject,JSONObject(safe.details).toString(),previous,hash))
 }
}
