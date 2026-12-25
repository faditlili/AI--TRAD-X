package com.aitradx.trading
interface PositionRepository {
 suspend fun openPositions():List<Position>
 suspend fun save(position:Position)
 suspend fun close(positionId:String,closed:ClosedPosition)
}
