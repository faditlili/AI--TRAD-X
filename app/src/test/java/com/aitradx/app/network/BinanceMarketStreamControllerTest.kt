package com.aitradx.app.network

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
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
    fun staleOwnerFailureCannotOverwriteHealthAfterImmediateRestart() = runBlocking {
        val starts = AtomicInteger()
        val firstStarted = CompletableDeferred<Unit>()
        val releaseFirst = CompletableDeferred<Unit>()
        val secondStarted = CompletableDeferred<Unit>()
        val controller = BinanceMarketStreamController(
            databaseProvider = {
                when (starts.incrementAndGet()) {
                    1 -> {
                        // Simulate a non-cancellable IO callback unwinding after stop/restart.
                        withContext(NonCancellable) {
                            firstStarted.complete(Unit)
                            releaseFirst.await()
                        }
                        throw IOException("stale owner failure")
                    }
                    2 -> {
                        secondStarted.complete(Unit)
                        awaitCancellation()
                    }
                    else -> awaitCancellation()
                }
            }
        )

        controller.start()
        withTimeout(2_000) { firstStarted.await() }
        controller.stopImmediately()
        controller.start()
        withTimeout(2_000) { secondStarted.await() }
        assertEquals(MarketStreamPhase.CONNECTING, controller.health.value.phase)

        releaseFirst.complete(Unit)
        val staleWrite = withTimeoutOrNull(500) {
            controller.health.first { it.phase == MarketStreamPhase.DEGRADED }
        }
        assertEquals(null, staleWrite)
        assertEquals(MarketStreamPhase.CONNECTING, controller.health.value.phase)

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
