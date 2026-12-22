package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.ItachiAiService
import com.example.core.configureAppCheck
import com.example.data.AssistantLanguage
import com.example.data.AssistantState
import com.example.data.HudTab
import com.example.data.ItachiRepository
import com.example.data.SettingsStore
import com.example.data.StreamState
import com.example.data.local.OfflineCommandDatabase
import com.example.data.local.OfflineCommandRepository
import com.example.system.DeviceMonitor
import com.example.system.PhoneController
import com.example.ui.ItachiViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.HudBackdrop
import com.example.ui.components.HudStatusPill
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StorageScreen
import com.example.ui.screens.SystemScreen
import com.example.ui.screens.TalkScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.screens.TypeScreen
import com.example.ui.theme.ItachiTheme
import com.example.ui.theme.LocalHudPalette
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before Compose UI / ViewModels / Firebase calls
        configureAppCheck(this, intent)

        // STEP 2: Full-bleed edge-to-edge cockpit experience
        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val settingsStore = remember(context) { SettingsStore(context.applicationContext) }
            val prefs by settingsStore.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.AssistantPreferences()
            )
            ItachiTheme(themeMode = prefs.themeMode) {
                AppContent(settingsStore = settingsStore)
            }
        }
    }
}

@Composable
fun AppContent(settingsStore: SettingsStore) {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            ItachiCockpitRoot(
                user = currentUser!!,
                settingsStore = settingsStore
            )
        }
    }
}

