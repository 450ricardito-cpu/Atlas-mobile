package com.rojascorp.atlasmobile

import android.content.Context
import android.os.Environment
import java.io.File
import java.util.concurrent.TimeUnit

object AtlasMediaManager {

    private val SIX_MONTHS_MS = TimeUnit.DAYS.toMillis(180)

    private fun whatsappRoots(): List<File> {
        val ext = Environment.getExternalStorageDirectory()
        return listOf(
            File(ext, "Android/media/com.whatsapp/WhatsApp/Media"),
            File(ext, "Android/media/com.whatsapp.w4b/WhatsApp Business/Media"),
            File(ext, "WhatsApp/Media"),
            File(ext, "Download"),
            File(ext, "DCIM/Camera")
        ).filter { it.exists() && it.isDirectory }
    }

    fun scanAndOrganize(context: Context): Int {
        val db = AtlasDbHelper(context)
        var indexed = 0
        for (root in whatsappRoots()) {
            root.walkTopDown().maxDepth(4).forEach { file ->
                if (file.isFile && !file.name.startsWith(".")) {
                    val lower = file.name.lowercase()
                    val type = when {
                        lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp") -> "imagen"
                        lower.endsWith(".mp4") || lower.endsWith(".mov") || lower.endsWith(".mkv") -> "video"
                        lower.endsWith(".pdf") || lower.endsWith(".doc") || lower.endsWith(".docx") || lower.endsWith(".xlsx") || lower.endsWith(".csv") -> "documento"
                        else -> "otro"
                    }
                    val groupHint = file.parentFile?.name ?: ""
                    db.upsertMediaFile(
                        name = file.name,
                        path = file.absolutePath,
                        type = type,
                        groupHint = groupHint,
                        modMs = file.lastModified(),
                        size = file.length()
                    )
                    indexed++
                }
            }
        }
        return indexed
    }

    /**
     * Busca archivos antiguos (> 6 meses), los respalda en la nube de Rojas Corporation
     * y luego los limpia del almacenamiento del teléfono.
     */
    fun backupAndCleanOldData(context: Context, cloudUrl: String): String {
        val db = AtlasDbHelper(context)
        val cutoff = System.currentTimeMillis() - SIX_MONTHS_MS
        val oldFiles = db.searchFiles(startMs = 0L, endMs = cutoff)
        val oldMsgs = db.getMessagesOlderThan(cutoff)

        var backedUpCount = 0
        var deletedFiles = 0

        if (oldMsgs.isNotEmpty()) {
            val ok = RojasCloudClient.uploadMessagesBackup(cloudUrl, oldMsgs)
            if (ok) {
                db.deleteMessagesOlderThan(cutoff)
            }
        }

        for (rec in oldFiles) {
            val f = File(rec.filePath)
            if (!f.exists()) continue
            val uploaded = RojasCloudClient.uploadFileBackup(cloudUrl, f, rec.mediaType, rec.groupHint)
            if (uploaded) {
                db.markBackedUp(rec.filePath)
                backedUpCount++
                if (f.delete()) {
                    deletedFiles++
                }
            }
        }
        return "Respaldados en Rojas Corp: $backedUpCount archivos y ${oldMsgs.size} mensajes. Liberados: $deletedFiles archivos antiguos (>6 meses)."
    }
}
