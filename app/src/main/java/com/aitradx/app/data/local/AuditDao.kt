package com.aitradx.app.data.local
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
@Dao interface AuditDao {
 @Insert suspend fun append(record:AuditEntity)
 @Query("SELECT * FROM audit_records WHERE occurredAt >= :since ORDER BY occurredAt ASC LIMIT :limit")
 suspend fun since(since:Long,limit:Int):List<AuditEntity>
 @Query("SELECT * FROM audit_records ORDER BY occurredAt DESC LIMIT :limit")
 suspend fun latest(limit:Int):List<AuditEntity>
}
