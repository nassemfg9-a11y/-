package com.example.device

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.example.domain.InstalledAppInfo

data class SettingShortcut(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val descAr: String,
    val descEn: String,
    val action: String
)

object DeviceSettingsHelper {
    val shortcuts = listOf(
        SettingShortcut("wifi", "إعدادات الواي فاي", "Wi-Fi Settings", "الاتصال وإدارة الشبكات", "Connect & manage networks", Settings.ACTION_WIFI_SETTINGS),
        SettingShortcut("bluetooth", "البلوتوث", "Bluetooth", "الأجهزة المقترنة", "Paired devices", Settings.ACTION_BLUETOOTH_SETTINGS),
        SettingShortcut("storage", "التخزين", "Storage", "إدارة مساحة الهاتف والتطبيقات", "Manage phone storage & apps", Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
        SettingShortcut("battery", "البطارية", "Battery", "الاستهلاك وتوفير الطاقة", "Usage & battery saver", Settings.ACTION_BATTERY_SAVER_SETTINGS),
        SettingShortcut("display", "الشاشة والسطوع", "Display", "السطوع والوضع الليلي", "Brightness & dark theme", Settings.ACTION_DISPLAY_SETTINGS),
        SettingShortcut("sound", "الصوت والاهتزاز", "Sound", "النغمات ومستوى الصوت", "Volume & ringtones", Settings.ACTION_SOUND_SETTINGS),
        SettingShortcut("language", "اللغة والإدخال", "Language", "لغات النظام ولوحة المفاتيح", "System languages & input", Settings.ACTION_LOCALE_SETTINGS),
        SettingShortcut("main", "كل إعدادات الهاتف", "All Settings", "شاشة الإعدادات الرئيسية", "Main system settings", Settings.ACTION_SETTINGS)
    )

    fun openSetting(context: Context, targetId: String): Boolean {
        val action = shortcuts.firstOrNull { it.id == targetId }?.action ?: Settings.ACTION_SETTINGS
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun openAppDetailsSettings(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    fun isValidWebUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase()
        return (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
    }

    fun openUrl(context: Context, rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (!isValidWebUrl(trimmed)) return false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    fun loadLaunchableApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = runCatching { pm.queryIntentActivities(mainIntent, 0) }.getOrDefault(emptyList())
        return resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                InstalledAppInfo(
                    label = info.loadLabel(pm)?.toString() ?: pkg,
                    packageName = pkg,
                    icon = runCatching { info.loadIcon(pm) }.getOrNull()
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun launchApp(context: Context, packageName: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            ?: return false
        return runCatching { context.startActivity(launchIntent) }.isSuccess
    }
}
