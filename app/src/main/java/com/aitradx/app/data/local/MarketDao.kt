package com.aitradx.app.data.local
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
@Dao interface MarketDao {
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun upsertCandles(items:List<CandleEntity>)
 @Query("SELECT * FROM candles WHERE symbol=:symbol AND interval=:interval AND openTime >= :fromTime ORDER BY openTime ASC LIMIT :limit")
 suspend fun candlesSince(symbol:String,interval:String,fromTime:Long,limit:Int):List<CandleEntity>
 @Query("SELECT * FROM candles WHERE symbol=:symbol AND interval=:interval AND openTime >= :fromTime AND openTime < :toTime ORDER BY openTime ASC")
 suspend fun candlesRange(symbol:String,interval:String,fromTime:Long,toTime:Long):List<CandleEntity>
 @Query("SELECT * FROM candles WHERE symbol=:symbol AND interval=:interval AND isClosed=1 ORDER BY openTime DESC LIMIT :limit")
 suspend fun latestClosedCandles(symbol:String,interval:String,limit:Int):List<CandleEntity>
 @Query("SELECT MAX(openTime) FROM candles WHERE symbol=:symbol AND interval=:interval AND isClosed=1")
 suspend fun lastClosedOpenTime(symbol:String,interval:String):Long?
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun saveCheckpoint(checkpoint:MarketCheckpointEntity)
 @Query("SELECT * FROM market_checkpoints WHERE symbol=:symbol AND interval=:interval LIMIT 1")
 suspend fun checkpoint(symbol:String,interval:String):MarketCheckpointEntity?
 @Query("DELETE FROM candles WHERE closeTime < :beforeTime")
 suspend fun deleteOlderThan(beforeTime:Long):Int
}
