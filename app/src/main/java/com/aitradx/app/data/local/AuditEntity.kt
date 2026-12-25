package com.aitradx.app.data.local
import androidx.room3.Entity
import androidx.room3.Index
@Entity(tableName="audit_records",indices=[Index(value=["occurredAt"])])
data class AuditEntity(
 @androidx.room3.PrimaryKey val id:String,
 val occurredAt:Long,val actor:String,val action:String,val subject:String?,
 val detailsJson:String,val previousHash:String,val recordHash:String
)
