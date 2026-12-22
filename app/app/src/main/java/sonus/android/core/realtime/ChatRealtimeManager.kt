package sonus.android.core.realtime

import sonus.android.BuildConfig
import sonus.android.core.auth.SessionManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRealtimeManager @Inject constructor(
    private val client: OkHttpClient,
    private val sessionManager: SessionManager,
    private val eventBus: ChatEventBus,
    private val parser: ChatEventParser,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    @Volatile
    private var activeChatId: String? = null

    @Volatile
    private var socket: WebSocket? = null

    private var loopJob: Job? = null

    fun start(chatId: String) {
        if (chatId.isBlank()) return
        scope.launch {
            mutex.withLock {
                if (activeChatId == chatId && loopJob?.isActive == true) return@withLock
                activeChatId = chatId
                loopJob?.cancel()
                socket?.close(1000, "another chat")
                socket = null
                loopJob = scope.launch { connectionLoop(chatId) }
            }
        }
    }

    fun stop() {
        scope.launch {
            mutex.withLock {
                activeChatId = null
                loopJob?.cancel()
                loopJob = null
                socket?.close(1000, "chat closed")
                socket = null
            }
        }
    }

    private suspend fun connectionLoop(chatId: String) {
        val destination = "/topic/chats/$chatId"
        var attempt = 0
        while (activeChatId == chatId) {
            val token = sessionManager.accessToken()
            if (token.isNullOrBlank()) {
                delay(RETRY_DELAY_MS)
                continue
            }

            val disconnected = CompletableDeferred<Unit>()
            var heartbeatJob: Job? = null
            val listener = object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    webSocket.send(StompFrameCodec.connect(token))
                    heartbeatJob = scope.launch {
                        while (activeChatId == chatId &&
                            webSocket.send(ByteString.of(HEARTBEAT_BYTE.toByte()))
                        ) {
                            delay(HEARTBEAT_INTERVAL_MS)
                        }
                    }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    handleFrame(text, destination, webSocket)
                }

                override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                    handleFrame(bytes.utf8(), destination, webSocket)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, null)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    disconnected.complete(Unit)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    disconnected.complete(Unit)
                }
            }

            val request = Request.Builder()
                .url(BuildConfig.WS_URL)
                .header("Authorization", "Bearer $token")
                .build()
            val webSocket = client.newWebSocket(request, listener)
            mutex.withLock {
                if (activeChatId == chatId) socket = webSocket
            }

            disconnected.await()
            heartbeatJob?.cancel()
            mutex.withLock {
                if (socket === webSocket) socket = null
            }
            if (activeChatId != chatId) return

            attempt++
            delay(RETRY_DELAY_MS.coerceAtMost(BASE_RETRY_MS * (1L shl minOf(attempt, 5))))
        }
    }

    private fun handleFrame(raw: String, destination: String, webSocket: WebSocket) {
        val frame = StompFrameCodec.parse(raw) ?: return
        when (frame.command) {
            "CONNECTED" -> webSocket.send(
                StompFrameCodec.subscribe("sub-0", destination),
            )

            "MESSAGE" -> {
                val frameDestination = frame.headers["destination"]
                if (frameDestination != null && frameDestination != destination) return
                parser.parse(frame.body)?.let(eventBus::publish)
            }

            "ERROR" -> Unit
            else -> Unit
        }
    }

    private companion object {
        const val BASE_RETRY_MS = 1_000L
        const val RETRY_DELAY_MS = 30_000L
        const val HEARTBEAT_INTERVAL_MS = 15_000L
        const val HEARTBEAT_BYTE = 10
    }
}
