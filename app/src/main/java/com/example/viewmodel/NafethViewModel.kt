package com.example.viewmodel

import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiRepository
import com.example.ai.FirebaseAiRepository
import com.example.data.AppLanguage
import com.example.data.ChatMessageEntity
import com.example.data.LocalDataRepository
import com.example.data.NafethDatabase
import com.example.data.NoteEntity
import com.example.data.PreferencesRepository
import com.example.data.ReminderEntity
import com.example.data.TaskRecordEntity
import com.example.data.ThemeMode
import com.example.data.TodoItemEntity
import com.example.data.UserPreferences
import com.example.device.AgentToolExecutor
import com.example.device.DeviceInfoProvider
import com.example.device.DeviceSettingsHelper
import com.example.device.OrganizeOutcome
import com.example.device.ReminderScheduler
import com.example.device.SafFileManager
import com.example.device.VoiceController
import com.example.device.VoiceState
import com.example.domain.DeviceSnapshot
import com.example.domain.ExecutionPlan
import com.example.domain.FolderScanResult
import com.example.domain.InstalledAppInfo
import com.example.domain.PlanState
import com.example.domain.StepStatus
import com.example.domain.TextToolMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AgentOrbState {
    IDLE,
    LISTENING,
    THINKING,
    EXECUTING
}

enum class MainDestination {
    HOME,
    CHAT,
    TOOLS,
    HISTORY,
    SETTINGS
}

class NafethViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefsRepo = PreferencesRepository(appContext)
    private val localRepo = LocalDataRepository(NafethDatabase.getInstance(appContext))
    private val aiRepository: AiRepository = FirebaseAiRepository()
    private val deviceInfoProvider = DeviceInfoProvider(appContext)
    private val safFileManager = SafFileManager(appContext)
    private val voiceController = VoiceController(appContext)
    private val toolExecutor = AgentToolExecutor(appContext, localRepo, deviceInfoProvider, safFileManager)

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val taskRecords: StateFlow<List<TaskRecordEntity>> = localRepo.taskRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chatMessages: StateFlow<List<ChatMessageEntity>> = localRepo.chatMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<NoteEntity>> = localRepo.notes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todos: StateFlow<List<TodoItemEntity>> = localRepo.todos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<ReminderEntity>> = localRepo.reminders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val voiceState: StateFlow<VoiceState> = voiceController.state

    private val _currentTab = MutableStateFlow(MainDestination.HOME)
    val currentTab: StateFlow<MainDestination> = _currentTab.asStateFlow()

    private val _orbState = MutableStateFlow(AgentOrbState.IDLE)
    val orbState: StateFlow<AgentOrbState> = _orbState.asStateFlow()

    private val _commandDraft = MutableStateFlow("")
    val commandDraft: StateFlow<String> = _commandDraft.asStateFlow()

    private val _deviceSnapshot = MutableStateFlow(deviceInfoProvider.captureSnapshot())
    val deviceSnapshot: StateFlow<DeviceSnapshot> = _deviceSnapshot.asStateFlow()

    private val _folderScan = MutableStateFlow<FolderScanResult?>(null)
    val folderScan: StateFlow<FolderScanResult?> = _folderScan.asStateFlow()

    private val _isScanningFolder = MutableStateFlow(false)
    val isScanningFolder: StateFlow<Boolean> = _isScanningFolder.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _aiToolLoading = MutableStateFlow(false)
    val aiToolLoading: StateFlow<Boolean> = _aiToolLoading.asStateFlow()

    private val _aiToolOutput = MutableStateFlow<String?>(null)
    val aiToolOutput: StateFlow<String?> = _aiToolOutput.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _hasMicPermission = MutableStateFlow(checkMicPermission())
    val hasMicPermission: StateFlow<Boolean> = _hasMicPermission.asStateFlow()

    private val _hasNotifPermission = MutableStateFlow(checkNotifPermission())
    val hasNotifPermission: StateFlow<Boolean> = _hasNotifPermission.asStateFlow()

    // In-memory chat fallback when user turns off saveHistoryEnabled
    private val _transientChat = MutableStateFlow<List<ChatMessageEntity>>(emptyList())
    val transientChat: StateFlow<List<ChatMessageEntity>> = _transientChat.asStateFlow()

    init {
        refreshPermissions()
        refreshDeviceSnapshot()
        loadInstalledApps()
        viewModelScope.launch {
            val savedUri = prefsRepo.preferencesFlow.first().pickedFolderUri
            if (!savedUri.isNullOrBlank()) {
                scanPickedFolder(savedUri)
            }
        }
    }

    fun selectTab(tab: MainDestination) {
        _currentTab.value = tab
    }

    fun updateCommandDraft(text: String) {
        _commandDraft.value = text
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun refreshPermissions() {
        _hasMicPermission.value = checkMicPermission()
        _hasNotifPermission.value = checkNotifPermission()
    }

    private fun checkMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    private fun checkNotifPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun refreshDeviceSnapshot() {
        viewModelScope.launch(Dispatchers.IO) {
            _deviceSnapshot.value = deviceInfoProvider.captureSnapshot()
        }
    }

    fun getOptimizationTips(isArabic: Boolean): List<String> =
        deviceInfoProvider.generateOptimizationTips(
            snapshot = _deviceSnapshot.value,
            duplicateCount = _folderScan.value?.duplicateGroups?.size ?: 0,
            isArabic = isArabic
        )

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _installedApps.value = DeviceSettingsHelper.loadLaunchableApps(appContext)
        }
    }

    fun openInstalledApp(packageName: String) {
        val isArabic = preferences.value.language == AppLanguage.ARABIC
        val ok = DeviceSettingsHelper.launchApp(appContext, packageName)
        if (!ok) {
            _snackbarMessage.value = if (isArabic) "تعذّر فتح التطبيق." else "Unable to launch app."
        }
    }

    fun openSystemSetting(targetId: String) {
        val isArabic = preferences.value.language == AppLanguage.ARABIC
        val ok = DeviceSettingsHelper.openSetting(appContext, targetId)
        if (!ok) {
            _snackbarMessage.value = if (isArabic) "تعذّر فتح شاشة الإعدادات." else "Unable to open Settings screen."
        }
    }

    fun openAppSettings() {
        DeviceSettingsHelper.openAppDetailsSettings(appContext)
    }

    fun openExternalUrl(rawUrl: String): Boolean {
        val isArabic = preferences.value.language == AppLanguage.ARABIC
        if (!DeviceSettingsHelper.isValidWebUrl(rawUrl)) {
            _snackbarMessage.value = if (isArabic) "الرجاء إدخال رابط يبدأ بـ http:// أو https://" else "Enter a valid URL starting with http:// or https://"
            return false
        }
        val ok = DeviceSettingsHelper.openUrl(appContext, rawUrl)
        if (!ok) {
            _snackbarMessage.value = if (isArabic) "تعذّر فتح الرابط. تأكد من وجود متصفح." else "Could not open URL. Verify a browser is installed."
        }
        return ok
    }

    // --- Preferences ---
    fun markWelcomeSeen() {
        viewModelScope.launch { prefsRepo.markWelcomeSeen() }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefsRepo.setLanguage(language) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setTtsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setTtsEnabled(enabled)
            if (!enabled) voiceController.stopSpeaking()
        }
    }

    fun setVoiceLocale(locale: String) {
        viewModelScope.launch { prefsRepo.setVoiceLocale(locale) }
    }

    fun setSaveHistoryEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setSaveHistoryEnabled(enabled) }
    }

    // --- Voice ---
    fun startVoiceListening(navigateToChatOnResult: Boolean = false) {
        val locale = preferences.value.voiceLocale
        val isArabic = preferences.value.language == AppLanguage.ARABIC
        if (!voiceController.isRecognitionAvailable()) {
            _snackbarMessage.value = if (isArabic) "التعرف الصوتي غير متوفر على هذا الجهاز." else "Speech recognition is unavailable on this device."
            return
        }
        _orbState.value = AgentOrbState.LISTENING
        voiceController.startListening(
            localeTag = locale,
            onFinalResult = { recognized ->
                _commandDraft.value = recognized
                _orbState.value = AgentOrbState.IDLE
                submitCommand(recognized, navigateToChat = navigateToChatOnResult)
            },
            onError = { err ->
                _orbState.value = AgentOrbState.IDLE
                _snackbarMessage.value = err
            }
        )
    }

    fun stopVoiceListening() {
        voiceController.stopListening()
        _orbState.value = AgentOrbState.IDLE
    }

    fun speakText(text: String) {
        voiceController.speak(text, preferences.value.voiceLocale)
    }

    fun stopSpeaking() {
        voiceController.stopSpeaking()
    }

    // --- Agent Command & Execution Loop ---
    fun submitCommand(rawCommand: String, navigateToChat: Boolean = true) {
        val command = rawCommand.trim()
        if (command.isBlank()) return
        _commandDraft.value = ""
        if (navigateToChat) {
            _currentTab.value = MainDestination.CHAT
        }

        val prefs = preferences.value
        val isArabic = prefs.language == AppLanguage.ARABIC
        val saveHistory = prefs.saveHistoryEnabled

        viewModelScope.launch {
            val userMsg = ChatMessageEntity(
                role = "USER",
                content = command,
                timestamp = System.currentTimeMillis()
            )
            if (saveHistory) {
                localRepo.saveChatMessage(userMsg)
            } else {
                _transientChat.value = _transientChat.value + userMsg.copy(id = System.nanoTime())
            }

            _orbState.value = AgentOrbState.THINKING
            val reply = aiRepository.analyzeCommand(
                command = command,
                isArabic = isArabic,
                hasPickedFolder = !prefs.pickedFolderUri.isNullOrBlank()
            )

            val agentMsg = ChatMessageEntity(
                role = "AGENT",
                content = reply.message,
                planJson = reply.plan?.toJsonString(),
                isPlaceholderAi = reply.isPlaceholder,
                needsClarification = reply.needsClarification,
                timestamp = System.currentTimeMillis()
            )

            val insertedId = if (saveHistory) {
                localRepo.saveChatMessage(agentMsg)
            } else {
                val id = System.nanoTime()
                _transientChat.value = _transientChat.value + agentMsg.copy(id = id)
                id
            }

            _orbState.value = AgentOrbState.IDLE
            if (prefs.ttsEnabled) {
                voiceController.speak(reply.message, prefs.voiceLocale)
            }

            // If a safe plan does NOT require approval, auto-execute immediately
            val plan = reply.plan
            if (plan != null && !plan.requiresApproval) {
                executePlan(insertedId, plan)
            }
        }
    }

    fun approveAndExecutePlan(messageId: Long, plan: ExecutionPlan) {
        if (plan.state != PlanState.AWAITING_APPROVAL) return
        viewModelScope.launch {
            executePlan(messageId, plan)
        }
    }

    fun cancelPlan(messageId: Long, plan: ExecutionPlan) {
        val prefs = preferences.value
        val isArabic = prefs.language == AppLanguage.ARABIC
        val cancelledPlan = plan.copy(
            state = PlanState.CANCELLED,
            steps = plan.steps.map { it.copy(status = StepStatus.SKIPPED) },
            finalOutcome = if (isArabic) "تم إلغاء الخطة بناءً على طلبك. لم يتم تنفيذ أي إجراء." else "Plan cancelled at your request. No action was executed."
        )
        viewModelScope.launch {
            persistUpdatedPlan(messageId, cancelledPlan)
            if (prefs.saveHistoryEnabled) {
                localRepo.saveTaskRecord(
                    TaskRecordEntity(
                        command = plan.originalCommand,
                        title = plan.goalTitle,
                        summary = cancelledPlan.finalOutcome.orEmpty(),
                        status = "CANCELLED",
                        stepsSummary = cancelledPlan.steps.joinToString("\n") { "${it.status.name}|${it.title}|" },
                        toolNames = cancelledPlan.steps.joinToString(",") { it.tool.toolId },
                        isPlaceholderAi = !aiRepository.isLiveModelConnected
                    )
                )
            }
        }
    }

    private suspend fun executePlan(messageId: Long, initialPlan: ExecutionPlan) {
        val prefs = preferences.value
        val isArabic = prefs.language == AppLanguage.ARABIC
        _orbState.value = AgentOrbState.EXECUTING

        var workingSteps = initialPlan.steps.toMutableList()
        var currentPlan = initialPlan.copy(state = PlanState.EXECUTING, steps = workingSteps.toList())
        persistUpdatedPlan(messageId, currentPlan)

        for (index in workingSteps.indices) {
            workingSteps[index] = workingSteps[index].copy(status = StepStatus.RUNNING)
            persistUpdatedPlan(messageId, currentPlan.copy(steps = workingSteps.toList()))
            delay(250L)

            val outcome = toolExecutor.executeStep(
                step = workingSteps[index],
                pickedFolderUri = prefs.pickedFolderUri,
                isArabic = isArabic,
                hasNotifPermission = checkNotifPermission()
            )
            workingSteps[index] = workingSteps[index].copy(
                status = outcome.status,
                resultMessage = outcome.detail
            )
            persistUpdatedPlan(messageId, currentPlan.copy(steps = workingSteps.toList()))
        }

        val failedCount = workingSteps.count { it.status == StepStatus.FAILED }
        val needsActionCount = workingSteps.count { it.status == StepStatus.NEEDS_USER_ACTION }
        val succeededCount = workingSteps.count { it.status == StepStatus.SUCCEEDED }

        val finalState = when {
            failedCount > 0 && succeededCount == 0 && needsActionCount == 0 -> PlanState.FAILED
            failedCount > 0 || needsActionCount > 0 -> PlanState.PARTIAL_OR_NEEDS_ACTION
            else -> PlanState.COMPLETED
        }

        val finalOutcome = when (finalState) {
            PlanState.COMPLETED -> if (isArabic) {
                "تم تنفيذ $succeededCount خطوة بنجاح والتحقق من النتيجة."
            } else {
                "Successfully executed and verified $succeededCount step(s)."
            }
            PlanState.PARTIAL_OR_NEEDS_ACTION -> if (isArabic) {
                "تم تنفيذ $succeededCount خطوة، وهناك $needsActionCount خطوة تحتاج تدخلك و$failedCount تعذّرت."
            } else {
                "Completed $succeededCount step(s); $needsActionCount need(s) your action and $failedCount failed."
            }
            else -> if (isArabic) {
                "لم يتم تنفيذ المهمة بنجاح. راجع تفاصيل الخطوات أدناه."
            } else {
                "Task did not complete. Review step details below."
            }
        }

        val completedPlan = currentPlan.copy(
            state = finalState,
            steps = workingSteps.toList(),
            finalOutcome = finalOutcome
        )
        persistUpdatedPlan(messageId, completedPlan)
        _orbState.value = AgentOrbState.IDLE
        refreshDeviceSnapshot()

        val recordStatus = when (finalState) {
            PlanState.COMPLETED -> "COMPLETED"
            PlanState.PARTIAL_OR_NEEDS_ACTION -> "NEEDS_ACTION"
            PlanState.CANCELLED -> "CANCELLED"
            else -> "FAILED"
        }

        if (prefs.saveHistoryEnabled) {
            localRepo.saveTaskRecord(
                TaskRecordEntity(
                    command = completedPlan.originalCommand,
                    title = completedPlan.goalTitle,
                    summary = finalOutcome,
                    status = recordStatus,
                    stepsSummary = completedPlan.steps.joinToString("\n") {
                        "${it.status.name}|${it.title}|${it.resultMessage.orEmpty()}"
                    },
                    toolNames = completedPlan.steps.joinToString(",") { it.tool.toolId },
                    isPlaceholderAi = !aiRepository.isLiveModelConnected
                )
            )
        }
    }

    private suspend fun persistUpdatedPlan(messageId: Long, plan: ExecutionPlan) {
        val json = plan.toJsonString()
        if (preferences.value.saveHistoryEnabled) {
            localRepo.updateChatMessagePlan(messageId, json)
        } else {
            _transientChat.value = _transientChat.value.map {
                if (it.id == messageId) it.copy(planJson = json) else it
            }
        }
    }

    // --- SAF File Management ---
    fun onFolderPicked(uri: Uri) {
        safFileManager.persistTreePermission(uri)
        val uriString = uri.toString()
        viewModelScope.launch {
            prefsRepo.setPickedFolderUri(uriString)
            scanPickedFolder(uriString)
        }
    }

    fun rescanFolder() {
        val uri = preferences.value.pickedFolderUri ?: return
        scanPickedFolder(uri)
    }

    private fun scanPickedFolder(uriString: String) {
        viewModelScope.launch {
            _isScanningFolder.value = true
            _folderScan.value = safFileManager.scanFolder(uriString)
            _isScanningFolder.value = false
        }
    }

    fun organizeSelectedFolder(onResult: (OrganizeOutcome) -> Unit) {
        val uri = preferences.value.pickedFolderUri ?: return
        val isArabic = preferences.value.language == AppLanguage.ARABIC
        viewModelScope.launch {
            _isScanningFolder.value = true
            val outcome = safFileManager.organizeFolder(uri, isArabic)
            _folderScan.value = safFileManager.scanFolder(uri)
            _isScanningFolder.value = false
            _snackbarMessage.value = outcome.message
            if (preferences.value.saveHistoryEnabled) {
                val status = when {
                    outcome.failedCount > 0 && outcome.movedCount == 0 -> "FAILED"
                    outcome.skippedCount > 0 && outcome.movedCount == 0 -> "NEEDS_ACTION"
                    else -> "COMPLETED"
                }
                localRepo.saveTaskRecord(
                    TaskRecordEntity(
                        command = if (isArabic) "تنظيم المجلد المختار" else "Organize selected folder",
                        title = if (isArabic) "تنظيم الملفات حسب النوع" else "Organize files by type",
                        summary = outcome.message,
                        status = status,
                        stepsSummary = "$status|SAF Organize|${outcome.message}",
                        toolNames = "organize_files",
                        isPlaceholderAi = false
                    )
                )
            }
            onResult(outcome)
        }
    }

    // --- Notes / Todos / Reminders ---
    fun addNote(title: String, body: String, category: String) {
        if (title.isBlank() && body.isBlank()) return
        viewModelScope.launch {
            localRepo.addNote(
                title = title.ifBlank { body.take(30) },
                body = body,
                category = category.ifBlank { "General" }
            )
        }
    }

    fun updateNote(note: NoteEntity, title: String, body: String, category: String) {
        viewModelScope.launch {
            localRepo.updateNote(note.copy(title = title, body = body, category = category))
        }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch { localRepo.deleteNote(note) }
    }

    fun addTodo(title: String, priority: String = "NORMAL") {
        if (title.isBlank()) return
        viewModelScope.launch { localRepo.addTodo(title.trim(), priority) }
    }

    fun toggleTodo(todo: TodoItemEntity) {
        viewModelScope.launch { localRepo.toggleTodo(todo.id, !todo.isDone) }
    }

    fun deleteTodo(todo: TodoItemEntity) {
        viewModelScope.launch { localRepo.deleteTodo(todo) }
    }

    fun addReminder(title: String, delayMinutes: Int) {
        if (title.isBlank()) return
        val safeMinutes = delayMinutes.coerceIn(1, 10080)
        val triggerAt = System.currentTimeMillis() + safeMinutes * 60_000L
        val isArabic = preferences.value.language == AppLanguage.ARABIC
        viewModelScope.launch {
            val id = localRepo.addReminder(title.trim(), "", triggerAt)
            val scheduled = ReminderScheduler.schedule(appContext, id, title.trim(), "", triggerAt)
            _snackbarMessage.value = if (scheduled && checkNotifPermission()) {
                if (isArabic) "تم جدولة التذكير بعد $safeMinutes دقيقة." else "Reminder scheduled in $safeMinutes min."
            } else {
                if (isArabic) "تم الحفظ محليًا. فعّل إذن الإشعارات ليظهر التنبيه." else "Saved locally. Enable notifications for alerts."
            }
        }
    }

    fun deleteReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            ReminderScheduler.cancel(appContext, reminder.id)
            localRepo.deleteReminder(reminder)
        }
    }

    // --- AI Text Tools ---
    fun runAiTextTool(mode: TextToolMode, input: String) {
        val isArabic = preferences.value.language == AppLanguage.ARABIC
        viewModelScope.launch {
            _aiToolLoading.value = true
            val result = withContext(Dispatchers.Default) {
                aiRepository.runTextTool(mode, input, isArabic)
            }
            _aiToolOutput.value = result.outputText
            _aiToolLoading.value = false
        }
    }

    fun clearAiToolOutput() {
        _aiToolOutput.value = null
    }

    // --- History Cleanup ---
    fun clearChatHistory() {
        viewModelScope.launch {
            localRepo.clearChatHistory()
            _transientChat.value = emptyList()
        }
    }

    fun deleteTaskRecord(id: Long) {
        viewModelScope.launch { localRepo.deleteTaskRecord(id) }
    }

    fun clearTaskHistory() {
        viewModelScope.launch { localRepo.clearTaskHistory() }
    }

    fun clearAllLocalHistory() {
        viewModelScope.launch {
            localRepo.clearChatHistory()
            localRepo.clearTaskHistory()
            _transientChat.value = emptyList()
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceController.release()
    }
}
