package com.aitradx.app.network

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Test

class BinanceMarketStreamControllerTest {
    @Test
    fun stopImmediatelyCancelsOwnerAndAllowsCleanRestart() = runBlocking {
        val starts = AtomicInteger()
        val firstStarted = CompletableDeferred<Unit>()
        val secondStarted = CompletableDeferred<Unit>()
        val controller = BinanceMarketStreamController(
            databaseProvider = {
                when (starts.incrementAndGet()) {
                    1 -> firstStarted.complete(Unit)
                    2 -> secondStarted.complete(Unit)
                }
                awaitCancellation()
            }
        )

        controller.start()
        withTimeout(2_000) { firstStarted.await() }
        controller.start() // Repeated start must not create a second owner.
        assertEquals(1, starts.get())

        controller.stopImmediately()
        assertEquals(MarketStreamPhase.OFFLINE, controller.health.value.phase)

        controller.start()
        withTimeout(2_000) { secondStarted.await() }
        assertEquals(2, starts.get())

        controller.stop()
        assertEquals(MarketStreamPhase.OFFLINE, controller.health.value.phase)
    }

    @Test
    fun suspendStopIsIdempotentAndControllerCanStartAgain() = runBlocking {
        val starts = AtomicInteger()
        val firstStarted = CompletableDeferred<Unit>()
        val secondStarted = CompletableDeferred<Unit>()
        val controller = BinanceMarketStreamController(
            databaseProvider = {
                when (starts.incrementAndGet()) {
                    1 -> firstStarted.complete(Unit)
                    2 -> secondStarted.complete(Unit)
                }
                awaitCancellation()
            }
        )

        controller.start()
        withTimeout(2_000) { firstStarted.await() }
        controller.stop()
        controller.stop()
        assertEquals(MarketStreamPhase.OFFLINE, controller.health.value.phase)

        controller.start()
        withTimeout(2_000) { secondStarted.await() }
        controller.stop()
        assertEquals(2, starts.get())
    }
}
