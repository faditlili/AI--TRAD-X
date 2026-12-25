package com.aitradx.trading
object PnlCalculator {
 fun gross(position:Position,exitPrice:Double):Double {
  require(exitPrice.isFinite() && exitPrice>0)
  val delta=if(position.side==PositionSide.LONG) exitPrice-position.entryPrice else position.entryPrice-exitPrice
  return delta*position.quantity
 }
 fun net(position:Position,exitPrice:Double,entryFee:Double,exitFee:Double):Double {
  require(entryFee.isFinite() && exitFee.isFinite() && entryFee>=0 && exitFee>=0)
  return gross(position,exitPrice)-entryFee-exitFee
 }
}
