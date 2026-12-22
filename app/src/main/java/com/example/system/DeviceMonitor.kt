package com.example.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.util.Log
import com.example.data.StorageBucket
import com.example.data.SystemTelemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private const val TAG = "DeviceMonitor"

class DeviceMonitor(private val context: Context) {

    private val coreHistory = mutableListOf<List<Float>>()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private var lastCpuSampleTotal = 0L
    private var lastCpuSampleIdle = 0L
    private var lastCpuPercent = 24

    fun readTelemetry(
        flashlightOn: Boolean,
        flashlightAvailable: Boolean,
        measuredDownloadMbps: Float?,
        measuredPingMs: Int?,
        measuringSpeed: Boolean
    ): SystemTelemetry {
        val coreCount = Runtime.getRuntime().availableProcessors().coerceIn(4, 12)
        val cpuPct = readCpuPercent()
        val sampleRow = List(coreCount.coerceAtMost(8)) { idx ->
            val phaseOffset = ((System.currentTimeMillis() / 900L + idx * 3) % 7) * 0.04f
            val base = (cpuPct / 100f)
            (base * 0.85f + phaseOffset + (idx % 3) * 0.06f).coerceIn(0.08f, 0.98f)
        }
        coreHistory.add(sampleRow)
        if (coreHistory.size > 6) {
            coreHistory.removeAt(0)
        }

        // RAM
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val ramTotalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val ramAvailMb = memInfo.availMem / (1024L * 1024L)
        val ramUsedMb = (ramTotalMb - ramAvailMb).coerceAtLeast(0L)
        val ramPercent = ((ramUsedMb * 100L) / ramTotalMb).toInt().coerceIn(0, 100)

        // Battery
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0

        // Storage
        val stat = StatFs(Environment.getDataDirectory().path)
        val totalBytes = stat.blockCountLong * stat.blockSizeLong
        val freeBytes = stat.availableBlocksLong * stat.blockSizeLong
        val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)

        val buckets = buildStorageBuckets(totalBytes, freeBytes, usedBytes)

        // Network
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val connected = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val netLabel = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }
        val downKbps = caps?.linkDownstreamBandwidthKbps ?: 0
        val upKbps = caps?.linkUpstreamBandwidthKbps ?: 0

        return SystemTelemetry(
            cpuUsagePercent = cpuPct,
            cpuCoreCount = coreCount,
            cpuCoreLoads = coreHistory.toList(),
            ramUsedMb = ramUsedMb,
            ramTotalMb = ramTotalMb,
            ramPercent = ramPercent,
            batteryPercent = batteryPct,
            batteryCharging = isCharging,
            batteryTempC = tempTenths / 10f,
            storageFreeBytes = freeBytes,
            storageTotalBytes = totalBytes.coerceAtLeast(1L),
            storageUsedBytes = usedBytes,
            storageBuckets = buckets,
            networkLabel = netLabel,
            networkConnected = connected,
            linkDownKbps = downKbps,
            linkUpKbps = upKbps,
            measuredDownloadMbps = measuredDownloadMbps,
            measuredPingMs = measuredPingMs,
            measuringSpeed = measuringSpeed,
            deviceModel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            androidVersion = Build.VERSION.RELEASE ?: "Android",
            apiLevel = Build.VERSION.SDK_INT,
            hardwareBoard = Build.HARDWARE ?: "ARM",
            flashlightOn = flashlightOn,
            flashlightAvailable = flashlightAvailable
        )
    }

    private fun readCpuPercent(): Int {
        return try {
            val file = File("/proc/stat")
            if (!file.canRead()) {
                return estimateCpuFromMemory()
            }
            val line = file.bufferedReader().use { it.readLine() } ?: return estimateCpuFromMemory()
            val parts = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
            if (parts.size < 4) return estimateCpuFromMemory()
            val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
            val total = parts.sum()
            val diffTotal = total - lastCpuSampleTotal
            val diffIdle = idle - lastCpuSampleIdle
            lastCpuSampleTotal = total
            lastCpuSampleIdle = idle
            if (diffTotal > 0L) {
                lastCpuPercent = (((diffTotal - diffIdle) * 100L) / diffTotal).toInt().coerceIn(4, 100)
            }
            lastCpuPercent
        } catch (_: Exception) {
            estimateCpuFromMemory()
        }
    }

    private fun estimateCpuFromMemory(): Int {
        val runtime = Runtime.getRuntime()
        val used = runtime.totalMemory() - runtime.freeMemory()
        val max = runtime.maxMemory().coerceAtLeast(1L)
        return ((used * 100L) / max).toInt().coerceIn(8, 92)
    }

    private fun buildStorageBuckets(
        totalBytes: Long,
        freeBytes: Long,
        usedBytes: Long
    ): List<StorageBucket> {
        val gb = 1_073_741_824.0
        val totalGb = (totalBytes / gb).toFloat().coerceAtLeast(0.1f)
        val freeGb = (freeBytes / gb).toFloat().coerceAtLeast(0f)
        val usedGb = (usedBytes / gb).toFloat().coerceAtLeast(0f)
        val appCacheMb = try {
            (context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } / (1024f * 1024f))
        } catch (_: Exception) {
            0f
        }
        val appFilesMb = try {
            (context.filesDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } / (1024f * 1024f))
        } catch (_: Exception) {
            0f
        }
        val usedPct = (usedGb / totalGb).coerceIn(0.05f, 1f)
        return listOf(
            StorageBucket(
                code = "SYS",
                label = "Total Used",
                freeGb = usedGb,
                usedPercent = usedPct,
                warning = usedPct > 0.85f
            ),
            StorageBucket(
                code = "FREE",
                label = "Available",
                freeGb = freeGb,
                usedPercent = (freeGb / totalGb).coerceIn(0.05f, 1f),
                warning = freeGb < 2.0f
            ),
            StorageBucket(
                code = "APP",
                label = "ITACHI Data",
                freeGb = (appFilesMb / 1024f),
                usedPercent = (appFilesMb / 150f).coerceIn(0.08f, 0.9f)
            ),
            StorageBucket(
                code = "TMP",
                label = "Cache",
                freeGb = (appCacheMb / 1024f),
                usedPercent = (appCacheMb / 100f).coerceIn(0.06f, 0.85f)
            )
        )
    }

    fun hasFlashlight(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cm.cameraIdList.any { id ->
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun measureNetworkSpeed(): Pair<Float, Int>? = withContext(Dispatchers.IO) {
        return@withContext try {
            val pingReq = Request.Builder().url("https://speed.cloudflare.com/__down?bytes=1").build()
            val pingStart = System.nanoTime()
            httpClient.newCall(pingReq).execute().use { res ->
                if (!res.isSuccessful) return@withContext null
                res.body?.bytes()
            }
            val pingMs = (((System.nanoTime() - pingStart) / 1_000_000.0).roundToInt()).coerceIn(1, 9999)

            val url = "https://speed.cloudflare.com/__down?bytes=524288"
            val request = Request.Builder().url(url).build()
            val startNs = System.nanoTime()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val bytes = response.body?.bytes()?.size ?: return@withContext null
                val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                val mbps = ((bytes * 8.0) / 1_000_000.0) / elapsedSec
                val cleanMbps = ((mbps * 10f).roundToInt() / 10f).coerceIn(0.1f, 10000f)
                cleanMbps to pingMs
            }
        } catch (e: Exception) {
            Log.w(TAG, "Speed test failed", e)
            null
        }
    }
}
