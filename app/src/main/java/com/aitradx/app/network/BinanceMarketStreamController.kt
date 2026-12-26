package com.aitradx.app.network

import com.aitradx.app.data.local.AiTradXDatabase
import com.aitradx.app.data.local.RoomMarketDataSyncPersistence
import com.aitradx.market.Candle
import com.aitradx.market.CandleInterval
import com.aitradx.market.CandleMappingResult
import com.aitradx.market.ClosedCandleStreamIngestor
import com.aitradx.market.MarketDataSyncCoordinator
import com.aitradx.market.MarketSymbol
import com.aitradx.market.StreamCandleIngestionResult
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class MarketStreamPhase { UNKNOWN, CONNECTING, CONNECTED, DEGRADED, OFFLINE }

data class MarketStreamHealth(
    val phase: MarketStreamPhase = MarketStreamPhase.UNKNOWN,
    val lastClosedCandleOpenTime: Long? = null,
    val lastError: String? = null,
    val reconnectAttempt: Int = 0
)

private sealed interface StreamSignal {
    data object Connected : StreamSignal
    data class CandleUpdate(val result: CandleMappingResult) : StreamSignal
    data class Disconnected(val code: Int, val reason: String) : StreamSignal
    data class Failed(val error: Throwable, val httpCode: Int?) : StreamSignal
}

/**
 * Owns one Binance read-only kline stream. REST is the recovery authority:
 * bootstrap/catch-up completes before a socket is trusted, and every stream
 * gap is backfilled before the checkpoint can advance.
 */
