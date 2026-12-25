package com.aitradx.common
fun interface EpochClock { fun nowMillis():Long }
object SystemEpochClock:EpochClock { override fun nowMillis()=System.currentTimeMillis() }
