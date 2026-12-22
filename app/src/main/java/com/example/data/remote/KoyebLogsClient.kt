package com.example.data.remote

import java.io.BufferedReader
import java.io.InputStreamReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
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

/**
 * Streams real-time runtime or build logs from Koyeb's /v1/streams/logs/tail endpoint.
 */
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

      val request =
        Request.Builder()
          .url(urlBuilder.build())
          .header("Authorization", KoyebHttpClient.bearer(token))
          .header("Accept", "application/json, text/event-stream")
          .build()

      var activeCall: Call? = null
      val thread =
        Thread {
          try {
            val call = KoyebHttpClient.streamingOkHttpClient.newCall(request)
            activeCall = call
            call.execute().use { response ->
              if (!response.isSuccessful) {
                trySend(LogStreamState.Error("Log stream error (HTTP ${response.code})"))
                close()
                return@use
              }
              trySend(LogStreamState.Connected)
              val body = response.body ?: run {
                trySend(LogStreamState.Closed)
                close()
                return@use
              }
              val reader = BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8))
              var seq = 0L
              while (!Thread.currentThread().isInterrupted) {
                val rawLine = reader.readLine() ?: break
                val trimmed = rawLine.trim()
                if (trimmed.isEmpty() || trimmed.startsWith(":")) continue
                val jsonPayload = if (trimmed.startsWith("data:")) trimmed.removePrefix("data:").trim() else trimmed
                val parsed = parseLogLine(jsonPayload, seq++)
                if (parsed != null) {
                  trySend(LogStreamState.Line(parsed))
                }
              }
              trySend(LogStreamState.Closed)
            }
          } catch (e: Exception) {
            if (!Thread.currentThread().isInterrupted) {
              trySend(LogStreamState.Error(e.message ?: "Log stream disconnected"))
            }
          } finally {
            close()
          }
        }
      thread.isDaemon = true
      thread.start()

      awaitClose {
        thread.interrupt()
        activeCall?.cancel()
      }
    }.flowOn(Dispatchers.IO)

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
