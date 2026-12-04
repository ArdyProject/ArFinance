package com.ArFinance.go.domain

import com.ArFinance.go.data.database.entity.CategoryEntity
import com.ArFinance.go.data.database.entity.SavingsGoalEntity
import com.ArFinance.go.models.CsvTransactionRow
import com.ArFinance.go.models.TransactionDisplayItem
import com.ArFinance.go.models.TransactionType
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.util.UUID

object CsvHelper {

    private val EXPECTED_HEADERS = listOf(
        "uuid", "tanggal", "waktu", "jenis", "kategori", "dompet", "dompet_tujuan", "nominal", "catatan"
    )

    fun exportTransactionsCsv(
        outputStream: OutputStream,
        transactions: List<TransactionDisplayItem>
    ) {
        OutputStreamWriter(outputStream, StandardCharsets.UTF_8).use { writer ->
            // UTF-8 BOM for clean Excel/Spreadsheet compatibility
            writer.write("\uFEFF")
            writer.appendLine("uuid,tanggal,waktu,jenis,kategori,dompet,dompet_tujuan,nominal,catatan")
            for (tx in transactions) {
                val dateStr = DateRangeHelper.formatCsvDate(tx.dateMillis)
                val row = listOf(
                    escapeCsv(tx.uuid),
                    escapeCsv(dateStr),
                    escapeCsv(tx.timeString),
                    escapeCsv(tx.type.name),
                    escapeCsv(tx.categoryName),
                    escapeCsv(tx.walletName),
                    escapeCsv(tx.targetWalletName.orEmpty()),
                    tx.amount.toString(),
                    escapeCsv(tx.note)
                ).joinToString(",")
                writer.appendLine(row)
            }
            writer.flush()
        }
    }

    fun exportCategoriesCsv(
        outputStream: OutputStream,
        categories: List<CategoryEntity>
    ) {
        OutputStreamWriter(outputStream, StandardCharsets.UTF_8).use { writer ->
            writer.write("\uFEFF")
            writer.appendLine("id,nama,jenis,ikon,warna,default")
            for (cat in categories) {
                val row = listOf(
                    cat.id.toString(),
                    escapeCsv(cat.name),
                    escapeCsv(cat.type.name),
                    escapeCsv(cat.iconName),
                    escapeCsv(cat.colorHex),
                    cat.isDefault.toString()
                ).joinToString(",")
                writer.appendLine(row)
            }
            writer.flush()
        }
    }

    fun exportSavingsCsv(
        outputStream: OutputStream,
        goals: List<SavingsGoalEntity>
    ) {
        OutputStreamWriter(outputStream, StandardCharsets.UTF_8).use { writer ->
            writer.write("\uFEFF")
            writer.appendLine("id,nama_target,nominal_target,nominal_terkumpul,tanggal_mulai,target_selesai,deskripsi")
            for (goal in goals) {
                val row = listOf(
                    goal.id.toString(),
                    escapeCsv(goal.name),
                    goal.targetAmount.toString(),
                    goal.currentAmount.toString(),
                    escapeCsv(DateRangeHelper.formatCsvDate(goal.startDateMillis)),
                    escapeCsv(DateRangeHelper.formatCsvDate(goal.targetDateMillis)),
                    escapeCsv(goal.description)
                ).joinToString(",")
                writer.appendLine(row)
            }
            writer.flush()
        }
    }

    fun parseAndValidateTransactionsCsv(
        inputStream: InputStream,
        existingUuids: Set<String>
    ): Pair<List<CsvTransactionRow>, String?> {
        val rows = mutableListOf<CsvTransactionRow>()
        val seenUuidsInFile = mutableSetOf<String>()

        BufferedReader(InputStreamReader(inputStream, StandardCharsets.UTF_8)).use { reader ->
            val headerLine = reader.readLine()?.removePrefix("\uFEFF")?.trim()
                ?: return Pair(emptyList(), "File CSV kosong.")

            val headers = parseCsvLine(headerLine).map { it.trim().lowercase() }
            val missing = EXPECTED_HEADERS.filter { it !in headers }
            if (missing.isNotEmpty()) {
                return Pair(
                    emptyList(),
                    "Kolom CSV tidak valid. Kolom wajib tidak ditemukan: ${missing.joinToString(", ")}"
                )
            }

            val idxUuid = headers.indexOf("uuid")
            val idxDate = headers.indexOf("tanggal")
            val idxTime = headers.indexOf("waktu")
            val idxType = headers.indexOf("jenis")
            val idxCategory = headers.indexOf("kategori")
            val idxWallet = headers.indexOf("dompet")
            val idxTargetWallet = headers.indexOf("dompet_tujuan")
            val idxAmount = headers.indexOf("nominal")
            val idxNote = headers.indexOf("catatan")

            var lineNumber = 1
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                lineNumber++
                val rawLine = line?.trim() ?: continue
                if (rawLine.isEmpty()) continue

                val cols = parseCsvLine(rawLine)
                fun col(idx: Int): String = if (idx in cols.indices) cols[idx].trim() else ""

                val rawUuid = col(idxUuid).ifEmpty { UUID.randomUUID().toString() }
                val dateStr = col(idxDate)
                val timeStr = col(idxTime).ifEmpty { "00:00" }
                val typeStr = col(idxType).uppercase()
                val categoryName = col(idxCategory)
                val walletName = col(idxWallet)
                val targetWalletName = col(idxTargetWallet)
                val amountStr = col(idxAmount)
                val note = col(idxNote)

                val errors = mutableListOf<String>()
                val parsedDate = DateRangeHelper.parseCsvDateMillis(dateStr)
                if (parsedDate == null) {
                    errors.add("Tanggal harus berformat yyyy-MM-dd")
                }
                val parsedType = runCatching { TransactionType.valueOf(typeStr) }.getOrNull()
                if (parsedType == null) {
                    errors.add("Jenis tidak dikenal ($typeStr)")
                }
                val parsedAmount = amountStr.toLongOrNull()
                if (parsedAmount == null || parsedAmount <= 0L) {
                    errors.add("Nominal harus angka > 0")
                }
                if (walletName.isEmpty()) {
                    errors.add("Nama dompet wajib diisi")
                }
                if (parsedType == TransactionType.TRANSFER && targetWalletName.isEmpty()) {
                    errors.add("Dompet tujuan wajib untuk transfer")
                }

                val isDuplicate = rawUuid in existingUuids || rawUuid in seenUuidsInFile
                seenUuidsInFile.add(rawUuid)

                rows.add(
                    CsvTransactionRow(
                        rowNumber = lineNumber,
                        dateString = dateStr,
                        timeString = timeStr,
                        type = parsedType,
                        categoryName = categoryName,
                        walletName = walletName,
                        targetWalletName = targetWalletName,
                        amount = parsedAmount,
                        note = note,
                        uuid = rawUuid,
                        isValid = errors.isEmpty() && !isDuplicate,
                        isDuplicate = isDuplicate,
                        errorMessage = when {
                            isDuplicate -> "Duplikat UUID"
                            errors.isNotEmpty() -> errors.joinToString("; ")
                            else -> null
                        }
                    )
                )
            }
        }
        return Pair(rows, null)
    }

    fun escapeCsv(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        if (!needsQuote) return value
        return "\"${value.replace("\"", "\"\"")}\""
    }

    fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    current.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        result.add(current.toString())
                        current.clear()
                    }
                    else -> current.append(ch)
                }
            }
            i++
        }
        result.add(current.toString())
        return result
    }
}
