package com.example.data

import androidx.annotation.Keep
import com.example.ui.theme.NeonThemeMode
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AssistantState(val hudLabel: String) {
    IDLE("IDLE"),
    LISTENING("LISTENING"),
    THINKING("THINKING"),
    SPEAKING("SPEAKING"),
    ERROR("ERROR")
}

enum class HudTab(val label: String) {
    TALK("Talk"),
    TYPE("Type"),
    TODAY("Today"),
    SYSTEM("System"),
    STORAGE("Storage"),
    ACCOUNTS("Accounts"),
    SETTINGS("Settings")
}

enum class AssistantLanguage(val code: String, val displayName: String, val localeTag: String) {
    ENGLISH("en", "English", "en-US"),
    HINDI("hi", "हिन्दी", "hi-IN");

    companion object {
        fun fromCode(code: String?): AssistantLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val language: String = "en",
    val sourceCount: Int? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val detail: String = "",
    val timeLabel: String = "",
    val sortOrder: Long = 900L,
    val completed: Boolean = false,
    val priority: String = "normal",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NoteItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemoryFact(
    @DocumentId val id: String = "",
    val userId: String = "",
    val content: String = "",
    val category: String = "fact",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ResearchSourceNode(
    val sourceTitle: String,
    val finding: String,
    val highlighted: Boolean = false
)

data class ResearchSynthesis(
    val query: String,
    val summary: String,
    val agreementNote: String,
    val sources: List<ResearchSourceNode>
)

data class WeatherSnapshot(
    val city: String,
    val temperatureC: Int,
    val feelsLikeC: Int,
    val highC: Int,
    val lowC: Int,
    val humidityPercent: Int,
    val windKmh: Int,
    val condition: String,
    val conditionHi: String,
    val fetchedAtMs: Long
)

data class VoiceOption(
    val name: String,
    val displayLabel: String,
    val localeTag: String
)

data class AssistantPreferences(
    val themeMode: NeonThemeMode = NeonThemeMode.GOLDEN_NEON,
    val language: AssistantLanguage = AssistantLanguage.ENGLISH,
    val wakeWordEnabled: Boolean = false,
    val autoSpeak: Boolean = true,
    val voicePitch: Float = 1.0f,
    val speechRate: Float = 1.0f,
    val researchMode: Boolean = false,
    val weatherCity: String = "",
    val selectedVoiceName: String = ""
)

data class SystemTelemetry(
    val cpuUsagePercent: Int = 0,
    val cpuCoreCount: Int = 8,
    val cpuCoreLoads: List<List<Float>> = emptyList(),
    val ramUsedMb: Long = 0L,
    val ramTotalMb: Long = 1L,
    val ramPercent: Int = 0,
    val batteryPercent: Int = 0,
    val batteryCharging: Boolean = false,
    val batteryTempC: Float = 0f,
    val storageFreeBytes: Long = 0L,
    val storageTotalBytes: Long = 1L,
    val storageUsedBytes: Long = 0L,
    val storageBuckets: List<StorageBucket> = emptyList(),
    val networkLabel: String = "Offline",
    val networkConnected: Boolean = false,
    val linkDownKbps: Int = 0,
    val linkUpKbps: Int = 0,
    val measuredDownloadMbps: Float? = null,
    val measuredPingMs: Int? = null,
    val measuringSpeed: Boolean = false,
    val deviceModel: String = "",
    val androidVersion: String = "",
    val apiLevel: Int = 0,
    val hardwareBoard: String = "",
    val flashlightOn: Boolean = false,
    val flashlightAvailable: Boolean = false
)

data class StorageBucket(
    val code: String,
    val label: String,
    val freeGb: Float,
    val usedPercent: Float,
    val warning: Boolean = false
)

data class InstalledAppEntry(
    val label: String,
    val packageName: String
)

sealed interface StreamState<out T> {
    data object Loading : StreamState<Nothing>
    data class Success<T>(val data: T) : StreamState<T>
    data class Error(val message: String) : StreamState<Nothing>
}