@Composable
private fun ItachiCockpitRoot(
    user: FirebaseUser,
    settingsStore: SettingsStore
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: ItachiViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val db = OfflineCommandDatabase.getInstance(appContext)
                ItachiViewModel(
                    userId = user.uid,
                    context = appContext,
                    repository = ItachiRepository(appContext),
                    offlineRepo = OfflineCommandRepository(db.commandDao()),
                    aiService = ItachiAiService(),
                    settingsStore = settingsStore,
                    deviceMonitor = DeviceMonitor(appContext),
                    phoneController = PhoneController(appContext)
                )
            }
        }
    )

    val assistantState by vm.assistantState.collectAsStateWithLifecycle()
    val micActive by vm.micActive.collectAsStateWithLifecycle()
    val amplitude by vm.voiceAmplitude.collectAsStateWithLifecycle()
    val liveTranscript by vm.liveTranscript.collectAsStateWithLifecycle()
    val streamingReply by vm.streamingReply.collectAsStateWithLifecycle()
    val statusBanner by vm.statusBanner.collectAsStateWithLifecycle()
    val researchResult by vm.researchResult.collectAsStateWithLifecycle()
    val telemetry by vm.telemetry.collectAsStateWithLifecycle()
    val installedApps by vm.installedApps.collectAsStateWithLifecycle()
    val weather by vm.weather.collectAsStateWithLifecycle()
    val weatherLoading by vm.weatherLoading.collectAsStateWithLifecycle()
    val weatherError by vm.weatherError.collectAsStateWithLifecycle()
    val availableVoices by vm.availableVoices.collectAsStateWithLifecycle()
    val preferences by vm.preferences.collectAsStateWithLifecycle()
    val messagesState by vm.messagesState.collectAsStateWithLifecycle()
    val tasksState by vm.tasksState.collectAsStateWithLifecycle()
    val notesState by vm.notesState.collectAsStateWithLifecycle()
    val memoriesState by vm.memoriesState.collectAsStateWithLifecycle()
    val offlineLogs by vm.offlineLogs.collectAsStateWithLifecycle()

    var activeTab by rememberSaveable { mutableStateOf(HudTab.TALK) }

    // Return to TALK screen on system back when inside a secondary tab
    BackHandler(enabled = activeTab != HudTab.TALK) {
        activeTab = HudTab.TALK
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.startVoiceListening()
        }
    }

    fun requestOrToggleMic() {
        if (micActive) {
            vm.stopVoiceListening()
            return
        }
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            vm.startVoiceListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Live clock header formatted like reference cockpit
    var clockText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault())
        while (true) {
            val now = Date()
            clockText = timeFmt.format(now)
            dateText = dateFmt.format(now)
            delay(15_000L)
        }
    }

    val messagesList = (messagesState as? StreamState.Success)?.data.orEmpty()
    val tasksList = (tasksState as? StreamState.Success)?.data.orEmpty()
    val notesList = (notesState as? StreamState.Success)?.data.orEmpty()
    val lastModelReply = remember(messagesList) { messagesList.lastOrNull { it.role == "model" } }

    HudBackdrop {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top cockpit status rail
            CockpitHeaderBar(
                micActive = micActive,
                assistantState = assistantState,
                clockText = clockText,
                dateText = dateText,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )

            // Main screen viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "hudScreenTransition",
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 1280.dp)
                ) { tab ->
                    when (tab) {
                        HudTab.TALK -> TalkScreen(
                            assistantState = assistantState,
                            micActive = micActive,
                            amplitude = amplitude,
                            liveTranscript = liveTranscript,
                            streamingReply = streamingReply,
                            lastModelReply = lastModelReply,
                            tasksPreview = tasksList,
                            accountLabel = user.email ?: user.displayName ?: "Verified Google Account",
                            telemetry = telemetry,
                            preferences = preferences,
                            weather = weather,
                            weatherLoading = weatherLoading,
                            weatherError = weatherError,
                            statusBanner = statusBanner,
                            onToggleMic = ::requestOrToggleMic,
                            onInterrupt = vm::interruptSpeech,
                            onToggleLanguage = {
                                val next = if (preferences.language == AssistantLanguage.ENGLISH) {
                                    AssistantLanguage.HINDI
                                } else {
                                    AssistantLanguage.ENGLISH
                                }
                                vm.setLanguage(next)
                            },
                            onQuickCommand = { vm.submitPrompt(it, fromVoice = false) },
                            onToggleFlashlight = vm::toggleFlashlight,
                            onOpenCamera = vm::openCamera,
                            onOpenCalendar = vm::openCalendar,
                            onSaveWeatherCity = vm::saveWeatherCity,
                            onRefreshWeather = vm::refreshWeather,
                            onDismissBanner = vm::clearBanner
                        )
                        HudTab.TYPE -> TypeScreen(
                            messagesState = messagesState,
                            streamingReply = streamingReply,
                            assistantState = assistantState,
                            preferences = preferences,
                            researchResult = researchResult,
                            onSendPrompt = { vm.submitPrompt(it, fromVoice = false) },
                            onSpeakMessage = vm::speakMessage,
                            onToggleResearchMode = vm::setResearchMode,
                            onWebSearch = vm::openWebSearch
                        )
                        HudTab.TODAY -> TodayScreen(
                            tasksState = tasksState,
                            notesState = notesState,
                            onAddTask = vm::addTask,
                            onUpdateTask = vm::updateTask,
                            onToggleTask = vm::toggleTask,
                            onDeleteTask = vm::deleteTask,
                            onAddTaskToCalendar = vm::addTaskToCalendar,
                            onOpenCalendar = vm::openCalendar,
                            onAddNote = vm::addNote,
                            onUpdateNote = vm::updateNote,
                            onDeleteNote = vm::deleteNote
                        )
                        HudTab.SYSTEM -> SystemScreen(
                            telemetry = telemetry,
                            installedApps = installedApps,
                            onToggleFlashlight = vm::toggleFlashlight,
                            onOpenCamera = vm::openCamera,
                            onOpenSettings = vm::openAndroidSettings,
                            onMediaKey = vm::sendMediaKey,
                            onRunSpeedTest = vm::runInternetSpeedTest,
                            onLaunchApp = vm::launchInstalledApp
                        )
                        HudTab.STORAGE -> StorageScreen(
                            telemetry = telemetry,
                            offlineLogs = offlineLogs,
                            onClearOfflineLogs = vm::clearOfflineLogs
                        )
                        HudTab.ACCOUNTS -> AccountsScreen(
                            user = user,
                            memoriesState = memoriesState,
                            messageCount = messagesList.size,
                            taskCount = tasksList.size,
                            noteCount = notesList.size,
                            onAddMemory = vm::addMemory,
                            onDeleteMemory = vm::deleteMemory,
                            onSignOut = {
                                signOutUser(credentialManager, scope)
                            }
                        )
                        HudTab.SETTINGS -> SettingsScreen(
                            preferences = preferences,
                            availableVoices = availableVoices,
                            onSetTheme = vm::setThemeMode,
                            onSetLanguage = vm::setLanguage,
                            onSelectVoice = vm::setSelectedVoiceName,
                            onSetWakeWord = vm::setWakeWordEnabled,
                            onSetAutoSpeak = vm::setAutoSpeak,
                            onSetPitch = vm::setVoicePitch,
                            onSetRate = vm::setSpeechRate,
                            onTestVoice = vm::testVoice,
                            onClearHistory = vm::clearChatHistory,
                            onRequestMicPermission = {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onOpenAppPermissions = vm::openAppPermissions
                        )
                    }
                }
            }

            // Bottom floating chamfered 7-tab HUD navigation dock
            HudBottomDock(
                activeTab = activeTab,
                onSelectTab = { activeTab = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun CockpitHeaderBar(
    micActive: Boolean,
    assistantState: AssistantState,
    clockText: String,
    dateText: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    val coreText = when (assistantState) {
        AssistantState.IDLE -> stringResource(R.string.core_idle)
        AssistantState.LISTENING -> stringResource(R.string.core_listening)
        AssistantState.THINKING -> stringResource(R.string.core_thinking)
        AssistantState.SPEAKING -> stringResource(R.string.core_speaking)
        AssistantState.ERROR -> stringResource(R.string.core_error)
    }
    val coreColor = when (assistantState) {
        AssistantState.IDLE -> palette.online
        AssistantState.LISTENING -> palette.secondaryGlow
        AssistantState.THINKING -> palette.warning
        AssistantState.SPEAKING -> palette.primaryGlow
        AssistantState.ERROR -> palette.error
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        HudStatusPill(
            label = if (micActive) "Mic live" else "Mic closed",
            icon = if (micActive) Icons.Default.Mic else Icons.Default.MicOff,
            activeColor = if (micActive) palette.online else palette.textSecondary,
            modifier = Modifier.weight(1f)
        )

        // Central ITACHI Clock Module matching reference top bezel
        Surface(
            shape = CutCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp, topStart = 4.dp, topEnd = 4.dp),
            color = palette.panelStrong,
            modifier = Modifier
                .padding(horizontal = 6.dp)
                .drawBehind {
                    val c = 12.dp.toPx()
                    val path = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(size.width, 0f)
                        lineTo(size.width, size.height - c)
                        lineTo(size.width - c, size.height)
                        lineTo(c, size.height)
                        lineTo(0f, size.height - c)
                        close()
                    }
                    drawPath(path, palette.primaryGlow.copy(alpha = 0.65f), style = Stroke(1.3.dp.toPx()))
                }
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.brand_short),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primaryGlow,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = clockText.ifBlank { "--:--" },
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }

        HudStatusPill(
            label = coreText,
            icon = Icons.Default.Memory,
            activeColor = coreColor,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HudBottomDock(
    activeTab: HudTab,
    onSelectTab: (HudTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalHudPalette.current
    val items: List<Pair<HudTab, ImageVector>> = listOf(
        HudTab.TALK to Icons.Default.GraphicEq,
        HudTab.TYPE to Icons.Default.Keyboard,
        HudTab.TODAY to Icons.Default.CalendarToday,
        HudTab.SYSTEM to Icons.Default.MonitorHeart,
        HudTab.STORAGE to Icons.Default.Storage,
        HudTab.ACCOUNTS to Icons.Default.AccountCircle,
        HudTab.SETTINGS to Icons.Default.Settings
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        // Left bright cockpit rail accent
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(34.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            palette.primaryGlow.copy(alpha = 0f),
                            palette.textPrimary,
                            palette.primaryGlow,
                            palette.primaryGlow.copy(alpha = 0f)
                        )
                    )
                )
        )
        Spacer(Modifier.width(6.dp))

        Box(
            modifier = Modifier
                .weight(1f, fill = false)
                .clip(CutCornerShape(14.dp))
                .background(palette.panelStrong)
                .drawBehind {
                    val c = 14.dp.toPx()
                    val path = Path().apply {
                        moveTo(c, 0f)
                        lineTo(size.width - c, 0f)
                        lineTo(size.width, c)
                        lineTo(size.width, size.height - c)
                        lineTo(size.width - c, size.height)
                        lineTo(c, size.height)
                        lineTo(0f, size.height - c)
                        lineTo(0f, c)
                        close()
                    }
                    drawPath(path, palette.primaryGlow.copy(alpha = 0.65f), style = Stroke(1.3.dp.toPx()))
                }
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { (tab, icon) ->
                    val selected = activeTab == tab
                    Column(
                        modifier = Modifier
                            .clip(CutCornerShape(10.dp))
                            .clickable { onSelectTab(tab) }
                            .widthIn(min = 56.dp)
                            .height(60.dp)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("nav_${tab.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) {
                                        Brush.radialGradient(
                                            listOf(
                                                palette.primaryGlow.copy(alpha = 0.38f),
                                                palette.panelStrong.copy(alpha = 0.9f)
                                            )
                                        )
                                    } else {
                                        Brush.radialGradient(
                                            listOf(
                                                palette.primaryGlow.copy(alpha = 0.08f),
                                                palette.panel.copy(alpha = 0.4f)
                                            )
                                        )
                                    }
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) palette.textPrimary.copy(alpha = 0.92f) else palette.primaryGlow.copy(alpha = 0.42f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = tab.label,
                                tint = if (selected) palette.textPrimary else palette.primaryGlow.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) palette.textPrimary else palette.textSecondary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(Modifier.width(6.dp))
        // Right bright cockpit rail accent
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(34.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            palette.primaryGlow.copy(alpha = 0f),
                            palette.textPrimary,
                            palette.primaryGlow,
                            palette.primaryGlow.copy(alpha = 0f)
                        )
                    )
                )
        )
    }
}
