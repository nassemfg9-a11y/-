package com.example.device

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import com.example.domain.DeviceSnapshot
import java.util.Locale
import kotlin.math.roundToInt

class DeviceInfoProvider(private val context: Context) {

    fun captureSnapshot(): DeviceSnapshot {
        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalStorage = statFs.totalBytes
        val freeStorage = statFs.availableBytes
        val usedStorage = (totalStorage - freeStorage).coerceAtLeast(0L)

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memoryInfo)

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPercent = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt() else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val networkStatus = readNetworkStatus()

        return DeviceSnapshot(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE ?: "?",
            sdkInt = Build.VERSION.SDK_INT,
            storageTotalBytes = totalStorage,
            storageFreeBytes = freeStorage,
            storageUsedBytes = usedStorage,
            ramTotalBytes = memoryInfo.totalMem,
            ramAvailableBytes = memoryInfo.availMem,
            batteryPercent = batteryPercent,
            isCharging = isCharging,
            networkStatus = networkStatus,
            localeSummary = Locale.getDefault().displayName
        )
    }

    private fun readNetworkStatus(): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return "Unknown"
        val active = cm.activeNetwork ?: return "Offline"
        val caps = cm.getNetworkCapabilities(active) ?: return "Offline"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }
    }

    fun generateOptimizationTips(
        snapshot: DeviceSnapshot,
        duplicateCount: Int,
        isArabic: Boolean
    ): List<String> {
        val tips = mutableListOf<String>()
        val usedRatio = if (snapshot.storageTotalBytes > 0L) {
            snapshot.storageUsedBytes.toFloat() / snapshot.storageTotalBytes.toFloat()
        } else 0f

        if (usedRatio >= 0.85f) {
            tips.add(
                if (isArabic) "تحذير: مساحة التخزين ممتلئة بنسبة ${(usedRatio * 100).roundToInt()}%. يُنصح بمراجعة الفيديوهات الكبيرة وتنزيلات التطبيقات."
                else "High usage: Storage is ${(usedRatio * 100).roundToInt()}% full. Review large videos and Downloads."
            )
        } else if (usedRatio >= 0.65f) {
            tips.add(
                if (isArabic) "المساحة المستخدمة ${(usedRatio * 100).roundToInt()}%. تنظيم الملفات حسب النوع يساعدك في العثور على الملفات الكبيرة بسهولة."
                else "Storage is ${(usedRatio * 100).roundToInt()}% used. Organizing files by type helps spot heavy media."
            )
        } else {
            tips.add(
                if (isArabic) "حالة التخزين ممتازة (${(usedRatio * 100).roundToInt()}% مستخدم)."
                else "Storage health looks good (${(usedRatio * 100).roundToInt()}% used)."
            )
        }

        if (duplicateCount > 0) {
            tips.add(
                if (isArabic) "تم رصد $duplicateCount مجموعة ملفات محتملة التكرار في المجلد المختار. راجعها يدويًا قبل الحذف."
                else "Detected $duplicateCount potential duplicate group(s) in the selected folder. Review them manually before deleting."
            )
        }

        tips.add(
            if (isArabic) "استخدم شاشة التخزين الرسمية في إعدادات أندرويد لتفريغ ذاكرة التخزين المؤقت للتطبيقات بأمان."
            else "Open Android's official Storage settings to safely inspect app caches and unused apps."
        )

        if (snapshot.batteryPercent in 1..20 && !snapshot.isCharging) {
            tips.add(
                if (isArabic) "البطارية منخفضة (${snapshot.batteryPercent}%). يُفضل تفعيل وضع توفير الطاقة من إعدادات البطارية."
                else "Battery is low (${snapshot.batteryPercent}%). Consider enabling Battery Saver in system settings."
            )
        }

        return tips
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unitIdx = 0
    while (value >= 1024.0 && unitIdx < units.lastIndex) {
        value /= 1024.0
        unitIdx++
    }
    return if (unitIdx == 0) "${value.toLong()} ${units[unitIdx]}"
    else String.format(Locale.US, "%.1f %s", value, units[unitIdx])
}
