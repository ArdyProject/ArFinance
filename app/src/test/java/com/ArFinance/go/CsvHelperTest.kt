package com.ArFinance.go

import com.ArFinance.go.domain.CsvHelper
import com.ArFinance.go.domain.DateRangeHelper
import com.ArFinance.go.models.TransactionDisplayItem
import com.ArFinance.go.models.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.time.LocalDate

class CsvHelperTest {

    @Test
    fun `export and re-import detects duplicates and preserves fields`() {
        val dayMillis = DateRangeHelper.startOfDayMillis(LocalDate.of(2026, 12, 4))
        val items = listOf(
            TransactionDisplayItem(
                id = 1L,
                uuid = "uuid-001",
                amount = 75000L,
                type = TransactionType.EXPENSE,
                categoryId = 1L,
                categoryName = "Makanan",
                categoryColorHex = "#EF4444",
                categoryIconName = "restaurant",
                walletId = 1L,
                walletName = "Dompet Tunai",
                targetWalletId = null,
                targetWalletName = null,
                savingsGoalId = null,
                debtId = null,
                dateMillis = dayMillis,
                timeString = "12:30",
                note = "Makan siang, nasi padang",
                createdAt = dayMillis
            )
        )

        val out = ByteArrayOutputStream()
        CsvHelper.exportTransactionsCsv(out, items)
        val csvBytes = out.toByteArray()

        // First import with empty existing UUIDs -> valid
        val (rowsFresh, errFresh) = CsvHelper.parseAndValidateTransactionsCsv(
            ByteArrayInputStream(csvBytes),
            emptySet()
        )
        assertNull(errFresh)
        assertEquals(1, rowsFresh.size)
        assertTrue(rowsFresh[0].isValid)
        assertFalse(rowsFresh[0].isDuplicate)
        assertEquals(75000L, rowsFresh[0].amount)
        assertEquals("Makan siang, nasi padang", rowsFresh[0].note)

        // Second import with uuid-001 already in DB -> duplicate blocked
        val (rowsDup, _) = CsvHelper.parseAndValidateTransactionsCsv(
            ByteArrayInputStream(csvBytes),
            setOf("uuid-001")
        )
        assertEquals(1, rowsDup.size)
        assertTrue(rowsDup[0].isDuplicate)
        assertFalse(rowsDup[0].isValid)
    }

    @Test
    fun `invalid amount and invalid date are flagged`() {
        val badCsv = """
            uuid,tanggal,waktu,jenis,kategori,dompet,dompet_tujuan,nominal,catatan
            u-1,04-12-2026,10:00,EXPENSE,Makanan,Tunai,,-500,Salah format
        """.trimIndent()

        val (rows, headerErr) = CsvHelper.parseAndValidateTransactionsCsv(
            ByteArrayInputStream(badCsv.toByteArray(StandardCharsets.UTF_8)),
            emptySet()
        )
        assertNull(headerErr)
        assertEquals(1, rows.size)
        assertFalse(rows[0].isValid)
        assertTrue(rows[0].errorMessage?.contains("Tanggal") == true)
    }
}
