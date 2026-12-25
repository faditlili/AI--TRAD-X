package com.aitradx.storage
data class SchemaMigration(val fromVersion:Int,val toVersion:Int,val id:String) {
 init { require(fromVersion>=0 && toVersion==fromVersion+1 && id.isNotBlank()) }
}
interface MigrationRegistry { fun migrations():List<SchemaMigration> }
