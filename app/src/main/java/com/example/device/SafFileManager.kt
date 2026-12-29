package com.example.device

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.example.domain.DuplicateGroup
import com.example.domain.FileCategory
import com.example.domain.FileEntry
import com.example.domain.FolderScanResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class OrganizeOutcome(
    val movedCount: Int,
    val skippedCount: Int,
    val failedCount: Int,
    val message: String
)

/**
 * Play Policy compliant Storage Access Framework (SAF) file manager.
 * Zero broad storage permissions required — works strictly inside user-picked folder URIs.
 */
class SafFileManager(private val context: Context) {

    fun persistTreePermission(uri: Uri) {
        val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
            android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, flags)
        }.onFailure {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
    }

    suspend fun scanFolder(treeUriString: String): FolderScanResult = withContext(Dispatchers.IO) {
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull()
            ?: return@withContext emptyError(treeUriString, "Invalid folder URI")

        val resolver = context.contentResolver
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext emptyError(treeUriString, "Unable to read folder ID")

        val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
        val rootName = queryDisplayName(rootUri) ?: "Selected Folder"
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootDocId)

        val entries = mutableListOf<FileEntry>()
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_FLAGS
        )

        var supportsMove = false
        try {
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                val flagsIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_FLAGS)

                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else "unnamed"
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else "application/octet-stream"
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                    val flags = if (flagsIdx >= 0 && !cursor.isNull(flagsIdx)) cursor.getInt(flagsIdx) else 0
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    if (!isDir && (flags and DocumentsContract.Document.FLAG_SUPPORTS_MOVE) != 0) {
                        supportsMove = true
                    }
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    entries.add(
                        FileEntry(
                            uriString = docUri.toString(),
                            documentId = docId,
                            name = name,
                            mimeType = mime,
                            sizeBytes = size,
                            lastModified = modified,
                            category = classify(name, mime),
                            isDirectory = isDir
                        )
                    )
                }
            }
        } catch (e: Exception) {
            return@withContext emptyError(treeUriString, e.localizedMessage ?: "Failed to scan folder")
        }

        val filesOnly = entries.filter { !it.isDirectory }
        val counts = FileCategory.entries.associateWith { cat -> filesOnly.count { it.category == cat } }
        val bytesMap = FileCategory.entries.associateWith { cat ->
            filesOnly.filter { it.category == cat }.sumOf { it.sizeBytes }
        }
        val duplicateGroups = detectDuplicateCandidates(filesOnly)

        FolderScanResult(
            folderName = rootName,
            folderUri = treeUriString,
            files = entries.sortedWith(compareByDescending<FileEntry> { it.isDirectory }.thenBy { it.name.lowercase() }),
            categoryCounts = counts,
            categoryBytes = bytesMap,
            duplicateGroups = duplicateGroups,
            totalBytes = filesOnly.sumOf { it.sizeBytes },
            supportsMove = supportsMove
        )
    }

    /**
     * Safely organizes files inside the user-picked folder into category subfolders.
     * NEVER deletes any file. Reports authentic counts of moved, skipped, and failed files.
     */
    suspend fun organizeFolder(
        treeUriString: String,
        isArabic: Boolean
    ): OrganizeOutcome = withContext(Dispatchers.IO) {
        val scan = scanFolder(treeUriString)
        if (scan.error != null) {
            return@withContext OrganizeOutcome(0, 0, 1, scan.error)
        }
        val filesToMove = scan.files.filter { !it.isDirectory }
        if (filesToMove.isEmpty()) {
            return@withContext OrganizeOutcome(
                0, 0, 0,
                if (isArabic) "لا توجد ملفات مباشرة داخل المجلد لتنظيمها." else "No files directly inside this folder to organize."
            )
        }

        val treeUri = Uri.parse(treeUriString)
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
        val resolver = context.contentResolver

        val existingDirs = scan.files.filter { it.isDirectory }.associateBy { it.name }.toMutableMap()
        var moved = 0
        var skipped = 0
        var failed = 0

        for (file in filesToMove) {
            val targetName = file.category.folderName
            val targetDirUri = existingDirs[targetName]?.let { Uri.parse(it.uriString) } ?: run {
                runCatching {
                    DocumentsContract.createDocument(
                        resolver,
                        rootUri,
                        DocumentsContract.Document.MIME_TYPE_DIR,
                        targetName
                    )
                }.getOrNull()?.also { createdUri ->
                    val createdId = DocumentsContract.getDocumentId(createdUri)
                    existingDirs[targetName] = FileEntry(
                        uriString = createdUri.toString(),
                        documentId = createdId,
                        name = targetName,
                        mimeType = DocumentsContract.Document.MIME_TYPE_DIR,
                        sizeBytes = 0L,
                        lastModified = System.currentTimeMillis(),
                        category = file.category,
                        isDirectory = true
                    )
                }
            }

            if (targetDirUri == null) {
                failed++
                continue
            }

            val sourceUri = Uri.parse(file.uriString)
            val movedUri = runCatching {
                DocumentsContract.moveDocument(resolver, sourceUri, rootUri, targetDirUri)
            }.getOrNull()

            if (movedUri != null) {
                moved++
            } else {
                skipped++
            }
        }

        val msg = if (isArabic) {
            "نتيجة التنظيم الفعلية: تم نقل $moved ملف، تعذّر نقل $skipped (مزود التخزين لا يدعم النقل)، وفشل $failed. لم يتم حذف أي ملف."
        } else {
            "Actual organize result: moved $moved file(s), skipped $skipped (provider may restrict move), failed $failed. No files were deleted."
        }
        OrganizeOutcome(moved, skipped, failed, msg)
    }

    private fun detectDuplicateCandidates(files: List<FileEntry>): List<DuplicateGroup> {
        // Group by exact non-zero size + normalized name (ignoring copy suffixes like "(1)" or "copy")
        val groups = files
            .filter { it.sizeBytes > 0L }
            .groupBy { file ->
                val normalized = normalizeName(file.name)
                "${file.sizeBytes}_$normalized"
            }
            .filter { it.value.size > 1 }
            .map { (sig, list) ->
                DuplicateGroup(
                    signature = sig,
                    displayName = normalizeName(list.first().name),
                    sizeBytes = list.first().sizeBytes,
                    entries = list
                )
            }
        return groups.sortedByDescending { it.sizeBytes * it.entries.size }
    }

    private fun normalizeName(raw: String): String {
        val lower = raw.lowercase().trim()
        val dot = lower.lastIndexOf('.')
        val base = if (dot > 0) lower.substring(0, dot) else lower
        val ext = if (dot > 0) lower.substring(dot) else ""
        val cleaned = base
            .replace(Regex("\\s*\\(\\d+\\)$"), "")
            .replace(Regex("\\s*-?\\s*copy\\d*$"), "")
            .replace(Regex("\\s*نسخة\\d*$"), "")
            .trim()
        return "$cleaned$ext"
    }

    private fun classify(name: String, mime: String): FileCategory {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when {
            mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "bmp") ->
                FileCategory.IMAGES
            mime.startsWith("video/") || ext in setOf("mp4", "mkv", "mov", "avi", "webm", "3gp") ->
                FileCategory.VIDEOS
            mime.startsWith("audio/") || ext in setOf("mp3", "wav", "m4a", "ogg", "flac", "aac") ->
                FileCategory.AUDIO
            mime.startsWith("text/") || mime == "application/pdf" ||
                ext in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "md", "rtf") ->
                FileCategory.DOCUMENTS
            else -> FileCategory.DOWNLOADS
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    private fun emptyError(uri: String, error: String) = FolderScanResult(
        folderName = "",
        folderUri = uri,
        files = emptyList(),
        categoryCounts = emptyMap(),
        categoryBytes = emptyMap(),
        duplicateGroups = emptyList(),
        totalBytes = 0L,
        supportsMove = false,
        error = error
    )
}
