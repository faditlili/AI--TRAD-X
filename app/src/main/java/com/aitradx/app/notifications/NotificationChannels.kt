package com.aitradx.app.notifications
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
class NotificationChannels(context:Context) {
 private val manager=context.getSystemService(NotificationManager::class.java)
 fun create() {
  if(Build.VERSION.SDK_INT<Build.VERSION_CODES.O) return
  val channels=listOf(
   NotificationChannel(ALERTS,"Market alerts",NotificationManager.IMPORTANCE_DEFAULT).apply{description="User-configured market and price alerts"},
   NotificationChannel(SECURITY,"Security alerts",NotificationManager.IMPORTANCE_HIGH).apply{description="Vault and account security events"},
   NotificationChannel(SESSION,"Active session",NotificationManager.IMPORTANCE_LOW).apply{description="Visible status for user-started background sessions"}
  )
  manager.createNotificationChannels(channels)
 }
 companion object { const val ALERTS="market_alerts"; const val SECURITY="security_alerts"; const val SESSION="active_session" }
}
