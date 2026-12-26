package com.aitradx.app.data

import com.aitradx.app.AiTradXApplication
import com.aitradx.app.data.local.PaperOrderEntity
import com.aitradx.app.data.local.RoomPaperOrderStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Read-only presentation adapter for the encrypted, persisted paper-order ledger. */
class PaperPortfolioRepository(application: AiTradXApplication) {
    private val databaseFuture = application.database()

    suspend fun openOrders(): List<PaperOrderEntity> {
        val database = withContext(Dispatchers.IO) { databaseFuture.get() }
        return RoomPaperOrderStore(database.paperTradingDao()).openOrders()
    }
}
