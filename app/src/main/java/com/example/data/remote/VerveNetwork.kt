package com.example.data.remote

import com.squareup.moshi.JsonClass
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import java.net.URI

@JsonClass(generateAdapter = true)
data class AuthRequestDto(
    val email: String,
    val password: String,
    val fullName: String? = null
)

@JsonClass(generateAdapter = true)
data class PaymentIntentRequestDto(
    val amountCents: Int,
    val currency: String = "usd",
    val orderNumber: String
)

@JsonClass(generateAdapter = true)
data class PaymentIntentResponseDto(
    val clientSecret: String,
    val paymentIntentId: String
)

@JsonClass(generateAdapter = true)
data class OrderTrackingDto(
    val orderNumber: String,
    val status: String,
    val trackingCode: String,
    val updatedAt: Long
)

interface VerveApiService {
    @POST("/api/auth/login")
    suspend fun login(@Body body: AuthRequestDto): Map<String, Any>

    @POST("/api/auth/register")
    suspend fun register(@Body body: AuthRequestDto): Map<String, Any>

    @POST("/api/payments/create-intent")
    suspend fun createStripeIntent(@Body body: PaymentIntentRequestDto): PaymentIntentResponseDto

    @GET("/api/orders/{orderNumber}/tracking")
    suspend fun getOrderTracking(@Path("orderNumber") orderNumber: String): OrderTrackingDto
}

enum class SocketConnectionState {
    DISCONNECTED,
    CONNECTING,
    LIVE_SYNCED,
    LOCAL_FALLBACK
}

class TrackingSocketClient(
    private val okHttpClient: OkHttpClient = OkHttpClient()
) {
    private val _connectionState = MutableStateFlow(SocketConnectionState.LOCAL_FALLBACK)
    val connectionState: StateFlow<SocketConnectionState> = _connectionState.asStateFlow()

    private var webSocket: WebSocket? = null

    fun connect(wsUrl: String, authToken: String? = null, onMessageReceived: (String) -> Unit) {
        val uri = runCatching { URI(wsUrl) }.getOrNull()
        val host = uri?.host?.lowercase().orEmpty()
        val isLocal = host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2"
        val isSecureScheme = uri?.scheme == "wss" || (uri?.scheme == "ws" && isLocal)
        if (!isSecureScheme) {
            _connectionState.value = SocketConnectionState.LOCAL_FALLBACK
            return
        }
        _connectionState.value = SocketConnectionState.CONNECTING
        val reqBuilder = Request.Builder().url(wsUrl)
        if (!authToken.isNullOrBlank()) {
            reqBuilder.addHeader("Authorization", "Bearer $authToken")
        }
        webSocket = okHttpClient.newWebSocket(reqBuilder.build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _connectionState.value = SocketConnectionState.LIVE_SYNCED
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                onMessageReceived(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _connectionState.value = SocketConnectionState.LOCAL_FALLBACK
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _connectionState.value = SocketConnectionState.DISCONNECTED
            }
        })
    }

    internal fun buildSupportPayload(orderNumber: String, message: String): String? {
        val cleanOrder = orderNumber.trim().take(32)
        val cleanMsg = message.trim().take(1000)
        if (cleanOrder.isEmpty() || cleanMsg.isEmpty()) return null
        return JSONObject().apply {
            put("type", "support_chat")
            put("orderNumber", cleanOrder)
            put("message", cleanMsg)
        }.toString()
    }

    fun sendSupportMessage(orderNumber: String, message: String) {
        val payload = buildSupportPayload(orderNumber, message) ?: return
        webSocket?.send(payload)
    }

    fun disconnect() {
        webSocket?.close(1000, "Client closed")
        webSocket = null
    }
}
