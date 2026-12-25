package com.aitradx.app
import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
class MainActivity:Activity() {
 override fun onCreate(savedInstanceState:Bundle?) {
  super.onCreate(savedInstanceState)
  val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER; setPadding(32,32,32,32) }
  root.addView(TextView(this).apply { text="AI-TRAD-X"; textSize=28f; gravity=Gravity.CENTER })
  root.addView(TextView(this).apply { text="Local-first quantitative trading foundation\nTrading is disabled by default."; textSize=16f; gravity=Gravity.CENTER; setPadding(0,20,0,0) })
  setContentView(root)
 }
}
