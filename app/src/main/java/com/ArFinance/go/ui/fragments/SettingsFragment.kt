package com.ArFinance.go.ui.fragments

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.ArFinance.go.ArFinanceApp
import com.ArFinance.go.data.database.entity.CategoryEntity
import com.ArFinance.go.data.database.entity.WalletEntity
import com.ArFinance.go.databinding.FragmentSettingsBinding
import com.ArFinance.go.domain.BackupRestoreManager
import com.ArFinance.go.domain.DateRangeHelper
import com.ArFinance.go.models.CategoryType
import com.ArFinance.go.models.CsvTransactionRow
import com.ArFinance.go.models.ThemeMode
import com.ArFinance.go.models.WalletType
import com.ArFinance.go.ui.viewmodel.ArFinanceViewModelFactory
import com.ArFinance.go.ui.viewmodel.SettingsViewModel
import com.ArFinance.go.utils.BiometricLockManager
import com.ArFinance.go.utils.CurrencyFormatter
import com.ArFinance.go.utils.NotificationHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SettingsViewModel by viewModels {
        ArFinanceViewModelFactory((requireActivity().application as ArFinanceApp).repository)
    }

    private var categoriesCache: List<CategoryEntity> = emptyList()
    private var walletsCache: List<WalletEntity> = emptyList()
    private var suppressListeners = false

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(requireContext(), "Izin notifikasi ditolak; pengingat mungkin tidak tampil.", Toast.LENGTH_SHORT).show()
        }
    }

    private val exportTxCsvLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri ?: return@registerForActivityResult
        viewModel.exportTransactionsCsv(requireContext(), uri) { res ->
            res.onSuccess { count ->
                Toast.makeText(requireContext(), "$count transaksi diekspor ke CSV.", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(requireContext(), it.localizedMessage ?: "Ekspor gagal", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val exportCatCsvLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri ?: return@registerForActivityResult
        viewModel.exportCategoriesCsv(requireContext(), uri) { res ->
            res.onSuccess { count ->
                Toast.makeText(requireContext(), "$count kategori diekspor ke CSV.", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(requireContext(), it.localizedMessage ?: "Ekspor gagal", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val exportSavingsCsvLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri ?: return@registerForActivityResult
        viewModel.exportSavingsCsv(requireContext(), uri) { res ->
            res.onSuccess { count ->
                Toast.makeText(requireContext(), "$count target tabungan diekspor ke CSV.", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(requireContext(), it.localizedMessage ?: "Ekspor gagal", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val importTxCsvLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@registerForActivityResult
        viewModel.previewImportCsv(requireContext(), uri) { (rows, error) ->
            if (error != null) {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("CSV Tidak Valid")
                    .setMessage(error)
                    .setPositiveButton("Tutup", null)
                    .show()
            } else {
                showCsvImportPreviewDialog(rows)
            }
        }
    }

    private val backupDbLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        uri ?: return@registerForActivityResult
        viewModel.backupDatabase(requireContext(), uri) { res ->
            val msg = when (res) {
                is BackupRestoreManager.BackupResult.Success -> res.message
                is BackupRestoreManager.BackupResult.Failure -> res.error
            }
            Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
        }
    }

    private val restoreDbLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@registerForActivityResult
        viewModel.validateBackup(requireContext(), uri) { (valid, msg) ->
            if (!valid) {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("File Backup Tidak Valid")
                    .setMessage(msg)
                    .setPositiveButton("Tutup", null)
                    .show()
            } else {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Konfirmasi Restore Database")
                    .setMessage("$msg\n\nData saat ini akan digantikan dengan isi file backup. Lanjutkan?")
                    .setNegativeButton("Batal", null)
                    .setPositiveButton("Pulihkan") { _, _ ->
                        viewModel.restoreDatabase(requireContext(), uri) { res ->
                            when (res) {
                                is BackupRestoreManager.BackupResult.Success -> {
                                    Toast.makeText(requireContext(), "${res.message} Memuat ulang aplikasi...", Toast.LENGTH_LONG).show()
                                    requireActivity().recreate()
                                }
                                is BackupRestoreManager.BackupResult.Failure -> {
                                    Toast.makeText(requireContext(), res.error, Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                    .show()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBackSettings.setOnClickListener { parentFragmentManager.popBackStack() }

        binding.switchAppLock.setOnCheckedChangeListener { _, isChecked ->
            if (suppressListeners) return@setOnCheckedChangeListener
            if (isChecked) {
                val availability = BiometricLockManager.checkAvailability(requireContext())
                if (availability is BiometricLockManager.Availability.Unavailable) {
                    suppressListeners = true
                    binding.switchAppLock.isChecked = false
                    suppressListeners = false
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Kunci Layar Tidak Tersedia")
                        .setMessage(availability.reason)
                        .setPositiveButton("Mengerti", null)
                        .show()
                } else {
                    BiometricLockManager.authenticate(
                        activity = requireActivity(),
                        title = "Aktifkan Kunci Aplikasi",
                        subtitle = "Verifikasi kunci perangkat Anda untuk mengaktifkan",
                        onSuccess = { viewModel.setAppLock(true) },
                        onError = { err ->
                            suppressListeners = true
                            binding.switchAppLock.isChecked = false
                            suppressListeners = false
                            Toast.makeText(requireContext(), err, Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            } else {
                viewModel.setAppLock(false)
            }
        }

        binding.switchMorningReminder.setOnCheckedChangeListener { _, isChecked ->
            if (suppressListeners) return@setOnCheckedChangeListener
            if (isChecked) requestNotificationPermissionIfNeeded()
            viewModel.setMorningReminder(requireContext(), isChecked)
        }

        binding.switchEveningReminder.setOnCheckedChangeListener { _, isChecked ->
            if (suppressListeners) return@setOnCheckedChangeListener
            if (isChecked) requestNotificationPermissionIfNeeded()
            viewModel.setEveningReminder(requireContext(), isChecked)
        }

        binding.chipThemeDark.setOnClickListener { viewModel.setThemeMode(ThemeMode.DARK) }
        binding.chipThemeLight.setOnClickListener { viewModel.setThemeMode(ThemeMode.LIGHT) }
        binding.chipThemeSystem.setOnClickListener { viewModel.setThemeMode(ThemeMode.SYSTEM) }

        binding.btnManageCategories.setOnClickListener { showManageCategoriesDialog() }
        binding.btnManageWallets.setOnClickListener { showManageWalletsDialog() }

        binding.btnExportTxCsv.setOnClickListener { exportTxCsvLauncher.launch("arfinance_transaksi.csv") }
        binding.btnExportCatCsv.setOnClickListener { exportCatCsvLauncher.launch("arfinance_kategori.csv") }
        binding.btnExportSavingsCsv.setOnClickListener { exportSavingsCsvLauncher.launch("arfinance_tabungan.csv") }
        binding.btnImportTxCsv.setOnClickListener { importTxCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "*/*")) }

        binding.btnBackupDb.setOnClickListener { backupDbLauncher.launch("arfinance_backup_v1.db") }
        binding.btnRestoreDb.setOnClickListener { restoreDbLauncher.launch(arrayOf("*/*")) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    categoriesCache = state.categories
                    walletsCache = state.wallets

                    suppressListeners = true
                    binding.switchAppLock.isChecked = state.settings.appLockEnabled
                    binding.switchMorningReminder.isChecked = state.settings.morningReminderEnabled
                    binding.switchEveningReminder.isChecked = state.settings.eveningReminderEnabled
                    when (state.settings.themeMode) {
                        ThemeMode.DARK -> binding.chipThemeDark.isChecked = true
                        ThemeMode.LIGHT -> binding.chipThemeLight.isChecked = true
                        ThemeMode.SYSTEM -> binding.chipThemeSystem.isChecked = true
                    }
                    suppressListeners = false

                    binding.tvLastBackupInfo.text = if (state.settings.lastBackupTimestamp > 0L) {
                        "Backup terakhir: ${DateRangeHelper.formatDate(state.settings.lastBackupTimestamp)}"
                    } else {
                        "Backup terakhir: Belum pernah"
                    }
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(requireContext())
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun showCsvImportPreviewDialog(rows: List<CsvTransactionRow>) {
        val validCount = rows.count { it.isValid }
        val dupCount = rows.count { it.isDuplicate }
        val errCount = rows.count { !it.isValid && !it.isDuplicate }

        val previewLines = rows.take(6).joinToString("\n") { r ->
            val status = when {
                r.isValid -> "OK"
                r.isDuplicate -> "DUPLIKAT"
                else -> "ERROR: ${r.errorMessage}"
            }
            "• Baris ${r.rowNumber}: ${r.dateString} | ${r.type?.name ?: "?"} | Rp ${r.amount ?: 0} ($status)"
        }

        val summaryText = "Total baris: ${rows.size}\nValid (siap impor): $validCount\nDuplikat (dilewati): $dupCount\nGagal validasi: $errCount\n\nPreview:\n$previewLines"

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Preview Impor CSV")
            .setMessage(summaryText)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Impor Sekarang") { _, _ ->
                viewModel.confirmImportCsv(rows) { report ->
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Hasil Impor CSV")
                        .setMessage(
                            "Berhasil diimpor: ${report.importedCount}\n" +
                                "Duplikat dilewati: ${report.duplicateCount}\n" +
                                "Gagal: ${report.failedCount}"
                        )
                        .setPositiveButton("Selesai", null)
                        .show()
                }
            }
            .show()
    }

    private fun showManageCategoriesDialog() {
        val items = categoriesCache.map { "${it.name} (${if (it.type == CategoryType.INCOME) "Pemasukan" else "Pengeluaran"})" }.toTypedArray()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Kelola Kategori")
            .setItems(items) { _, which ->
                val cat = categoriesCache[which]
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(cat.name)
                    .setItems(arrayOf("Edit Kategori", "Hapus Kategori")) { _, action ->
                        if (action == 0) {
                            showCategoryFormDialog(cat)
                        } else {
                            handleSafeDeleteCategory(cat)
                        }
                    }
                    .show()
            }
            .setPositiveButton("+ Tambah Kategori") { _, _ -> showCategoryFormDialog(null) }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun showCategoryFormDialog(editCategory: CategoryEntity?) {
        val ctx = requireContext()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val etName = EditText(ctx).apply {
            hint = "Nama Kategori"
            setText(editCategory?.name.orEmpty())
        }
        val spinnerType = Spinner(ctx).apply {
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, arrayOf("Pengeluaran", "Pemasukan"))
            if (editCategory != null) {
                setSelection(if (editCategory.type == CategoryType.INCOME) 1 else 0)
                isEnabled = false
            }
        }
        val colors = listOf("#0D9488", "#10B981", "#3B82F6", "#F59E0B", "#EF4444", "#8B5CF6", "#EC4899")
        val spinnerColor = Spinner(ctx).apply {
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, colors)
            val idx = colors.indexOf(editCategory?.colorHex)
            if (idx >= 0) setSelection(idx)
        }
        container.addView(etName)
        container.addView(spinnerType)
        container.addView(spinnerColor)

        MaterialAlertDialogBuilder(ctx)
            .setTitle(if (editCategory == null) "Tambah Kategori" else "Edit Kategori")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                val name = etName.text.toString().trim()
                if (name.isEmpty()) {
                    Toast.makeText(ctx, "Nama kategori wajib diisi", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val type = if (spinnerType.selectedItemPosition == 1) CategoryType.INCOME else CategoryType.EXPENSE
                val color = colors[spinnerColor.selectedItemPosition]
                viewModel.saveCategory(name, type, color, editCategory) { res ->
                    res.onFailure {
                        Toast.makeText(ctx, it.localizedMessage ?: "Gagal menyimpan kategori", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .show()
    }

    private fun handleSafeDeleteCategory(category: CategoryEntity) {
        viewModel.checkCategoryUsage(category.id) { txCount ->
            if (txCount == 0) {
                viewModel.deleteCategory(category, null) { res ->
                    res.onFailure { Toast.makeText(requireContext(), it.localizedMessage, Toast.LENGTH_SHORT).show() }
                }
            } else {
                val alternatives = categoriesCache.filter { it.id != category.id && it.type == category.type }
                if (alternatives.isEmpty()) {
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Tidak Dapat Menghapus")
                        .setMessage("Kategori ini digunakan oleh $txCount transaksi dan tidak ada kategori lain bertipe sama untuk pemindahan data.")
                        .setPositiveButton("Tutup", null)
                        .show()
                    return@checkCategoryUsage
                }
                val names = alternatives.map { it.name }.toTypedArray()
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Pindahkan $txCount Transaksi ke:")
                    .setItems(names) { _, which ->
                        val target = alternatives[which]
                        viewModel.deleteCategory(category, target.id) { res ->
                            res.onSuccess {
                                Toast.makeText(requireContext(), "Transaksi dipindahkan ke ${target.name} dan kategori dihapus.", Toast.LENGTH_SHORT).show()
                            }.onFailure {
                                Toast.makeText(requireContext(), it.localizedMessage, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            }
        }
    }

    private fun showManageWalletsDialog() {
        val items = walletsCache.map { "${it.name} (${CurrencyFormatter.formatRupiah(it.currentBalance)})" }.toTypedArray()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Kelola Dompet / Rekening")
            .setItems(items) { _, which ->
                val wallet = walletsCache[which]
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(wallet.name)
                    .setItems(arrayOf("Edit Dompet", "Hapus Dompet")) { _, action ->
                        if (action == 0) {
                            showWalletFormDialog(wallet)
                        } else {
                            viewModel.deleteWallet(wallet) { deleted ->
                                if (!deleted) {
                                    Toast.makeText(requireContext(), "Dompet default atau yang memiliki transaksi tidak dapat dihapus.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                    .show()
            }
            .setPositiveButton("+ Tambah Dompet") { _, _ -> showWalletFormDialog(null) }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun showWalletFormDialog(editWallet: WalletEntity?) {
        val ctx = requireContext()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val etName = EditText(ctx).apply {
            hint = "Nama Dompet / Rekening"
            setText(editWallet?.name.orEmpty())
        }
        val spinnerType = Spinner(ctx).apply {
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, arrayOf("Tunai", "Bank", "E-Wallet"))
            if (editWallet != null) {
                setSelection(editWallet.type.ordinal)
            }
        }
        val etBalance = EditText(ctx).apply {
            hint = "Saldo Awal (Rp)"
            inputType = InputType.TYPE_CLASS_NUMBER
            if (editWallet != null) {
                visibility = View.GONE
            }
        }
        container.addView(etName)
        container.addView(spinnerType)
        container.addView(etBalance)

        MaterialAlertDialogBuilder(ctx)
            .setTitle(if (editWallet == null) "Tambah Dompet" else "Edit Dompet")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                val name = etName.text.toString().trim()
                if (name.isEmpty()) {
                    Toast.makeText(ctx, "Nama dompet wajib diisi", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val type = WalletType.entries[spinnerType.selectedItemPosition]
                val balance = etBalance.text.toString().trim().toLongOrNull() ?: 0L
                viewModel.saveWallet(name, type, balance, "#0D9488", editWallet) { res ->
                    res.onFailure {
                        Toast.makeText(ctx, it.localizedMessage ?: "Gagal menyimpan dompet", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
