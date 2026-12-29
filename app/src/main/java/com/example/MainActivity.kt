package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.data.AppLanguage
import com.example.data.ThemeMode
import com.example.domain.ArabicStrings
import com.example.domain.EnglishStrings
import com.example.domain.LocalAppStrings
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.NafethTheme
import com.example.viewmodel.MainDestination
import com.example.viewmodel.NafethViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run before setContent, ViewModels, or any Firebase operation.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            NafethAppRoot()
        }
    }
}

private data class NavItemSpec(
    val destination: MainDestination,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
private fun NafethAppRoot(vm: NafethViewModel = viewModel()) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val isArabic = prefs.language == AppLanguage.ARABIC
    val strings = if (isArabic) ArabicStrings else EnglishStrings
    val darkTheme = when (prefs.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val currentTab by vm.currentTab.collectAsStateWithLifecycle()
    val orbState by vm.orbState.collectAsStateWithLifecycle()
    val voiceState by vm.voiceState.collectAsStateWithLifecycle()
    val commandDraft by vm.commandDraft.collectAsStateWithLifecycle()
    val deviceSnapshot by vm.deviceSnapshot.collectAsStateWithLifecycle()
    val taskRecords by vm.taskRecords.collectAsStateWithLifecycle()
    val roomMessages by vm.chatMessages.collectAsStateWithLifecycle()
    val transientMessages by vm.transientChat.collectAsStateWithLifecycle()
    val folderScan by vm.folderScan.collectAsStateWithLifecycle()
    val isScanningFolder by vm.isScanningFolder.collectAsStateWithLifecycle()
    val installedApps by vm.installedApps.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val todos by vm.todos.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val aiToolLoading by vm.aiToolLoading.collectAsStateWithLifecycle()
    val aiToolOutput by vm.aiToolOutput.collectAsStateWithLifecycle()
    val hasMicPermission by vm.hasMicPermission.collectAsStateWithLifecycle()
    val hasNotifPermission by vm.hasNotifPermission.collectAsStateWithLifecycle()
    val snackbarMessage by vm.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.consumeSnackbar()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        vm.refreshPermissions()
        if (granted) {
            vm.startVoiceListening(navigateToChatOnResult = true)
        } else {
            vm.showMessage(strings.micPermissionDenied)
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        vm.refreshPermissions()
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            vm.onFolderPicked(uri)
        }
    }

    val handleMicClick: () -> Unit = {
        if (voiceState.isListening) {
            vm.stopVoiceListening()
        } else if (hasMicPermission) {
            vm.startVoiceListening(navigateToChatOnResult = true)
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val activeChatMessages = if (prefs.saveHistoryEnabled) roomMessages else transientMessages

    CompositionLocalProvider(LocalAppStrings provides strings) {
        NafethTheme(darkTheme = darkTheme, isArabic = isArabic) {
            if (!prefs.hasSeenWelcome) {
                WelcomeScreen(
                    currentLanguage = prefs.language,
                    onToggleLanguage = vm::setLanguage,
                    onGetStarted = vm::markWelcomeSeen
                )
            } else {
                val navItems = listOf(
                    NavItemSpec(MainDestination.HOME, strings.navHome, Icons.Rounded.Home, Icons.Outlined.Home),
                    NavItemSpec(MainDestination.CHAT, strings.navChat, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
                    NavItemSpec(MainDestination.TOOLS, strings.navTools, Icons.Rounded.Build, Icons.Outlined.Build),
                    NavItemSpec(MainDestination.HISTORY, strings.navHistory, Icons.Rounded.History, Icons.Outlined.History),
                    NavItemSpec(MainDestination.SETTINGS, strings.navSettings, Icons.Rounded.Settings, Icons.Outlined.Settings)
                )

                BackHandler(enabled = currentTab != MainDestination.HOME) {
                    vm.selectTab(MainDestination.HOME)
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useNavRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    tonalElevation = 6.dp
                                ) {
                                    navItems.forEach { item ->
                                        val selected = currentTab == item.destination
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { vm.selectTab(item.destination) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = item.label
                                                )
                                            },
                                            label = { Text(item.label, maxLines = 1) },
                                            modifier = Modifier.testTag("nav_${item.destination.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useNavRail) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ) {
                                    navItems.forEach { item ->
                                        val selected = currentTab == item.destination
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { vm.selectTab(item.destination) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = item.label
                                                )
                                            },
                                            label = { Text(item.label, maxLines = 1) },
                                            modifier = Modifier.testTag("rail_${item.destination.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                Crossfade(targetState = currentTab, label = "tab_fade") { tab ->
                                    when (tab) {
                                        MainDestination.HOME -> HomeScreen(
                                            orbState = orbState,
                                            voiceState = voiceState,
                                            commandDraft = commandDraft,
                                            deviceSnapshot = deviceSnapshot,
                                            recentTasks = taskRecords,
                                            onCommandChange = vm::updateCommandDraft,
                                            onSubmitCommand = { vm.submitCommand(it, navigateToChat = true) },
                                            onMicClick = handleMicClick,
                                            onOpenHistory = { vm.selectTab(MainDestination.HISTORY) },
                                            onOpenTools = { vm.selectTab(MainDestination.TOOLS) },
                                            onQuickRerun = { vm.submitCommand(it, navigateToChat = true) }
                                        )

                                        MainDestination.CHAT -> ChatScreen(
                                            messages = activeChatMessages,
                                            orbState = orbState,
                                            voiceState = voiceState,
                                            commandDraft = commandDraft,
                                            onCommandChange = vm::updateCommandDraft,
                                            onSubmitCommand = { vm.submitCommand(it, navigateToChat = false) },
                                            onMicClick = handleMicClick,
                                            onApprovePlan = vm::approveAndExecutePlan,
                                            onCancelPlan = vm::cancelPlan,
                                            onSpeakText = vm::speakText,
                                            onStopSpeech = vm::stopSpeaking,
                                            onClearChat = vm::clearChatHistory
                                        )

                                        MainDestination.TOOLS -> ToolsScreen(
                                            deviceSnapshot = deviceSnapshot,
                                            optimizationTips = vm.getOptimizationTips(isArabic),
                                            folderScan = folderScan,
                                            isScanningFolder = isScanningFolder,
                                            installedApps = installedApps,
                                            notes = notes,
                                            todos = todos,
                                            reminders = reminders,
                                            aiToolLoading = aiToolLoading,
                                            aiToolOutput = aiToolOutput,
                                            onPickFolder = { folderPickerLauncher.launch(null) },
                                            onRescanFolder = vm::rescanFolder,
                                            onOrganizeFolder = { vm.organizeSelectedFolder { } },
                                            onOpenApp = vm::openInstalledApp,
                                            onRefreshApps = vm::loadInstalledApps,
                                            onRefreshDevice = vm::refreshDeviceSnapshot,
                                            onOpenSystemSetting = vm::openSystemSetting,
                                            onAddNote = vm::addNote,
                                            onDeleteNote = vm::deleteNote,
                                            onAddTodo = vm::addTodo,
                                            onToggleTodo = vm::toggleTodo,
                                            onDeleteTodo = vm::deleteTodo,
                                            onAddReminder = vm::addReminder,
                                            onDeleteReminder = vm::deleteReminder,
                                            onOpenUrl = vm::openExternalUrl,
                                            onRunAiTool = vm::runAiTextTool,
                                            onClearAiOutput = vm::clearAiToolOutput,
                                            onCopyToast = vm::showMessage
                                        )

                                        MainDestination.HISTORY -> HistoryScreen(
                                            records = taskRecords,
                                            onRerun = { vm.submitCommand(it, navigateToChat = true) },
                                            onDeleteRecord = vm::deleteTaskRecord,
                                            onClearAll = vm::clearTaskHistory
                                        )

                                        MainDestination.SETTINGS -> SettingsScreen(
                                            prefs = prefs,
                                            hasMicPermission = hasMicPermission,
                                            hasNotifPermission = hasNotifPermission,
                                            onLanguageChange = vm::setLanguage,
                                            onThemeChange = vm::setThemeMode,
                                            onTtsChange = vm::setTtsEnabled,
                                            onVoiceLocaleChange = vm::setVoiceLocale,
                                            onSaveHistoryChange = vm::setSaveHistoryEnabled,
                                            onRequestMic = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                            onRequestNotif = {
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                } else {
                                                    vm.openAppSettings()
                                                }
                                            },
                                            onPickFolder = { folderPickerLauncher.launch(null) },
                                            onOpenAppSettings = vm::openAppSettings,
                                            onDeleteAllHistory = vm::clearAllLocalHistory
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
