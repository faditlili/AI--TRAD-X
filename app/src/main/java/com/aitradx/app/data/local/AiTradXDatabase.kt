package com.aitradx.app.data.local
import androidx.room3.Database
import androidx.room3.RoomDatabase
@Database(
 entities=[CandleEntity::class,AuditEntity::class,PaperOrderEntity::class,MarketCheckpointEntity::class],
 version=2,
 exportSchema=true
)
abstract class AiTradXDatabase:RoomDatabase() {
 abstract fun marketDao():MarketDao
 abstract fun auditDao():AuditDao
 abstract fun paperTradingDao():PaperTradingDao
}
