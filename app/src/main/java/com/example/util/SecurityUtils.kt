package com.example.util

import android.content.Context
import android.net.Uri
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID

object SecurityUtils {

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val salted = "$salt:$pin".toByteArray(Charsets.UTF_8)
        val hashBytes = digest.digest(salted)
        return hashBytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, expectedHash: String, salt: String): Boolean {
        if (expectedHash.isBlank() || salt.isBlank()) return false
        return hashPin(pin, salt) == expectedHash
    }

    /**
     * Copies a selected Photo Picker image URI into private app-internal storage (`filesDir/attachments`)
     * without requiring broad storage permissions.
     */
    fun copyUriToPrivateStorage(context: Context, sourceUri: Uri): String? {
        return try {
            val dir = File(context.filesDir, "attachments").apply {
                if (!exists()) mkdirs()
            }
            val destFile = File(dir, "receipt_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            destFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun deletePrivateAttachment(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val f = File(path)
            if (f.exists()) f.delete()
        }
    }

    data class StorageFootprintStats(
        val databaseBytes: Long = 0L,
        val attachmentsBytes: Long = 0L,
        val attachmentFileCount: Int = 0
    ) {
        val totalBytes: Long get() = databaseBytes + attachmentsBytes
    }

    fun computeStorageFootprint(context: Context): StorageFootprintStats {
        val dbDir = context.getDatabasePath("bank_tracker.db").parentFile
        val dbBytes = dbDir?.listFiles()
            ?.filter { it.isFile && it.name.startsWith("bank_tracker") }
            ?.sumOf { it.length() }
            ?: 0L
        val attachmentsDir = File(context.filesDir, "attachments")
        val attachmentFiles = attachmentsDir.listFiles()?.filter { it.isFile }.orEmpty()
        val attachmentsBytes = attachmentFiles.sumOf { it.length() }
        return StorageFootprintStats(
            databaseBytes = dbBytes,
            attachmentsBytes = attachmentsBytes,
            attachmentFileCount = attachmentFiles.size
        )
    }
}
