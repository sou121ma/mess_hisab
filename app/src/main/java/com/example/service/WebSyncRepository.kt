package com.example.service

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.storage
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.CancellationException

class WebSyncRepository private constructor(
    private val storageProvider: () -> FirebaseStorage
) {
    constructor(storage: FirebaseStorage) : this({ storage })

    constructor(context: Context) : this({
        GoogleAuthHelper.isFirebaseReady(context.applicationContext)
        Firebase.storage
    })

    companion object {
        const val FIXED_BACKUP_FILE_NAME = "MesserHisab_Backup_December_2026.json"
        const val FIXED_STORAGE_PATH = "backups/$FIXED_BACKUP_FILE_NAME"
        private const val TAG = "WebSyncRepository"
    }

    private fun requireAuthenticatedUid(): String =
        Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google")

    /**
     * Uploads the latest Messer Hisab JSON backup directly to Firebase Storage at
     * `backups/MesserHisab_Backup_December_2026.json`.
     * Overwrites/replaces the single existing file on every upload (never creates duplicates).
     */
    suspend fun uploadLatestBackupJson(jsonContent: String): Result<Long> {
        return try {
            val uid = requireAuthenticatedUid()
            val bytes = jsonContent.toByteArray(Charsets.UTF_8)
            require(bytes.isNotEmpty()) { "Backup JSON is empty" }
            require(bytes.size < 5 * 1024 * 1024) { "Backup JSON exceeds 5MB limit" }

            val metadata = storageMetadata {
                contentType = "application/json; charset=utf-8"
                cacheControl = "no-cache, max-age=0"
                setCustomMetadata("appVersion", BuildConfig.VERSION_NAME.ifBlank { "1.1" })
                setCustomMetadata("uploadedBy", uid)
                setCustomMetadata("fileName", FIXED_BACKUP_FILE_NAME)
            }

            val ref = storageProvider().reference.child(FIXED_STORAGE_PATH)
            ref.putBytes(bytes, metadata).awaitResult()
            Result.success(System.currentTimeMillis())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to upload backup to $FIXED_STORAGE_PATH", e)
            Result.failure(e)
        }
    }
}