class BinanceMarketStreamController(
    private val databaseProvider: suspend () -> AiTradXDatabase,
    private val restClient: BinanceRestClient = BinanceRestClient(),
    private val symbol: MarketSymbol = MarketSymbol("BTCUSDT"),
    private val interval: CandleInterval = CandleInterval.M1,
    private val historyBars: Long = 240L
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutableHealth = MutableStateFlow(MarketStreamHealth())
    val health: StateFlow<MarketStreamHealth> = mutableHealth.asStateFlow()
    private var ownerJob: Job? = null
    // Monotonic identity prevents a cancelled owner from publishing state after a restart.
    private var ownerGeneration: Long = 0L
    @Volatile private var activeSession: BinanceWebSocketSession? = null

    init { require(historyBars >= 60L) }

    @Synchronized
    fun start() {
        if (ownerJob?.isActive == true) return
        ownerGeneration = Math.incrementExact(ownerGeneration)
        val generation = ownerGeneration
        ownerJob = scope.launch { runConnectionLoop(generation) }
    }

    /**
     * Non-blocking lifecycle stop for Service.onDestroy.
     * Socket close is asynchronous; cancellation makes the owner release its session in finally.
     */
    @Synchronized
    fun stopImmediately() {
        // Invalidate the old owner before cancellation; it may still be unwinding on IO.
        ownerGeneration = Math.incrementExact(ownerGeneration)
        val session = activeSession
        activeSession = null
        val job = ownerJob
        ownerJob = null
        mutableHealth.value = MarketStreamHealth(phase = MarketStreamPhase.OFFLINE)
        // Cancellation must still happen if the platform socket close reports an error.
        runCatching { session?.close() }
        job?.cancel()
    }

    suspend fun stop() {
        val (session, job, stopGeneration) = synchronized(this) {
            ownerGeneration = Math.incrementExact(ownerGeneration)
            val currentSession = activeSession
            activeSession = null
            val currentJob = ownerJob
            ownerJob = null
            Triple(currentSession, currentJob, ownerGeneration)
        }
        // A socket-close failure must never prevent coroutine cancellation and owner cleanup.
        runCatching { session?.close() }
        withContext(NonCancellable) {
            job?.cancelAndJoin()
            // A newer start may have installed a new owner while the old one was joining.
            // Never let this stale stop overwrite that owner's CONNECTING/CONNECTED state.
            synchronized(this@BinanceMarketStreamController) {
                if (ownerGeneration == stopGeneration && ownerJob == null) {
                    mutableHealth.value = MarketStreamHealth(phase = MarketStreamPhase.OFFLINE)
                }
            }
        }
    }

    private suspend fun runConnectionLoop(ownerId: Long) {
        var attempt = 0
        while (currentCoroutineContext().isActive && isCurrentOwner(ownerId)) {
            val signals = Channel<StreamSignal>(capacity = 128)
            var session: BinanceWebSocketSession? = null
            try {
                publishHealth(ownerId, mutableHealth.value.copy(
                    phase = MarketStreamPhase.CONNECTING,
                    lastError = null,
                    reconnectAttempt = attempt
                )))
                val database = databaseProvider()
                currentCoroutineContext().ensureActive()
                val persistence = RoomMarketDataSyncPersistence(database)
                synchronizeHistory(persistence)
                // stopImmediately may run while REST catch-up is suspended. A cancelled owner
                // must never publish a new socket after the service has been destroyed.
                val ownerContext = currentCoroutineContext()
                ownerContext.ensureActive()

                val listener = object : BinanceStreamListener {
                    override fun onConnected() { signals.trySend(StreamSignal.Connected) }
                    override fun onCandle(result: CandleMappingResult) {
                        // A dropped notification is safe: the next closed candle forces REST gap recovery.
                        signals.trySend(StreamSignal.CandleUpdate(result))
                    }
                    override fun onDisconnected(code: Int, reason: String) {
                        signals.trySend(StreamSignal.Disconnected(code, reason))
                    }
                    override fun onFailure(error: Throwable, httpCode: Int?) {
                        signals.trySend(StreamSignal.Failed(error, httpCode))
                    }
                }
                session = BinanceWebSocketSession(OkHttpClientHolder.client, symbol, interval, listener)
                synchronized(this) {
                    // Keep connect inside the owner lock: stopImmediately cannot close a not-yet-
                    // connected session and then have this cancelled owner open it afterwards.
                    ownerContext.ensureActive()
                    check(ownerGeneration == ownerId) { "market stream owner was superseded" }
                    activeSession = session
                    session.connect()
                }

                var connected = false
                while (currentCoroutineContext().isActive) {
                    val signal = if (connected) signals.receive()
                        else withTimeout(CONNECT_TIMEOUT_MILLIS) { signals.receive() }
                    when (signal) {
                        StreamSignal.Connected -> {
                            connected = true
                            attempt = 0
                            publishHealth(ownerId, mutableHealth.value.copy(
                                phase = MarketStreamPhase.CONNECTED,
                                lastError = null,
                                reconnectAttempt = 0
                            )))
                        }
                        is StreamSignal.CandleUpdate -> when (val mapped = signal.result) {
                            is CandleMappingResult.Rejected -> {
                                publishHealth(ownerId, mutableHealth.value.copy(
                                    phase = MarketStreamPhase.DEGRADED,
                                    lastError = mapped.reasons.joinToString().take(MAX_ERROR_LENGTH)
                                )))
                            }
                            is CandleMappingResult.Accepted -> {
                                val candle = mapped.candle
                                if (candle.isClosed) {
                                    when (val accepted = ClosedCandleStreamIngestor(
                                        persistence, symbol, interval
                                    ).accept(candle)) {
                                        is StreamCandleIngestionResult.Persisted -> {
                                            publishHealth(ownerId, mutableHealth.value.copy(
                                                phase = MarketStreamPhase.CONNECTED,
                                                lastClosedCandleOpenTime = accepted.openTime,
                                                lastError = null
                                            )))
                                        }
                                        StreamCandleIngestionResult.Duplicate -> Unit
                                        is StreamCandleIngestionResult.BackfillRequired -> {
                                            backfillThrough(persistence, accepted, candle)
                                            publishHealth(ownerId, mutableHealth.value.copy(
                                                phase = MarketStreamPhase.CONNECTED,
                                                lastClosedCandleOpenTime = candle.openTime,
                                                lastError = null
                                            )))
                                        }
                                        is StreamCandleIngestionResult.Rejected -> {
                                            publishHealth(ownerId, mutableHealth.value.copy(
                                                phase = MarketStreamPhase.DEGRADED,
                                                lastError = accepted.reason.take(MAX_ERROR_LENGTH)
                                            )))
                                        }
                                    }
                                }
                            }
                        }
                        is StreamSignal.Disconnected ->
                            throw IOException("Binance stream closed (${signal.code}): ${signal.reason}")
                        is StreamSignal.Failed ->
                            throw IOException(
                                "Binance stream failure${signal.httpCode?.let { " HTTP $it" } ?: ""}: " +
                                    (signal.error.message ?: signal.error.javaClass.simpleName),
                                signal.error
                            )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                attempt = (attempt + 1).coerceAtMost(MAX_RECONNECT_ATTEMPT)
                publishHealth(ownerId, mutableHealth.value.copy(
                    phase = MarketStreamPhase.DEGRADED,
                    lastError = (failure.message ?: failure.javaClass.simpleName).take(MAX_ERROR_LENGTH),
                    reconnectAttempt = attempt
                )))
            } finally {
                signals.close()
                runCatching { session?.close() }
                synchronized(this) {
                    if (activeSession === session) activeSession = null
                }
            }

            if (currentCoroutineContext().isActive) {
                val exponent = (attempt - 1).coerceAtLeast(0).coerceAtMost(6)
                delay((BASE_RECONNECT_DELAY_MILLIS * (1L shl exponent)).coerceAtMost(MAX_RECONNECT_DELAY_MILLIS))
            }
        }
    }

    private fun isCurrentOwner(ownerId: Long): Boolean = synchronized(this) {
        ownerGeneration == ownerId
    }

    private fun publishHealth(ownerId: Long, next: MarketStreamHealth) {
        synchronized(this) {
            if (ownerGeneration == ownerId) mutableHealth.value = next
        }
    }

    private suspend fun synchronizeHistory(
        persistence: RoomMarketDataSyncPersistence
    ) = withContext(Dispatchers.IO) {
        val exchangeNow = restClient.serverTimeMillis()
        val duration = interval.durationMillis
        val toExclusive = exchangeNow / duration * duration
        val span = Math.multiplyExact(historyBars, duration)
        val from = (toExclusive - span).coerceAtLeast(0L).let { it - (it % duration) }
        if (toExclusive > from) {
            MarketDataSyncCoordinator(
                BinanceClosedCandlePageSource(restClient),
                persistence,
                nowMillis = { exchangeNow }
            ).synchronize(symbol, interval, from, toExclusive)
        }
    }

    private suspend fun backfillThrough(
        persistence: RoomMarketDataSyncPersistence,
        gap: StreamCandleIngestionResult.BackfillRequired,
        candle: Candle
    ) = withContext(Dispatchers.IO) {
        val duration = interval.durationMillis
        require(candle.openTime <= Long.MAX_VALUE - duration) { "stream candle timestamp overflow" }
        val from = gap.expectedOpenTime ?: candle.openTime
        val toExclusive = candle.openTime + duration
        if (from < toExclusive) {
            val exchangeNow = restClient.serverTimeMillis()
            MarketDataSyncCoordinator(
                BinanceClosedCandlePageSource(restClient),
                persistence,
                nowMillis = { exchangeNow }
            ).synchronize(symbol, interval, from, toExclusive)
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MILLIS = 20_000L
        private const val BASE_RECONNECT_DELAY_MILLIS = 1_000L
        private const val MAX_RECONNECT_DELAY_MILLIS = 60_000L
        private const val MAX_RECONNECT_ATTEMPT = 16
        private const val MAX_ERROR_LENGTH = 240
    }
}

/** Shared immutable OkHttp client; each socket derives a timeout-safe client from it. */
private object OkHttpClientHolder {
    val client = okhttp3.OkHttpClient.Builder()
        .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
        .callTimeout(25, java.util.concurrent.TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
}
