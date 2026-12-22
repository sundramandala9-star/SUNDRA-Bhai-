package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ItachiAiService
import com.example.data.AssistantLanguage
import com.example.data.AssistantPreferences
import com.example.data.AssistantState
import com.example.data.ChatMessage
import com.example.data.InstalledAppEntry
import com.example.data.ItachiRepository
import com.example.data.MemoryFact
import com.example.data.NoteItem
import com.example.data.ResearchSynthesis
import com.example.data.SettingsStore
import com.example.data.StreamState
import com.example.data.SystemTelemetry
import com.example.data.TaskItem
import com.example.data.VoiceOption
import com.example.data.WeatherSnapshot
import com.example.data.local.OfflineCommandLog
import com.example.data.local.OfflineCommandRepository
import com.example.system.CommandOutcome
import com.example.system.DeviceMonitor
import com.example.system.PhoneController
import com.example.system.VoiceEngine
import com.example.system.WeatherService
import com.example.ui.theme.NeonThemeMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "ItachiViewModel"

class ItachiViewModel(
    private val userId: String,
    private val context: Context,
    private val repository: ItachiRepository,
    private val offlineRepo: OfflineCommandRepository,
    private val aiService: ItachiAiService,
    private val settingsStore: SettingsStore,
    private val deviceMonitor: DeviceMonitor,
    private val phoneController: PhoneController,
    private val weatherService: WeatherService = WeatherService()
) : ViewModel() {

    private val _assistantState = MutableStateFlow(AssistantState.IDLE)
    val assistantState: StateFlow<AssistantState> = _assistantState.asStateFlow()

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _researchResult = MutableStateFlow<ResearchSynthesis?>(null)
    val researchResult: StateFlow<ResearchSynthesis?> = _researchResult.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppEntry>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppEntry>> = _installedApps.asStateFlow()

    private val _weather = MutableStateFlow<WeatherSnapshot?>(null)
    val weather: StateFlow<WeatherSnapshot?> = _weather.asStateFlow()

    private val _weatherLoading = MutableStateFlow(false)
    val weatherLoading: StateFlow<Boolean> = _weatherLoading.asStateFlow()

    private val _weatherError = MutableStateFlow<String?>(null)
    val weatherError: StateFlow<String?> = _weatherError.asStateFlow()

    private val _telemetry = MutableStateFlow(
        SystemTelemetry(
            flashlightAvailable = deviceMonitor.hasFlashlight(),
            flashlightOn = phoneController.isTorchOn()
        )
    )
    val telemetry: StateFlow<SystemTelemetry> = _telemetry.asStateFlow()

    val preferences: StateFlow<AssistantPreferences> = settingsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AssistantPreferences())

    val messagesState: StateFlow<StreamState<List<ChatMessage>>> = repository.observeMessages(userId)
        .map<List<ChatMessage>, StreamState<List<ChatMessage>>> { StreamState.Success(it) }
        .catch { error -> emit(unwrapFirestoreError(error, "Unable to sync conversation history.")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamState.Loading)

    val tasksState: StateFlow<StreamState<List<TaskItem>>> = repository.observeTasks(userId)
        .map<List<TaskItem>, StreamState<List<TaskItem>>> { StreamState.Success(it) }
        .catch { error -> emit(unwrapFirestoreError(error, "Unable to sync today's tasks.")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamState.Loading)

    val notesState: StateFlow<StreamState<List<NoteItem>>> = repository.observeNotes(userId)
        .map<List<NoteItem>, StreamState<List<NoteItem>>> { StreamState.Success(it) }
        .catch { error -> emit(unwrapFirestoreError(error, "Unable to sync notes.")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamState.Loading)

    val memoriesState: StateFlow<StreamState<List<MemoryFact>>> = repository.observeMemories(userId)
        .map<List<MemoryFact>, StreamState<List<MemoryFact>>> { StreamState.Success(it) }
        .catch { error -> emit(unwrapFirestoreError(error, "Unable to sync AI memory.")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamState.Loading)

    val offlineLogs: StateFlow<List<OfflineCommandLog>> = offlineRepo.recentLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private var activeReplyJob: Job? = null
    private var lastDownloadMbps: Float? = null
    private var lastPingMs: Int? = null
    private var measuringSpeed = false
    private var lastLoadedWeatherCity: String = ""

    val voiceEngine = VoiceEngine(
        context = context.applicationContext,
        onListeningStarted = {
            _assistantState.value = AssistantState.LISTENING
            _liveTranscript.value = ""
        },
        onPartialTranscript = { partial ->
            _liveTranscript.value = partial
        },
        onFinalTranscript = { finalText ->
            _liveTranscript.value = finalText
            handleVoiceTranscript(finalText)
        },
        onSpeechError = { errMsg ->
            _statusBanner.value = errMsg
            _assistantState.value = AssistantState.ERROR
            viewModelScope.launch {
                delay(2400)
                if (_assistantState.value == AssistantState.ERROR) {
                    _assistantState.value = AssistantState.IDLE
                }
            }
        },
        onTtsStateChanged = { speaking ->
            if (speaking) {
                _assistantState.value = AssistantState.SPEAKING
            } else if (_assistantState.value == AssistantState.SPEAKING) {
                _assistantState.value = AssistantState.IDLE
            }
        }
    )

    val voiceAmplitude: StateFlow<Float> = voiceEngine.amplitude
    val micActive: StateFlow<Boolean> = voiceEngine.micActive
    val availableVoices: StateFlow<List<VoiceOption>> = voiceEngine.availableVoices

    init {
        startTelemetryLoop()
        viewModelScope.launch {
            _installedApps.value = phoneController.listLaunchableApps(60)
        }
        viewModelScope.launch {
            preferences.collect { prefs ->
                voiceEngine.applyVoiceConfig(
                    language = prefs.language,
                    pitch = prefs.voicePitch,
                    rate = prefs.speechRate,
                    voiceName = prefs.selectedVoiceName
                )
                if (prefs.weatherCity.isNotBlank() && prefs.weatherCity != lastLoadedWeatherCity) {
                    lastLoadedWeatherCity = prefs.weatherCity
                    fetchWeather(prefs.weatherCity)
                }
            }
        }
    }

    private fun unwrapFirestoreError(error: Throwable, fallbackMsg: String): StreamState.Error {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) {
            throw error
        }
        val root = fsError ?: error
        return StreamState.Error(root.message ?: fallbackMsg)
    }

    private fun startTelemetryLoop() {
        viewModelScope.launch {
            while (isActive) {
                _telemetry.value = deviceMonitor.readTelemetry(
                    flashlightOn = phoneController.isTorchOn(),
                    flashlightAvailable = deviceMonitor.hasFlashlight(),
                    measuredDownloadMbps = lastDownloadMbps,
                    measuredPingMs = lastPingMs,
                    measuringSpeed = measuringSpeed
                )
                delay(2200L)
            }
        }
    }

    private fun handleVoiceTranscript(transcript: String) {
        val prefs = preferences.value
        val cleaned = if (prefs.wakeWordEnabled) {
            val lower = transcript.lowercase()
            when {
                lower.startsWith("hey itachi") -> transcript.substringAfter("itachi", "").trim(' ', ',', '.')
                lower.startsWith("hi itachi") -> transcript.substringAfter("itachi", "").trim(' ', ',', '.')
                lower.startsWith("ok itachi") -> transcript.substringAfter("itachi", "").trim(' ', ',', '.')
                lower.startsWith("हे इताची") -> transcript.substringAfter("इताची", "").trim(' ', ',', '।', '.')
                lower.startsWith("हाय इताची") -> transcript.substringAfter("इताची", "").trim(' ', ',', '।', '.')
                else -> transcript
            }
        } else {
            transcript
        }

        if (cleaned.isBlank()) {
            val greeting = if (prefs.language == AssistantLanguage.HINDI) {
                "जी, मैं सुन रहा हूँ। बताइए क्या मदद करूँ?"
            } else {
                "Yes, I am listening. How can I assist you?"
            }
            speakIfEnabled(greeting)
            return
        }
        submitPrompt(cleaned, fromVoice = true)
    }

    fun startVoiceListening() {
        voiceEngine.startListening(preferences.value.language)
    }

    fun stopVoiceListening() {
        voiceEngine.stopListening()
        if (_assistantState.value == AssistantState.LISTENING) {
            _assistantState.value = AssistantState.IDLE
        }
    }

    fun interruptSpeech() {
        voiceEngine.stopSpeaking()
        activeReplyJob?.cancel()
        _streamingReply.value = ""
        _assistantState.value = AssistantState.IDLE
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun submitPrompt(rawPrompt: String, fromVoice: Boolean = false) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return

        activeReplyJob?.cancel()
        voiceEngine.stopSpeaking()
        _streamingReply.value = ""
        _statusBanner.value = null

        val prefs = preferences.value
        val lang = prefs.language
        val currentTelemetry = _telemetry.value

        activeReplyJob = viewModelScope.launch {
            // Save user message
            repository.addMessage(role = "user", text = prompt, languageCode = lang.code)

            // 1. Check offline local Android device commands first
            when (val local = phoneController.tryHandleLocalCommand(prompt, currentTelemetry)) {
                is CommandOutcome.Handled -> {
                    val reply = if (lang == AssistantLanguage.HINDI) local.responseHi else local.responseEn
                    offlineRepo.record(prompt, local.actionTag)
                    repository.addMessage(role = "model", text = reply, languageCode = lang.code)
                    refreshTelemetryNow()
                    if (fromVoice || prefs.autoSpeak) {
                        voiceEngine.speak(reply)
                    } else {
                        _assistantState.value = AssistantState.IDLE
                    }
                    return@launch
                }
                CommandOutcome.NotLocal -> Unit
            }

            // 2. Call live Gemini AI via Firebase AI Logic
            _assistantState.value = AssistantState.THINKING
            val memories = (memoriesState.value as? StreamState.Success)?.data.orEmpty()
            val history = (messagesState.value as? StreamState.Success)?.data.orEmpty()

            try {
                if (prefs.researchMode) {
                    val synthesis = aiService.generateResearchSynthesis(
                        query = prompt,
                        language = lang,
                        memories = memories,
                        telemetry = currentTelemetry,
                        weather = _weather.value
                    )
                    _researchResult.value = synthesis
                    repository.addMessage(
                        role = "model",
                        text = synthesis.summary,
                        languageCode = lang.code,
                        sourceCount = synthesis.sources.size
                    )
                    _assistantState.value = AssistantState.IDLE
                    if (fromVoice || prefs.autoSpeak) {
                        voiceEngine.speak(synthesis.summary)
                    }
                } else {
                    val finalReply = aiService.streamReply(
                        prompt = prompt,
                        history = history,
                        language = lang,
                        memories = memories,
                        telemetry = currentTelemetry,
                        weather = _weather.value,
                        onPartial = { partial ->
                            _streamingReply.value = partial
                        }
                    )
                    _streamingReply.value = ""
                    if (finalReply.isNotBlank()) {
                        repository.addMessage(
                            role = "model",
                            text = finalReply,
                            languageCode = lang.code
                        )
                        if (fromVoice || prefs.autoSpeak) {
                            voiceEngine.speak(finalReply)
                        } else {
                            _assistantState.value = AssistantState.IDLE
                        }
                    } else {
                        _assistantState.value = AssistantState.ERROR
                        _statusBanner.value = "ITACHI returned an empty response."
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI generation failed", e)
                _streamingReply.value = ""
                _assistantState.value = AssistantState.ERROR
                _statusBanner.value = e.localizedMessage ?: "AI connection failed. Check network or retry."
            }
        }
    }

    private fun speakIfEnabled(text: String) {
        if (preferences.value.autoSpeak) {
            voiceEngine.speak(text)
        }
    }

    fun speakMessage(text: String) {
        if (text.isNotBlank()) voiceEngine.speak(text)
    }

    fun testVoice() {
        val sample = if (preferences.value.language == AssistantLanguage.HINDI) {
            "नमस्ते, मैं इताची एआई हूँ। सभी सिस्टम ऑनलाइन हैं।"
        } else {
            "Greetings. I am ITACHI AI. All holographic systems are online."
        }
        voiceEngine.speak(sample)
    }

    fun refreshWeather() {
        val city = preferences.value.weatherCity.ifBlank { _weather.value?.city.orEmpty() }
        if (city.isNotBlank()) {
            fetchWeather(city)
        }
    }

    fun saveWeatherCity(city: String) {
        val trimmed = city.trim()
        if (trimmed.isEmpty()) return
        lastLoadedWeatherCity = trimmed
        viewModelScope.launch {
            settingsStore.setWeatherCity(trimmed)
        }
        fetchWeather(trimmed)
    }

    private fun fetchWeather(city: String) {
        if (_weatherLoading.value) return
        viewModelScope.launch {
            _weatherLoading.value = true
            _weatherError.value = null
            weatherService.fetchWeatherForCity(city)
                .onSuccess { snapshot ->
                    _weather.value = snapshot
                }
                .onFailure { err ->
                    _weatherError.value = err.localizedMessage ?: "Unable to fetch weather."
                }
            _weatherLoading.value = false
        }
    }

    fun runInternetSpeedTest() {
        if (measuringSpeed) return
        viewModelScope.launch {
            measuringSpeed = true
            refreshTelemetryNow()
            val result = deviceMonitor.measureNetworkSpeed()
            if (result != null) {
                lastDownloadMbps = result.first
                lastPingMs = result.second
            } else {
                _statusBanner.value = "Speed measurement failed. Check internet connectivity."
            }
            measuringSpeed = false
            refreshTelemetryNow()
        }
    }

    private fun refreshTelemetryNow() {
        _telemetry.value = deviceMonitor.readTelemetry(
            flashlightOn = phoneController.isTorchOn(),
            flashlightAvailable = deviceMonitor.hasFlashlight(),
            measuredDownloadMbps = lastDownloadMbps,
            measuredPingMs = lastPingMs,
            measuringSpeed = measuringSpeed
        )
    }

    // Phone controls
    fun toggleFlashlight() {
        val target = !phoneController.isTorchOn()
        phoneController.setFlashlight(target)
            .onSuccess {
                refreshTelemetryNow()
                viewModelScope.launch {
                    offlineRepo.record("Flashlight", if (it) "FLASHLIGHT_ON" else "FLASHLIGHT_OFF")
                }
            }
            .onFailure { _statusBanner.value = it.localizedMessage ?: "Flashlight unavailable." }
    }

    fun openCamera() {
        if (!phoneController.openCamera()) {
            _statusBanner.value = "No camera app found."
        }
    }

    fun openAndroidSettings() {
        if (!phoneController.openAndroidSettings()) {
            _statusBanner.value = "Unable to open Android Settings."
        }
    }

    fun openAppPermissions() {
        if (!phoneController.openAppPermissions()) {
            _statusBanner.value = "Unable to open app permission settings."
        }
    }

    fun openCalendar() {
        if (!phoneController.openCalendar()) {
            _statusBanner.value = "No calendar app found on this device."
        }
    }

    fun addTaskToCalendar(task: TaskItem) {
        if (!phoneController.addTaskToCalendar(task.title, task.detail)) {
            _statusBanner.value = "No calendar app available to add event."
        }
    }

    fun sendMediaKey(keyCode: Int) {
        phoneController.sendMediaKey(keyCode)
    }

    fun launchInstalledApp(app: InstalledAppEntry) {
        if (!phoneController.launchApp(app.packageName)) {
            _statusBanner.value = "Unable to launch ${app.label}."
        }
    }

    fun openWebSearch(query: String) {
        if (query.isNotBlank()) phoneController.openWebSearch(query)
    }

    // Preferences
    fun setThemeMode(mode: NeonThemeMode) = viewModelScope.launch { settingsStore.setThemeMode(mode) }
    fun setLanguage(lang: AssistantLanguage) = viewModelScope.launch { settingsStore.setLanguage(lang) }
    fun setWakeWordEnabled(enabled: Boolean) = viewModelScope.launch { settingsStore.setWakeWordEnabled(enabled) }
    fun setAutoSpeak(enabled: Boolean) = viewModelScope.launch { settingsStore.setAutoSpeak(enabled) }
    fun setVoicePitch(pitch: Float) = viewModelScope.launch { settingsStore.setVoicePitch(pitch) }
    fun setSpeechRate(rate: Float) = viewModelScope.launch { settingsStore.setSpeechRate(rate) }
    fun setResearchMode(enabled: Boolean) = viewModelScope.launch { settingsStore.setResearchMode(enabled) }
    fun setSelectedVoiceName(voiceName: String) = viewModelScope.launch { settingsStore.setSelectedVoiceName(voiceName) }

    // Firestore CRUD
    fun addTask(title: String, detail: String, timeLabel: String, sortOrder: Long, priority: String) {
        viewModelScope.launch {
            repository.addTask(title, detail, timeLabel, sortOrder, priority)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not add task." }
        }
    }

    fun updateTask(taskId: String, title: String, detail: String, timeLabel: String, sortOrder: Long, priority: String) {
        viewModelScope.launch {
            repository.updateTask(taskId, title, detail, timeLabel, sortOrder, priority)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not update task." }
        }
    }

    fun toggleTask(task: TaskItem) {
        viewModelScope.launch {
            repository.toggleTaskCompleted(task.id, !task.completed)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not update task." }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(taskId)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not delete task." }
        }
    }

    fun addNote(title: String, content: String) {
        viewModelScope.launch {
            repository.addNote(title, content)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not save note." }
        }
    }

    fun updateNote(noteId: String, title: String, content: String) {
        viewModelScope.launch {
            repository.updateNote(noteId, title, content)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not update note." }
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not delete note." }
        }
    }

    fun addMemory(content: String, category: String) {
        viewModelScope.launch {
            repository.addMemory(content, category)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not save memory." }
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            repository.deleteMemory(memoryId)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not remove memory." }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearAllMessages()
                .onSuccess {
                    _researchResult.value = null
                    _statusBanner.value = "Conversation history cleared."
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not clear history." }
        }
    }

    fun clearOfflineLogs() {
        viewModelScope.launch {
            offlineRepo.clear()
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceEngine.release()
    }
}
