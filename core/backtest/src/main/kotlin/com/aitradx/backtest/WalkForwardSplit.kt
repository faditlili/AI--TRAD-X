package com.aitradx.backtest
data class WalkForwardWindow(val trainingStart:Int,val trainingEndExclusive:Int,val testingEndExclusive:Int)
object WalkForwardSplit {
 fun create(size:Int,trainingSize:Int,testingSize:Int,stepSize:Int):List<WalkForwardWindow> {
  require(size>0 && trainingSize>0 && testingSize>0 && stepSize>0)
  val out=mutableListOf<WalkForwardWindow>(); var start=0
  while(start+trainingSize+testingSize<=size){out+=WalkForwardWindow(start,start+trainingSize,start+trainingSize+testingSize);start+=stepSize}
  return out
 }
}
