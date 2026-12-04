package com.ArFinance.go.domain

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.ArFinance.go.data.database.ArFinanceDatabase
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object BackupRestoreManager {

    private val REQUIRED_TABLES = setOf(
        "transactions",
        "categories",
        "wallets",
        "savings_goals",
        "budgets",
        "debts",
        "app_settings"
    )

    sealed class BackupResult {
        data class Success(val message: String) : BackupResult()
        data class Failure(val error: String) : BackupResult()
    }

    fun exportDatabaseToUri(context: Context, destinationUri: Uri): BackupResult {
        return try {
            val dbFile = context.getDatabasePath(ArFinanceDatabase.DATABASE_NAME)
            // Checkpoint WAL so all committed transactions are flushed into main db file
            val db = ArFinanceDatabase.getInstance(context)
            db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }

            if (!dbFile.exists()) {
                return BackupResult.Failure("File database tidak ditemukan.")
            }

            context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                FileInputStream(dbFile).use { input ->
                    input.copyTo(out)
                    out.flush()
                }
            } ?: return BackupResult.Failure("Tidak dapat membuka tujuan penyimpanan.")

            BackupResult.Success("Backup database berhasil diekspor.")
        } catch (e: Exception) {
            BackupResult.Failure("Gagal membuat backup: ${e.localizedMessage ?: "Kesalahan tidak diketahui"}")
        }
    }

    fun validateBackupUri(context: Context, sourceUri: Uri): Pair<Boolean, String> {
        val tempFile = File(context.cacheDir, "arfinance_restore_validate_${System.currentTimeMillis()}.db")
        return try {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(tempFile).use { out ->
                    input.copyTo(out)
                }
            } ?: return Pair(false, "Gagal membaca file backup.")

            if (tempFile.length() < 100L) {
                return Pair(false, "File backup kosong atau rusak.")
            }

            // Check SQLite magic header "SQLite format 3\u0000"
            val header = ByteArray(16)
            FileInputStream(tempFile).use { it.read(header) }
            val magic = String(header, Charsets.US_ASCII)
            if (!magic.startsWith("SQLite format 3")) {
                return Pair(false, "Format file bukan database SQLite ArFinance yang valid.")
            }

            // Open read-only and verify integrity + required tables
            val sqliteDb = SQLiteDatabase.openDatabase(
                tempFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            )
            sqliteDb.use { sdb ->
                sdb.rawQuery("PRAGMA quick_check", null).use { cursor ->
                    if (!cursor.moveToFirst() || cursor.getString(0) != "ok") {
                        return Pair(false, "Integritas database backup rusak.")
                    }
                }
                val tables = mutableSetOf<String>()
                sdb.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { c ->
                    while (c.moveToNext()) {
                        tables.add(c.getString(0))
                    }
                }
                val missing = REQUIRED_TABLES - tables
                if (missing.isNotEmpty()) {
                    return Pair(false, "Struktur backup tidak lengkap: ${missing.joinToString(", ")}")
                }
            }
            Pair(true, "Backup valid dan siap dipulihkan.")
        } catch (e: Exception) {
            Pair(false, "File backup rusak atau tidak dapat dibaca: ${e.localizedMessage ?: "Error"}")
        } finally {
            tempFile.delete()
        }
    }

    fun restoreDatabaseFromUri(context: Context, sourceUri: Uri): BackupResult {
        val (isValid, validationMessage) = validateBackupUri(context, sourceUri)
        if (!isValid) {
            return BackupResult.Failure(validationMessage)
        }

        val stagedFile = File(context.cacheDir, "arfinance_restore_staged.db")
        val safetyCopy = File(context.cacheDir, "arfinance_safety_rollback.db")
        val targetDbFile = context.getDatabasePath(ArFinanceDatabase.DATABASE_NAME)

        return try {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(stagedFile).use { out ->
                    input.copyTo(out)
                }
            } ?: return BackupResult.Failure("Tidak dapat membaca file backup.")

            // Close Room cleanly before swapping files
            ArFinanceDatabase.closeAndClearInstance()

            if (targetDbFile.exists()) {
                targetDbFile.copyTo(safetyCopy, overwrite = true)
            }

            // Remove WAL/SHM journal files of old DB
            File("${targetDbFile.absolutePath}-wal").delete()
            File("${targetDbFile.absolutePath}-shm").delete()

            stagedFile.copyTo(targetDbFile, overwrite = true)

            // Re-open Room to ensure DB initializes cleanly
            ArFinanceDatabase.getInstance(context).openHelper.readableDatabase

            safetyCopy.delete()
            stagedFile.delete()
            BackupResult.Success("Database berhasil dipulihkan.")
        } catch (e: Exception) {
            // Rollback safely if swap failed
            if (safetyCopy.exists()) {
                runCatching {
                    safetyCopy.copyTo(targetDbFile, overwrite = true)
                }
            }
            stagedFile.delete()
            BackupResult.Failure("Pemulihan gagal, database lama dipertahankan: ${e.localizedMessage ?: "Error"}")
        }
    }
}
