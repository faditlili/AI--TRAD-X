package com.aitradx.app
import android.app.Application
import com.aitradx.app.data.local.AiTradXDatabase
import com.aitradx.app.data.local.EncryptedDatabaseFactory
import com.aitradx.app.data.local.EncryptedDatabaseHandle
import com.aitradx.app.data.sync.MarketDataSyncScheduler
import com.aitradx.app.security.DatabaseKeyVault
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking

class AiTradXApplication:Application() {
 private val databaseExecutor=Executors.newSingleThreadExecutor()
 private val databaseFuture=CompletableFuture<AiTradXDatabase>()
 @Volatile private var databaseHandle:EncryptedDatabaseHandle?=null

 override fun onCreate() {
  super.onCreate()
  MarketDataSyncScheduler.enqueue(this)
  databaseExecutor.execute {
   runCatching {
    // Database initialization runs on this dedicated background executor, never the main thread.
    runBlocking { EncryptedDatabaseFactory(this@AiTradXApplication).open(DatabaseKeyVault(this@AiTradXApplication)) }
   }.onSuccess { handle ->
    databaseHandle=handle
    databaseFuture.complete(handle.database)
   }.onFailure { error ->
    databaseFuture.completeExceptionally(error)
   }
  }
 }

 fun database():CompletableFuture<AiTradXDatabase> = databaseFuture

 override fun onTerminate() {
  databaseHandle?.close()
  databaseExecutor.shutdown()
  super.onTerminate()
 }
}
