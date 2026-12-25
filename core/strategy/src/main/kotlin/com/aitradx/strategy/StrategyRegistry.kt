package com.aitradx.strategy
class StrategyRegistry(entries:Map<StrategyDescriptor,Strategy>) {
 private val strategies=entries.toMap()
 fun descriptors():List<StrategyDescriptor> = strategies.keys.sortedBy{it.id}
 fun resolve(id:String):Strategy?=strategies.entries.firstOrNull{it.key.id==id}?.value
}
