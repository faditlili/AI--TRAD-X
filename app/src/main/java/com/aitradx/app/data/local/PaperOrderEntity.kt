package com.aitradx.app.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

@Entity(tableName = "paper_orders", indices = [Index(value = ["symbol", "createdAt"])])
data class PaperOrderEntity(
    @PrimaryKey val id: String,
    val symbol: String,
    val side: String,
    /** Legacy compatibility field; new calculations and presentation use quantityDecimal. */
    val quantity: Double,
    val limitPrice: Double?,
    val state: String,
    val createdAt: Long,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "'0'") val quantityDecimal: String,
    val limitPriceDecimal: String?
)
