package de.st3f1n.videotext

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class GrokReply(val klar: String, val steps: List<String>, val raw: String)

object Grok {
    private const val MODEL = "grok-4.7"
    private const val SYSTEM = """
Du hilfst bei einer einzelnen Aufgabe. Antworte auf Deutsch, ohne Markdown, in genau diesem Aufbau:
KLAR: eine klarere Fassung in einer Zeile
1 erster Schritt
2 zweiter Schritt
3 dritter Schritt
Höchstens drei Schritte. Keine Einleitung.
"""

    fun ask(apiKey: String, task: String): GrokReply {
        val body = JSONObject()
            .put("model", MODEL)
            .put("store", false)
            .put(
                "input",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", SYSTEM.trim()))
                    .put(JSONObject().put("role", "user").put("content", task)),
            )
        val connection = (URL("https://api.x.ai/v1/responses").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $apiKey")
            connectTimeout = 20_000
            readTimeout = 180_000
            doOutput = true
        }
        connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val payload = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()
            ?.use { it.readText() }
            .orEmpty()
        if (code !in 200..299) {
            val message = runCatching {
                JSONObject(payload).optJSONObject("error")?.optString("message")
            }.getOrNull().orEmpty().ifBlank { "FEHLER $code" }
            error(message)
        }
        return parseReply(extractText(JSONObject(payload)))
    }
}

internal fun parseReply(raw: String): GrokReply {
    val lines = raw.lines()
        .map { it.trim().trim('*', '#', '-', ' ') }
        .filter { it.isNotEmpty() }
    var klar = ""
    val steps = mutableListOf<String>()
    for (line in lines) {
        if (klar.isEmpty() && line.startsWith("KLAR", ignoreCase = true)) {
            klar = line.substringAfter(":").trim().ifEmpty { line.removePrefix("KLAR").trim() }
            continue
        }
        val step = Regex("""^\d+[.)]?\s+(.*)""").find(line)?.groupValues?.get(1)?.trim()
        if (!step.isNullOrEmpty()) steps += step
    }
    if (klar.isEmpty()) {
        klar = lines.firstOrNull { line ->
            !line.first().isDigit() && !line.startsWith("KLAR", ignoreCase = true)
        }.orEmpty()
    }
    return GrokReply(klar, steps.take(3), raw.trim())
}

private fun extractText(json: JSONObject): String {
    val output = json.optJSONArray("output") ?: return json.optString("output_text")
    val text = buildString {
        for (index in 0 until output.length()) {
            val item = output.optJSONObject(index) ?: continue
            if (item.optString("type") != "message") continue
            val content = item.optJSONArray("content") ?: continue
            for (partIndex in 0 until content.length()) {
                val part = content.optJSONObject(partIndex) ?: continue
                if (part.optString("type") != "output_text") continue
                if (isNotEmpty()) append('\n')
                append(part.optString("text"))
            }
        }
    }
    return text.trim()
}
