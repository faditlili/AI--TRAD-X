package com.aitradx.app.data.local
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
@Dao interface PaperTradingDao {
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun upsert(order:PaperOrderEntity)
 @Query("SELECT * FROM paper_orders WHERE state NOT IN ('FILLED','CANCELLED','REJECTED') ORDER BY createdAt ASC")
 suspend fun openOrders():List<PaperOrderEntity>
 @Query("SELECT * FROM paper_orders WHERE id=:id LIMIT 1")
 suspend fun find(id:String):PaperOrderEntity?
}
