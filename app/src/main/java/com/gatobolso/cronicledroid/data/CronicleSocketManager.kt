package com.gatobolso.cronicledroid.data

import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import org.json.JSONObject

sealed interface SocketEvent {
    data class Status(val rawJson: String) : SocketEvent
    data class Update(val rawJson: String) : SocketEvent
    data class AuthFailure(val reason: String) : SocketEvent
}

class CronicleSocketManager(private val okHttpClient: OkHttpClient) {

    private var socket: Socket? = null

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _events = MutableSharedFlow<SocketEvent>(
        replay = 0,
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events: SharedFlow<SocketEvent> = _events.asSharedFlow()

    fun connect(baseUrl: String, basePath: String, sessionId: String) {
        disconnect()
        if (baseUrl.isBlank() || sessionId.isBlank()) return

        val socketPath = if (basePath == "/" || basePath.isBlank()) {
            "/socket.io"
        } else {
            "/${basePath.trim('/')}/socket.io"
        }

        val opts = IO.Options().apply {
            path = socketPath
            reconnection = true
            reconnectionDelay = 1500
            reconnectionDelayMax = 5000
            timeout = 5000
            callFactory = okHttpClient
            webSocketFactory = okHttpClient
        }

        val s = runCatching { IO.socket(baseUrl.trimEnd('/'), opts) }.getOrNull() ?: return
        socket = s

        s.on(Socket.EVENT_CONNECT) {
            _connected.value = true
            s.emit("authenticate", JSONObject().put("token", sessionId))
        }

        s.on(Socket.EVENT_DISCONNECT) {
            _connected.value = false
        }

        s.on(Socket.EVENT_CONNECT_ERROR) {
            _connected.value = false
        }

        s.on("auth_failure") { args ->
            val msg = (args.firstOrNull() as? JSONObject)?.optString("description") ?: "Socket auth failed"
            _events.tryEmit(SocketEvent.AuthFailure(msg))
        }

        s.on("status") { args ->
            val jsonObj = args.firstOrNull() as? JSONObject ?: return@on
            _events.tryEmit(SocketEvent.Status(jsonObj.toString()))
        }

        s.on("update") { args ->
            val jsonObj = args.firstOrNull() as? JSONObject ?: return@on
            _events.tryEmit(SocketEvent.Update(jsonObj.toString()))
        }

        s.connect()
    }

    fun disconnect() {
        socket?.let {
            it.off()
            it.disconnect()
            it.close()
        }
        socket = null
        _connected.value = false
    }
}
