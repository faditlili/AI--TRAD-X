package com.aitradx.device
data class PowerBudget(val batteryPercent:Int?,val isCharging:Boolean?,val powerSaveMode:Boolean) {
 init { require(batteryPercent==null || batteryPercent in 0..100) }
 fun allowHeavyInference():Boolean = !powerSaveMode && (isCharging==true || batteryPercent==null || batteryPercent>=30)
}
