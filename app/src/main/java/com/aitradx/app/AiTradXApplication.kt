package com.aitradx.app

import android.app.Application
import com.aitradx.app.data.local.AiTradXDatabase
import com.aitradx.app.data.local.EncryptedDatabaseFactory
import com.aitradx.app.data.local.EncryptedDatabaseHandle
import com.aitradx.app.data.local.RoomProviderQuotaReservationStore
import com.aitradx.app.data.sync.MarketDataSyncScheduler
import com.aitradx.app.security.DatabaseKeyVault
import com.aitradx.provider.ProviderQuotaReservationStore
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking

class AiTradXApplication : Application() {
    private val databaseExecutor = Executors.newSingleThreadExecutor()
    private val databaseFuture = CompletableFuture<AiTradXDatabase>()
    @Volatile private var databaseHandle: EncryptedDatabaseHandle? = null

    override fun onCreate() {
        super.onCreate()
        MarketDataSyncScheduler.enqueue(this)
        databaseExecutor.execute {
            runCatching {
                runBlocking {
                    val handle = EncryptedDatabaseFactory(this@AiTradXApplication)
                        .open(DatabaseKeyVault(this@AiTradXApplication))
                    // A reservation surviving process death is ambiguous, not refundable.
                    handle.database.providerQuotaReservationDao()
                        .markPendingAmbiguous(System.currentTimeMillis())
                    handle
                }
            }.onSuccess { handle ->
                databaseHandle = handle
                databaseFuture.complete(handle.database)
            }.onFailure { error ->
                databaseFuture.completeExceptionally(error)
            }
        }
    }

    fun database(): CompletableFuture<AiTradXDatabase> = databaseFuture

    /** Resolve the durable quota store only after encrypted database initialization succeeds. */
    fun providerQuotaStore(): CompletableFuture<ProviderQuotaReservationStore> =
        databaseFuture.thenApply { db ->
            RoomProviderQuotaReservationStore(db.providerQuotaReservationDao())
        }

    override fun onTerminate() {
        databaseHandle?.close()
        databaseExecutor.shutdown()
        super.onTerminate()
    }
}
