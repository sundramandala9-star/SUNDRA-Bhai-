package com.example.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.content.ContentUris
import android.net.Uri
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import com.example.data.InstalledAppEntry
import com.example.data.SystemTelemetry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "PhoneController"

sealed interface CommandOutcome {
    data class Handled(val responseEn: String, val responseHi: String, val actionTag: String) : CommandOutcome
    data object NotLocal : CommandOutcome
}

class PhoneController(private val context: Context) {

    private var torchEnabled = false

    fun isTorchOn(): Boolean = torchEnabled

    fun findFlashCameraId(): String? {
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
            null
        }
    }

    fun setFlashlight(on: Boolean): Result<Boolean> {
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = findFlashCameraId()
                ?: return Result.failure(IllegalStateException("Flashlight hardware not available on this device."))
            cm.setTorchMode(cameraId, on)
            torchEnabled = on
            Result.success(on)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to toggle flashlight", e)
            Result.failure(e)
        }
    }

    fun openCamera(): Boolean {
        return try {
            val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to open camera", e)
            false
        }
    }

    fun openAndroidSettings(): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to open settings", e)
            false
        }
    }

    fun openWebSearch(query: String): Boolean {
        return try {
            val encoded = Uri.encode(query.trim())
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to launch web search", e)
            false
        }
    }

    fun openAppPermissions(): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to open app permission settings", e)
            false
        }
    }

    fun openCalendar(): Boolean {
        return try {
            val builder = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
            ContentUris.appendId(builder, System.currentTimeMillis())
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = builder.build()
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to open calendar", e)
            false
        }
    }

    fun addTaskToCalendar(title: String, detail: String): Boolean {
        return try {
            val startMs = System.currentTimeMillis() + 30 * 60 * 1000L
            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.Events.TITLE, title)
                putExtra(CalendarContract.Events.DESCRIPTION, detail)
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMs + 30 * 60 * 1000L)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to insert calendar event", e)
            false
        }
    }

    fun adjustVolume(direction: Int): Boolean {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to adjust volume", e)
            false
        }
    }

    fun sendMediaKey(keyCode: Int): Boolean {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            true
        } catch (e: Exception) {
            Log.w(TAG, "Media key dispatch failed", e)
            false
        }
    }

    fun listLaunchableApps(limit: Int = 60): List<InstalledAppEntry> {
        return try {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == context.packageName) return@mapNotNull null
                    val label = info.loadLabel(pm).toString().ifBlank { pkg }
                    InstalledAppEntry(label = label, packageName = pkg)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
                .take(limit)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to list launchable apps", e)
            emptyList()
        }
    }

    fun launchApp(packageName: String): Boolean {
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to launch app $packageName", e)
            false
        }
    }

    fun tryHandleLocalCommand(rawText: String, telemetry: SystemTelemetry): CommandOutcome {
        val q = rawText.trim().lowercase()

        // Flashlight ON
        if ((q.contains("flashlight") || q.contains("torch") || q.contains("टॉर्च") || q.contains("लाइट")) &&
            (q.contains("on") || q.contains("enable") || q.contains("चालू") || q.contains("जला"))
        ) {
            val res = setFlashlight(true)
            return if (res.isSuccess) {
                CommandOutcome.Handled("Flashlight turned ON.", "टॉर्च चालू कर दी गई है।", "FLASHLIGHT_ON")
            } else {
                CommandOutcome.Handled(
                    "Flashlight is unavailable on this device.",
                    "इस डिवाइस पर टॉर्च उपलब्ध नहीं है।",
                    "FLASHLIGHT_UNAVAILABLE"
                )
            }
        }

        // Flashlight OFF
        if ((q.contains("flashlight") || q.contains("torch") || q.contains("टॉर्च") || q.contains("लाइट")) &&
            (q.contains("off") || q.contains("disable") || q.contains("बंद"))
        ) {
            val res = setFlashlight(false)
            return if (res.isSuccess) {
                CommandOutcome.Handled("Flashlight turned OFF.", "टॉर्च बंद कर दी गई है।", "FLASHLIGHT_OFF")
            } else {
                CommandOutcome.Handled(
                    "Flashlight control is unavailable.",
                    "टॉर्च कंट्रोल उपलब्ध नहीं है।",
                    "FLASHLIGHT_UNAVAILABLE"
                )
            }
        }

        // Open Camera
        if ((q.contains("open") || q.contains("खोल")) && (q.contains("camera") || q.contains("कैमरा"))) {
            val ok = openCamera()
            return if (ok) {
                CommandOutcome.Handled("Opening camera now.", "कैमरा खोल रहा हूँ।", "OPEN_CAMERA")
            } else {
                CommandOutcome.Handled("No camera app found.", "कैमरा ऐप नहीं मिला।", "CAMERA_MISSING")
            }
        }

        // Open Settings
        if ((q.contains("open") || q.contains("खोल")) && (q.contains("settings") || q.contains("सेटिंग"))) {
            val ok = openAndroidSettings()
            return if (ok) {
                CommandOutcome.Handled("Opening Android Settings.", "एंड्रॉइड सेटिंग्स खोल रहा हूँ।", "OPEN_SETTINGS")
            } else {
                CommandOutcome.Handled("Could not open Settings.", "सेटिंग्स नहीं खुल सकी।", "SETTINGS_ERROR")
            }
        }

        // Battery status
        if (q.contains("battery") || q.contains("बैटरी")) {
            val chargeEn = if (telemetry.batteryCharging) "and charging" else "and discharging"
            val chargeHi = if (telemetry.batteryCharging) "और चार्ज हो रही है" else "और बैटरी पर चल रही है"
            return CommandOutcome.Handled(
                "Battery is at ${telemetry.batteryPercent}% $chargeEn.",
                "आपकी बैटरी ${telemetry.batteryPercent}% है $chargeHi।",
                "BATTERY_STATUS"
            )
        }

        // Storage status
        if (q.contains("storage") || q.contains("space") || q.contains("स्टोरेज")) {
            val freeGb = String.format("%.1f", telemetry.storageFreeBytes / 1_073_741_824.0)
            val totalGb = String.format("%.1f", telemetry.storageTotalBytes / 1_073_741_824.0)
            return CommandOutcome.Handled(
                "Storage status: $freeGb GB free out of $totalGb GB.",
                "स्टोरेज स्थिति: $totalGb जीबी में से $freeGb जीबी खाली है।",
                "STORAGE_STATUS"
            )
        }

        // Media controls
        if (q.contains("pause music") || q.contains("stop music") || q.contains("play music") || q.contains("toggle media")) {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            return CommandOutcome.Handled("Toggled media playback.", "मीडिया प्ले/पॉज़ कर दिया गया है।", "MEDIA_PLAY_PAUSE")
        }
        if (q.contains("next song") || q.contains("next track")) {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            return CommandOutcome.Handled("Skipped to next track.", "अगला गाना चला दिया गया है।", "MEDIA_NEXT")
        }
        if (q.contains("previous song") || q.contains("previous track")) {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            return CommandOutcome.Handled("Returned to previous track.", "पिछला गाना चला दिया गया है।", "MEDIA_PREV")
        }

        // Open Calendar
        if ((q.contains("open") || q.contains("show") || q.contains("खोल")) &&
            (q.contains("calendar") || q.contains("कैलेंडर"))
        ) {
            val ok = openCalendar()
            return if (ok) {
                CommandOutcome.Handled("Opening your calendar.", "आपका कैलेंडर खोल रहा हूँ।", "OPEN_CALENDAR")
            } else {
                CommandOutcome.Handled("No calendar app found.", "कैलेंडर ऐप नहीं मिला।", "CALENDAR_MISSING")
            }
        }

        // Volume controls
        if (q.contains("volume up") || q.contains("increase volume") || q.contains("louder") || q.contains("आवाज़ बढ़ा")) {
            adjustVolume(AudioManager.ADJUST_RAISE)
            return CommandOutcome.Handled("Volume raised.", "आवाज़ बढ़ा दी गई है।", "VOLUME_UP")
        }
        if (q.contains("volume down") || q.contains("decrease volume") || q.contains("quieter") || q.contains("आवाज़ कम")) {
            adjustVolume(AudioManager.ADJUST_LOWER)
            return CommandOutcome.Handled("Volume lowered.", "आवाज़ कम कर दी गई है।", "VOLUME_DOWN")
        }
        if (q == "mute" || q.contains("mute audio") || q.contains("mute volume") || q.contains("म्यूट")) {
            adjustVolume(AudioManager.ADJUST_MUTE)
            return CommandOutcome.Handled("Audio muted.", "ऑडियो म्यूट कर दिया गया है।", "VOLUME_MUTE")
        }

        // Offline clock & date
        if (q.contains("what time") || q.contains("current time") || q == "time" || q.contains("समय")) {
            val nowTime = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
            return CommandOutcome.Handled(
                "Current time is $nowTime.",
                "अभी समय $nowTime हुआ है।",
                "OFFLINE_TIME"
            )
        }
        if (q.contains("what date") || q.contains("today's date") || q.contains("what day") || q.contains("तारीख")) {
            val nowDate = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date())
            return CommandOutcome.Handled(
                "Today is $nowDate.",
                "आज $nowDate है।",
                "OFFLINE_DATE"
            )
        }

        // Simple offline calculator (e.g. "calculate 24 * 6" or "125 + 40")
        val calcResult = tryEvaluateSimpleMath(q)
        if (calcResult != null) {
            val (expr, ans) = calcResult
            return CommandOutcome.Handled(
                "$expr equals $ans.",
                "$expr का उत्तर $ans है।",
                "OFFLINE_CALC"
            )
        }

        // Web search
        if (q.startsWith("search for ") || q.startsWith("google ")) {
            val query = rawText.substringAfter(" ").trim()
            if (query.isNotEmpty() && openWebSearch(query)) {
                return CommandOutcome.Handled(
                    "Opening web search for \"$query\".",
                    "\"$query\" के लिए वेब खोज खोल रहा हूँ।",
                    "WEB_SEARCH"
                )
            }
        }

        // Open installed app by fuzzy name match
        if (q.startsWith("open ") || q.startsWith("launch ")) {
            val target = rawText.substringAfter(" ").trim().lowercase()
            if (target.isNotEmpty()) {
                val match = listLaunchableApps(60).firstOrNull {
                    it.label.lowercase().contains(target) || target.contains(it.label.lowercase())
                }
                if (match != null && launchApp(match.packageName)) {
                    return CommandOutcome.Handled(
                        "Launching ${match.label}.",
                        "${match.label} खोल रहा हूँ।",
                        "LAUNCH_APP:${match.label}"
                    )
                }
            }
        }

        return CommandOutcome.NotLocal
    }

    private fun tryEvaluateSimpleMath(q: String): Pair<String, String>? {
        val cleaned = q
            .removePrefix("calculate ")
            .removePrefix("what is ")
            .removePrefix("compute ")
            .replace("x", "*")
            .replace("×", "*")
            .replace("÷", "/")
            .trim()
            .trimEnd('?')
        val regex = Regex("^(-?\\d+(?:\\.\\d+)?)\\s*([+\\-*/])\\s*(-?\\d+(?:\\.\\d+)?)$")
        val match = regex.matchEntire(cleaned) ?: return null
        val a = match.groupValues[1].toDoubleOrNull() ?: return null
        val op = match.groupValues[2]
        val b = match.groupValues[3].toDoubleOrNull() ?: return null
        val res = when (op) {
            "+" -> a + b
            "-" -> a - b
            "*" -> a * b
            "/" -> if (b != 0.0) a / b else return null
            else -> return null
        }
        val formatted = if (res % 1.0 == 0.0) res.toLong().toString() else String.format(Locale.US, "%.2f", res)
        return "$a $op $b" to formatted
    }
}
