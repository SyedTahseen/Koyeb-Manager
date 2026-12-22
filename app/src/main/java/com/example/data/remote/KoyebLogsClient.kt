package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject

data class LogLine(
  val id: String,
  val message: String,
  val timestamp: String,
  val stream: String = "stdout",
  val instanceId: String = "",
  val region: String = "",
)

sealed interface LogStreamState {
  data object Connecting : LogStreamState
  data object Connected : LogStreamState
  data class Line(val entry: LogLine) : LogStreamState
  data class Error(val message: String) : LogStreamState
  data object Closed : LogStreamState
}

object KoyebLogsClient {
  fun tailLogs(
    token: String,
    serviceId: String? = null,
    deploymentId: String? = null,
    type: String = "runtime",
    limit: Int = 100,
  ): Flow<LogStreamState> =
    callbackFlow {
      trySend(LogStreamState.Connecting)
      val urlBuilder =
        "${KoyebHttpClient.BASE_URL}v1/streams/logs/tail"
          .toHttpUrl()
          .newBuilder()
          .addQueryParameter("type", type)
          .addQueryParameter("limit", limit.toString())
      if (!deploymentId.isNullOrBlank()) {
        urlBuilder.addQueryParameter("deployment_id", deploymentId)
      } else if (!serviceId.isNullOrBlank()) {
        urlBuilder.addQueryParameter("service_id", serviceId)
      }

      // Same transport and auth as Koyeb's CLI: a WebSocket, one JSON message per log line.
      val request =
        Request.Builder()
          .url(urlBuilder.build())
          .header("Authorization", KoyebHttpClient.bearer(token))
          .header("Sec-WebSocket-Protocol", "Bearer, ${token.trim()}")
          .build()

      var seq = 0L
      val listener =
        object : WebSocketListener() {
          override fun onOpen(webSocket: WebSocket, response: Response) {
            trySend(LogStreamState.Connected)
          }

          override fun onMessage(webSocket: WebSocket, text: String) {
            parseLogLine(text.trim(), seq++)?.let { trySend(LogStreamState.Line(it)) }
          }

          override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            val detail = response?.code?.let { "HTTP $it" } ?: t.message ?: "disconnected"
            trySend(LogStreamState.Error("Log stream error ($detail)"))
            close()
          }

          override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(1000, null)
          }

          override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            trySend(LogStreamState.Closed)
            close()
          }
        }

      val socket = KoyebHttpClient.streamingOkHttpClient.newWebSocket(request, listener)

      awaitClose { socket.cancel() }
    }.buffer(Channel.UNLIMITED).flowOn(Dispatchers.IO)

  private fun parseLogLine(payload: String, seq: Long): LogLine? {
    if (!payload.startsWith("{")) {
      return LogLine(
        id = "$seq-${payload.hashCode()}",
        message = payload,
        timestamp = "",
      )
    }
    return runCatching {
      val root = JSONObject(payload)
      val errorObj = root.optJSONObject("error")
      if (errorObj != null) {
        val msg = errorObj.optString("message", "Stream error")
        return@runCatching LogLine(
          id = "err-$seq",
          message = "[ERROR] $msg",
          timestamp = "",
          stream = "stderr",
        )
      }
      val entry = root.optJSONObject("result") ?: root
      val msg = entry.optString("msg", "")
      if (msg.isEmpty() && !entry.has("msg")) return@runCatching null
      val createdAt = entry.optString("created_at", "")
      val labels = entry.optJSONObject("labels")
      LogLine(
        id = "$seq-$createdAt-${msg.hashCode()}",
        message = msg,
        timestamp = createdAt,
        stream = labels?.optString("stream", "stdout") ?: "stdout",
        instanceId = labels?.optString("instance_id", "") ?: "",
        region = labels?.optString("region", "") ?: "",
      )
    }.getOrNull()
  }
}
