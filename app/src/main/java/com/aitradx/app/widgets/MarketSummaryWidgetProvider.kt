package com.aitradx.app.widgets
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.aitradx.app.MainActivity
import com.aitradx.app.R
import com.aitradx.app.R
class MarketSummaryWidgetProvider:AppWidgetProvider() {
 override fun onUpdate(context:Context,manager:AppWidgetManager,ids:IntArray) {
  ids.forEach { id ->
   val intent=Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
   val pending=PendingIntent.getActivity(context,id,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   val views=RemoteViews(context.packageName,R.layout.widget_market_summary).apply {
    setTextViewText(R.id.widget_title,"AI-TRAD-X")
    setTextViewText(R.id.widget_status,"Market data not connected")
    setTextViewText(R.id.widget_mode,"Safe mode · Trading disabled")
    setOnClickPendingIntent(R.id.widget_root,pending)
   }
   manager.updateAppWidget(id,views)
  }
 }
}
