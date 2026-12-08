package com.example.service

import android.content.Context
import com.example.data.local.AppDatabase
import java.io.File

data class StorageStats(
    val databaseBytes: Long,
    val pdfStorageBytes: Long,
    val tempFilesBytes: Long,
    val cacheBytes: Long,
    val totalAppDataBytes: Long
)

class StorageManagerService(private val context: Context) {

    fun calculateStorageStats(): StorageStats {
        val dbFile = context.getDatabasePath(AppDatabase.DB_NAME)
        val dbWal = File(dbFile.path + "-wal")
        val dbShm = File(dbFile.path + "-shm")
        val databaseBytes = fileSizeSafe(dbFile) + fileSizeSafe(dbWal) + fileSizeSafe(dbShm)

        val pdfDir = File(context.filesDir, "pdfs")
        val pdfBytes = directorySizeSafe(pdfDir)

        val tempDir = File(context.cacheDir, "temp")
        val tempBytes = directorySizeSafe(tempDir)

        val totalCacheBytes = directorySizeSafe(context.cacheDir) + directorySizeSafe(context.codeCacheDir)
        val backupsBytes = directorySizeSafe(File(context.filesDir, "backups"))

        val totalAppData = databaseBytes + pdfBytes + backupsBytes + totalCacheBytes

        return StorageStats(
            databaseBytes = databaseBytes,
            pdfStorageBytes = pdfBytes,
            tempFilesBytes = tempBytes,
            cacheBytes = totalCacheBytes,
            totalAppDataBytes = totalAppData
        )
    }

    /**
     * Safely deletes ONLY temporary/cache files.
     * NEVER deletes Room database, user records, meal entries, market expenses, backup files, or exported PDFs.
     */
    fun clearSafeCache(): Long {
        val before = directorySizeSafe(context.cacheDir)
        context.cacheDir.listFiles()?.forEach { child ->
            child.deleteRecursively()
        }
        val after = directorySizeSafe(context.cacheDir)
        return (before - after).coerceAtLeast(0L)
    }

    private fun fileSizeSafe(file: File): Long = if (file.exists() && file.isFile) file.length() else 0L

    private fun directorySizeSafe(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { directorySizeSafe(it) } ?: 0L
    }
}
