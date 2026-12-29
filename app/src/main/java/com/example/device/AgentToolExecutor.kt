package com.example.device

import android.content.Context
import com.example.data.LocalDataRepository
import com.example.domain.AgentTool
import com.example.domain.PlanStep
import com.example.domain.StepStatus

data class StepExecutionOutcome(
    val status: StepStatus,
    val detail: String
)

/**
 * Executes approved [PlanStep]s against real Android APIs and the local Room repository.
 * Strictly honest: never reports SUCCEEDED unless the underlying action actually succeeded.
 */
class AgentToolExecutor(
    private val context: Context,
    private val localRepo: LocalDataRepository,
    private val deviceInfoProvider: DeviceInfoProvider,
    private val safFileManager: SafFileManager
) {
    suspend fun executeStep(
        step: PlanStep,
        pickedFolderUri: String?,
        isArabic: Boolean,
        hasNotifPermission: Boolean
    ): StepExecutionOutcome {
        return when (step.tool) {
            AgentTool.SCAN_FILES -> {
                if (pickedFolderUri.isNullOrBlank()) {
                    StepExecutionOutcome(
                        status = StepStatus.NEEDS_USER_ACTION,
                        detail = if (isArabic) {
                            "لم يتم اختيار مجلد بعد. افتح «الأدوات ← متصفح وتنظيم الملفات» واختر مجلدًا لتحليله."
                        } else {
                            "No folder selected yet. Open Tools → File Browser & Organizer to pick a folder."
                        }
                    )
                } else {
                    val scan = safFileManager.scanFolder(pickedFolderUri)
                    if (scan.error != null) {
                        StepExecutionOutcome(StepStatus.FAILED, scan.error)
                    } else {
                        val fileCount = scan.files.count { !it.isDirectory }
                        StepExecutionOutcome(
                            status = StepStatus.SUCCEEDED,
                            detail = if (isArabic) {
                                "تم فحص «${scan.folderName}»: $fileCount ملف (${formatBytes(scan.totalBytes)})."
                            } else {
                                "Scanned \"${scan.folderName}\": $fileCount file(s) (${formatBytes(scan.totalBytes)})."
                            }
                        )
                    }
                }
            }

            AgentTool.DETECT_DUPLICATES -> {
                if (pickedFolderUri.isNullOrBlank()) {
                    StepExecutionOutcome(
                        status = StepStatus.NEEDS_USER_ACTION,
                        detail = if (isArabic) {
                            "اختر مجلدًا أولًا لفحص الملفات المكررة المحتملة بأمان."
                        } else {
                            "Pick a folder first to scan for potential duplicate files."
                        }
                    )
                } else {
                    val scan = safFileManager.scanFolder(pickedFolderUri)
                    if (scan.error != null) {
                        StepExecutionOutcome(StepStatus.FAILED, scan.error)
                    } else {
                        val groups = scan.duplicateGroups.size
                        StepExecutionOutcome(
                            status = StepStatus.SUCCEEDED,
                            detail = if (isArabic) {
                                if (groups > 0) "تم رصد $groups مجموعة مكررة محتملة (لم يُحذف أي ملف)."
                                else "لا توجد ملفات مكررة محتملة في المجلد."
                            } else {
                                if (groups > 0) "Found $groups potential duplicate group(s) (nothing deleted)."
                                else "No potential duplicates detected in this folder."
                            }
                        )
                    }
                }
            }

            AgentTool.ORGANIZE_FILES -> {
                if (pickedFolderUri.isNullOrBlank()) {
                    StepExecutionOutcome(
                        status = StepStatus.NEEDS_USER_ACTION,
                        detail = if (isArabic) {
                            "يلزم اختيار مجلد عبر SAF أولًا لتنفيذ التنظيم الفعلي."
                        } else {
                            "A folder must be selected via SAF before organizing."
                        }
                    )
                } else {
                    val result = safFileManager.organizeFolder(pickedFolderUri, isArabic)
                    val status = when {
                        result.failedCount > 0 && result.movedCount == 0 -> StepStatus.FAILED
                        result.skippedCount > 0 && result.movedCount == 0 -> StepStatus.NEEDS_USER_ACTION
                        else -> StepStatus.SUCCEEDED
                    }
                    StepExecutionOutcome(status, result.message)
                }
            }

            AgentTool.DEVICE_INFO -> {
                val snap = deviceInfoProvider.captureSnapshot()
                val detail = if (isArabic) {
                    "${snap.manufacturer} ${snap.model} • Android ${snap.androidVersion}\n" +
                        "التخزين المتاح: ${formatBytes(snap.storageFreeBytes)} من ${formatBytes(snap.storageTotalBytes)} | " +
                        "RAM المتاحة: ${formatBytes(snap.ramAvailableBytes)} | البطارية: ${if (snap.batteryPercent >= 0) "${snap.batteryPercent}%" else "?"}"
                } else {
                    "${snap.manufacturer} ${snap.model} • Android ${snap.androidVersion}\n" +
                        "Free storage: ${formatBytes(snap.storageFreeBytes)} / ${formatBytes(snap.storageTotalBytes)} | " +
                        "Free RAM: ${formatBytes(snap.ramAvailableBytes)} | Battery: ${if (snap.batteryPercent >= 0) "${snap.batteryPercent}%" else "?"}"
                }
                StepExecutionOutcome(StepStatus.SUCCEEDED, detail)
            }

            AgentTool.OPEN_SETTINGS -> {
                val target = step.parameters["target"] ?: "main"
                val opened = DeviceSettingsHelper.openSetting(context, target)
                if (opened) {
                    StepExecutionOutcome(
                        status = StepStatus.NEEDS_USER_ACTION,
                        detail = if (isArabic) {
                            "تم فتح شاشة الإعدادات الرسمية لتنفيذ التغيير المطلوب بأمان."
                        } else {
                            "Opened official Android Settings so you can complete the change safely."
                        }
                    )
                } else {
                    StepExecutionOutcome(
                        status = StepStatus.FAILED,
                        detail = if (isArabic) "تعذّر فتح شاشة الإعدادات على هذا الجهاز." else "Could not open Settings on this device."
                    )
                }
            }

            AgentTool.OPEN_APP -> {
                val query = step.parameters["query"].orEmpty().lowercase()
                val apps = DeviceSettingsHelper.loadLaunchableApps(context)
                val match = apps.firstOrNull {
                    it.label.lowercase().contains(query) || it.packageName.lowercase().contains(query)
                }
                if (match != null && DeviceSettingsHelper.launchApp(context, match.packageName)) {
                    StepExecutionOutcome(
                        status = StepStatus.SUCCEEDED,
                        detail = if (isArabic) "تم فتح تطبيق «${match.label}»." else "Launched \"${match.label}\"."
                    )
                } else {
                    StepExecutionOutcome(
                        status = StepStatus.FAILED,
                        detail = if (isArabic) {
                            "لم يتم العثور على تطبيق مطابق لـ «$query» ضمن التطبيقات الظاهرة."
                        } else {
                            "No visible installed app matched \"$query\"."
                        }
                    )
                }
            }

            AgentTool.OPEN_URL -> {
                val url = step.parameters["url"].orEmpty()
                if (!DeviceSettingsHelper.isValidWebUrl(url)) {
                    StepExecutionOutcome(
                        status = StepStatus.FAILED,
                        detail = if (isArabic) "الرابط غير صالح أو غير مدعوم." else "Invalid or unsupported URL."
                    )
                } else if (DeviceSettingsHelper.openUrl(context, url)) {
                    StepExecutionOutcome(
                        status = StepStatus.SUCCEEDED,
                        detail = if (isArabic) "تم فتح الرابط في المتصفح: $url" else "Opened link in browser: $url"
                    )
                } else {
                    StepExecutionOutcome(
                        status = StepStatus.FAILED,
                        detail = if (isArabic) "تعذّر فتح الرابط. تأكد من وجود متصفح مثبّت." else "Unable to open link. Check that a browser is installed."
                    )
                }
            }

            AgentTool.CREATE_NOTE -> {
                val title = step.parameters["title"].orEmpty().ifBlank { if (isArabic) "ملاحظة جديدة" else "New Note" }
                val body = step.parameters["body"].orEmpty()
                val category = step.parameters["category"].orEmpty().ifBlank { if (isArabic) "عام" else "General" }
                localRepo.addNote(title, body, category)
                StepExecutionOutcome(
                    status = StepStatus.SUCCEEDED,
                    detail = if (isArabic) "تم حفظ الملاحظة «$title» محليًا." else "Saved note \"$title\" locally."
                )
            }

            AgentTool.CREATE_TODO -> {
                val title = step.parameters["title"].orEmpty().ifBlank { if (isArabic) "مهمة جديدة" else "New Task" }
                localRepo.addTodo(title)
                StepExecutionOutcome(
                    status = StepStatus.SUCCEEDED,
                    detail = if (isArabic) "تمت إضافة المهمة «$title» إلى قائمتك." else "Added \"$title\" to your to-do list."
                )
            }

            AgentTool.CREATE_REMINDER -> {
                val title = step.parameters["title"].orEmpty().ifBlank { if (isArabic) "تذكير من نفّذ" else "NAFETH Reminder" }
                val minutes = step.parameters["minutes"]?.toIntOrNull()?.coerceIn(1, 1440) ?: 15
                val triggerAt = System.currentTimeMillis() + minutes * 60_000L
                val id = localRepo.addReminder(title, "", triggerAt)
                val scheduled = ReminderScheduler.schedule(context, id, title, "", triggerAt)
                if (scheduled && hasNotifPermission) {
                    StepExecutionOutcome(
                        status = StepStatus.SUCCEEDED,
                        detail = if (isArabic) "تمت جدولة التذكير «$title» بعد $minutes دقيقة." else "Reminder \"$title\" scheduled in $minutes min."
                    )
                } else {
                    StepExecutionOutcome(
                        status = StepStatus.NEEDS_USER_ACTION,
                        detail = if (isArabic) {
                            "تم حفظ التذكير محليًا، لكن فعّل إذن الإشعارات من الإعدادات ليظهر التنبيه في موعده."
                        } else {
                            "Reminder saved locally. Enable notification permission in Settings so the alert appears on time."
                        }
                    )
                }
            }

            AgentTool.AI_TEXT_HELP -> {
                StepExecutionOutcome(
                    status = StepStatus.NEEDS_USER_ACTION,
                    detail = if (isArabic) {
                        "يتطلب توليد النصوص الحقيقي تفعيل Firebase AI Logic."
                    } else {
                        "Live AI text generation requires enabling Firebase AI Logic."
                    }
                )
            }
        }
    }
}
