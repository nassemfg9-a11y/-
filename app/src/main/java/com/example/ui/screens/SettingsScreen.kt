package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.ThemeMode
import com.example.data.UserPreferences
import com.example.domain.LocalAppStrings
import com.example.ui.components.StatusPill
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    hasMicPermission: Boolean,
    hasNotifPermission: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onTtsChange: (Boolean) -> Unit,
    onVoiceLocaleChange: (String) -> Unit,
    onSaveHistoryChange: (Boolean) -> Unit,
    onRequestMic: () -> Unit,
    onRequestNotif: () -> Unit,
    onPickFolder: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onDeleteAllHistory: () -> Unit
) {
    val s = LocalAppStrings.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(s.clearHistoryConfirmTitle) },
            text = { Text(s.clearHistoryConfirmBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteAllHistory()
                        showDeleteConfirm = false
                    }
                ) { Text(s.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(s.cancel) }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(s.settingsTitle, style = MaterialTheme.typography.headlineSmall)
            }

            // Language
            item {
                SettingsSectionCard(icon = Icons.Rounded.Language, title = s.settingsLanguage) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = prefs.language == AppLanguage.ARABIC,
                            onClick = { onLanguageChange(AppLanguage.ARABIC) },
                            label = { Text("العربية (RTL)") },
                            modifier = Modifier.testTag("lang_arabic_chip")
                        )
                        FilterChip(
                            selected = prefs.language == AppLanguage.ENGLISH,
                            onClick = { onLanguageChange(AppLanguage.ENGLISH) },
                            label = { Text("English (LTR)") },
                            modifier = Modifier.testTag("lang_english_chip")
                        )
                    }
                }
            }

            // Theme
            item {
                SettingsSectionCard(icon = Icons.Rounded.Palette, title = s.settingsTheme) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.themeMode == ThemeMode.DARK,
                            onClick = { onThemeChange(ThemeMode.DARK) },
                            label = { Text(s.themeDark) }
                        )
                        FilterChip(
                            selected = prefs.themeMode == ThemeMode.LIGHT,
                            onClick = { onThemeChange(ThemeMode.LIGHT) },
                            label = { Text(s.themeLight) }
                        )
                        FilterChip(
                            selected = prefs.themeMode == ThemeMode.SYSTEM,
                            onClick = { onThemeChange(ThemeMode.SYSTEM) },
                            label = { Text(s.themeSystem) }
                        )
                    }
                }
            }

            // Voice settings
            item {
                SettingsSectionCard(icon = Icons.Rounded.VolumeUp, title = s.settingsVoice) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.ttsToggleLabel, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(checked = prefs.ttsEnabled, onCheckedChange = onTtsChange)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(s.voiceAccentLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.voiceLocale == "ar-EG",
                            onClick = { onVoiceLocaleChange("ar-EG") },
                            label = { Text("مصري ar-EG") }
                        )
                        FilterChip(
                            selected = prefs.voiceLocale == "ar-SA",
                            onClick = { onVoiceLocaleChange("ar-SA") },
                            label = { Text("فصحى ar-SA") }
                        )
                        FilterChip(
                            selected = prefs.voiceLocale == "en-US",
                            onClick = { onVoiceLocaleChange("en-US") },
                            label = { Text("en-US") }
                        )
                    }
                }
            }

            // Permissions
            item {
                SettingsSectionCard(icon = Icons.Rounded.Security, title = s.settingsPermissions) {
                    PermissionRow(
                        icon = Icons.Rounded.Mic,
                        title = s.permMicTitle,
                        desc = s.permMicDesc,
                        granted = hasMicPermission,
                        actionLabel = if (hasMicPermission) s.openAppSettings else s.requestPermission,
                        onAction = if (hasMicPermission) onOpenAppSettings else onRequestMic
                    )
                    PermissionRow(
                        icon = Icons.Rounded.Notifications,
                        title = s.permNotifTitle,
                        desc = s.permNotifDesc,
                        granted = hasNotifPermission,
                        actionLabel = if (hasNotifPermission) s.openAppSettings else s.requestPermission,
                        onAction = if (hasNotifPermission) onOpenAppSettings else onRequestNotif
                    )
                    PermissionRow(
                        icon = Icons.Rounded.FolderOpen,
                        title = s.permFolderTitle,
                        desc = s.permFolderDesc,
                        granted = !prefs.pickedFolderUri.isNullOrBlank(),
                        actionLabel = if (prefs.pickedFolderUri.isNullOrBlank()) s.pickFolder else s.changeFolder,
                        onAction = onPickFolder
                    )
                }
            }

            // Privacy & History
            item {
                SettingsSectionCard(icon = Icons.Rounded.DeleteForever, title = s.settingsPrivacy) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.saveHistoryLabel, style = MaterialTheme.typography.bodyMedium)
                            Text(s.saveHistoryDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = prefs.saveHistoryEnabled, onCheckedChange = onSaveHistoryChange)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_delete_all_button")
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.deleteAllLocalData)
                    }
                }
            }

            // AI Engine Status
            item {
                SettingsSectionCard(icon = Icons.Rounded.AutoAwesome, title = s.settingsAiEngine) {
                    StatusPill(label = s.settingsAiEngineStatus, color = SuccessMint)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = s.settingsAiEngineDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
            }
            content()
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    desc: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val s = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (granted) SuccessMint else WarningAmber, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(desc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(2.dp))
                StatusPill(label = if (granted) s.granted else s.notGranted, color = if (granted) SuccessMint else WarningAmber)
            }
            TextButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(actionLabel)
            }
        }
    }
}
