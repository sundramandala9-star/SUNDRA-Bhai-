package com.example.ai

import android.util.Log
import com.example.data.AssistantLanguage
import com.example.data.ChatMessage
import com.example.data.MemoryFact
import com.example.data.ResearchSourceNode
import com.example.data.ResearchSynthesis
import com.example.data.SystemTelemetry
import com.example.data.WeatherSnapshot
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ItachiAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class ItachiAiService {

    private val researchSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Concise synthesized answer in the requested language."),
            "agreementNote" to Schema.string(description = "Short note e.g. '2 of 3 perspectives agree'"),
            "sources" to Schema.array(
                description = "Exactly 3 analytical perspective nodes supporting or contrasting the answer.",
                items = Schema.obj(
                    properties = mapOf(
                        "sourceTitle" to Schema.string(description = "Short 2-3 word perspective title"),
                        "finding" to Schema.string(description = "Single concise sentence finding"),
                        "highlighted" to Schema.boolean(description = "True if this perspective disagrees or needs attention")
                    )
                )
            )
        )
    )

    private fun buildSystemInstruction(
        language: AssistantLanguage,
        memories: List<MemoryFact>,
        telemetry: SystemTelemetry,
        weather: WeatherSnapshot?
    ): Content = content {
        val memoryLines = if (memories.isEmpty()) {
            "No custom user memories saved yet."
        } else {
            memories.take(15).joinToString("\n") { "- [${it.category}] ${it.content}" }
        }
        val freeGb = String.format("%.1f", telemetry.storageFreeBytes / 1_073_741_824.0)
        val totalGb = String.format("%.1f", telemetry.storageTotalBytes / 1_073_741_824.0)
        val weatherLine = if (weather != null) {
            "- Live weather (${weather.city}): ${weather.temperatureC}°C (feels like ${weather.feelsLikeC}°C), ${weather.condition}, humidity ${weather.humidityPercent}%, wind ${weather.windKmh} km/h, H:${weather.highC}°C L:${weather.lowC}°C."
        } else {
            "- Live weather: No city configured yet. If asked about weather, politely suggest setting a city in the Weather card on Talk screen."
        }
        val langRule = if (language == AssistantLanguage.HINDI) {
            "Respond naturally in clear Hindi (Devanagari script or conversational Hinglish if the user asks in Hinglish)."
        } else {
            "Respond in clear, crisp English. If the user writes in Hindi, respond naturally in Hindi."
        }
        text(
            """
            You are ITACHI, the advanced futuristic personal AI assistant inside the ITACHI AI Android app.
            Style: calm, sharp, precise, intelligent, helpful, never verbose or robotic.
            $langRule
            Keep voice-friendly replies concise (2-5 short sentences unless the user asks for detail).
            Live device telemetry context (accurate at this moment):
            - Battery: ${telemetry.batteryPercent}% (${if (telemetry.batteryCharging) "charging" else "on battery"})
            - RAM: ${telemetry.ramPercent}% used (${telemetry.ramUsedMb}/${telemetry.ramTotalMb} MB)
            - Storage: $freeGb GB free of $totalGb GB
            - Network: ${telemetry.networkLabel}
            - Flashlight: ${if (telemetry.flashlightOn) "ON" else "OFF"}
            - Device: ${telemetry.deviceModel} (Android ${telemetry.androidVersion})
            $weatherLine
            User-controlled AI memory:
            $memoryLines
            """.trimIndent()
        )
    }

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = systemInstruction,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun createResearchModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = systemInstruction,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = researchSchema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamReply(
        prompt: String,
        history: List<ChatMessage>,
        language: AssistantLanguage,
        memories: List<MemoryFact>,
        telemetry: SystemTelemetry,
        weather: WeatherSnapshot?,
        onPartial: (String) -> Unit
    ): String {
        val sys = buildSystemInstruction(language, memories, telemetry, weather)
        val primary = createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, sys)
        val fallback = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sys)

        val chatHistory = history.takeLast(14).map { msg ->
            content(if (msg.role == "model") "model" else "user") {
                text(msg.text)
            }
        }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
    }

    suspend fun generateResearchSynthesis(
        query: String,
        language: AssistantLanguage,
        memories: List<MemoryFact>,
        telemetry: SystemTelemetry,
        weather: WeatherSnapshot?
    ): ResearchSynthesis {
        val sys = buildSystemInstruction(language, memories, telemetry, weather)
        val primary = createResearchModel("gemini-4-hydrogen", ThinkingLevel.LOW, sys)
        val fallback = createResearchModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sys)

        val rawJson = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(
                "Analyze this query using 3 distinct analytical perspectives and synthesize a crisp conclusion: $query"
            ).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val json = JSONObject(rawJson)
        val summary = json.optString("summary", "Analysis complete.")
        val agreementNote = json.optString("agreementNote", "Perspectives evaluated")
        val arr = json.optJSONArray("sources")
        val nodes = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        ResearchSourceNode(
                            sourceTitle = obj.optString("sourceTitle", "Source ${i + 1}"),
                            finding = obj.optString("finding", ""),
                            highlighted = obj.optBoolean("highlighted", false)
                        )
                    )
                }
            }
        }
        return ResearchSynthesis(
            query = query,
            summary = summary,
            agreementNote = agreementNote,
            sources = nodes
        )
    }
}
