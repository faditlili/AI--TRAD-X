package com.aitradx.device
enum class ThermalAction { NORMAL,REDUCE_PARALLELISM,PAUSE_BACKGROUND,UNLOAD_HEAVY_MODEL }
object ThermalPolicy { fun action(status:Int):ThermalAction=when(status) { in 0..1->ThermalAction.NORMAL; 2->ThermalAction.REDUCE_PARALLELISM; 3->ThermalAction.PAUSE_BACKGROUND; else->ThermalAction.UNLOAD_HEAVY_MODEL } }
