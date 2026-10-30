package com.flowtype.app

import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class Dictation(val raw: String, val text: String, val warning: String, val demo: Boolean)
class DictationClient {
    @Volatile private var connection: HttpURLConnection? = null
    @Volatile private var cancelled = false
    @Volatile private var cloud: SupabaseVoiceClient? = null
    @Volatile private var direct: DirectOpenAiClient? = null
    fun cancel() { cancelled = true; connection?.disconnect(); direct?.cancel(); cloud?.cancel() }
    fun transcribe(file: File, settings: Settings, style: String, progress: (String, String?) -> Unit = { _, _ -> }): Dictation {
        check(!cancelled) { "Cancelled." }
        require(settings.consent) { "Open PESUDA.AI and review cloud consent." }
        if (settings.cloudMode) {
            val request = SupabaseVoiceClient(settings); cloud = request
            check(!cancelled) { "Cancelled." }
            return request.transcribe(file, style, progress)
        }
        if (settings.directMode) {
            val request = DirectOpenAiClient(); direct = request
            check(!cancelled) { "Cancelled." }
            return request.transcribe(file, DirectConfig(settings.apiKey, style), progress)
        }
        require(Settings.validEndpoint(settings.endpoint)) { "Configure a valid server URL." }
        require(file.length() in 16..(8L * 1024 * 1024)) { "Empty recording or recording too large." }
        val token = settings.token
        require(token.isNotBlank()) { "Add a session token in PESUDA.AI." }
        val request = JSONObject().put("audioBase64", Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)).put("mimeType", "audio/mp4").put("style", style).toString().toByteArray()
        val conn = URL(settings.endpoint.trimEnd('/') + "/v1/dictations").openConnection() as HttpURLConnection
        connection = conn
        try {
            check(!cancelled) { "Cancelled." }
            conn.requestMethod = "POST"; conn.instanceFollowRedirects = false
            conn.connectTimeout = 15000; conn.readTimeout = 110000; conn.doOutput = true
            conn.setRequestProperty("Authorization", "Bearer $token"); conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "application/x-ndjson")
            conn.setFixedLengthStreamingMode(request.size)
            check(!cancelled) { "Cancelled." }
            conn.outputStream.use { check(!cancelled) { "Cancelled." }; it.write(request) }
            val code = conn.responseCode
            val input = if (code in 200..299) conn.inputStream else conn.errorStream
            if (code in 200..299 && conn.contentType?.startsWith("application/x-ndjson") == true) {
                var received = 0
                requireNotNull(input) { "Empty server response." }.bufferedReader(Charsets.UTF_8).use { reader ->
                    while (true) {
                        check(!cancelled) { "Cancelled." }
                        val line = reader.readLine() ?: break
                        received += line.length
                        require(received <= 4 * 1024 * 1024 && line.length <= 256 * 1024) { "Server stream too large." }
                        if (line.isBlank()) continue
                        val event = JSONObject(line)
                        when (event.optString("type")) {
                            "status" -> progress(event.optString("stage"), null)
                            "delta" -> progress("delta", event.optString("delta"))
                            "error" -> throw IllegalStateException(event.optString("error", "Request interrupted."))
                            "complete" -> return Dictation(event.getString("rawText"), event.getString("text"), if (event.isNull("warning")) "" else event.optString("warning"), event.optBoolean("demo"))
                        }
                    }
                }
                throw IllegalStateException("Response interrupted. Please record again.")
            }
            val bytes = input?.use { it.readBytesLimited(256 * 1024) } ?: byteArrayOf()
            val body = JSONObject(String(bytes, Charsets.UTF_8))
            if (code !in 200..299) throw IllegalStateException(body.optString("error", "Request failed ($code)."))
            return Dictation(body.getString("rawText"), body.getString("text"), if (body.isNull("warning")) "" else body.optString("warning"), body.optBoolean("demo"))
        } finally { conn.disconnect(); connection = null }
    }
    private fun java.io.InputStream.readBytesLimited(limit: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream(); val buffer = ByteArray(8192)
        while (true) { val size = read(buffer); if (size < 0) break; require(output.size() + size <= limit) { "Server response too large." }; output.write(buffer, 0, size) }
        return output.toByteArray()
    }
}
