package com.ArFinance.go.ui.fragments

import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.ArFinance.go.ArFinanceApp
import com.ArFinance.go.data.database.entity.DebtEntity
import com.ArFinance.go.data.database.entity.WalletEntity
import com.ArFinance.go.databinding.FragmentDebtsBinding
import com.ArFinance.go.domain.DateRangeHelper
import com.ArFinance.go.models.DebtType
import com.ArFinance.go.ui.adapters.DebtAdapter
import com.ArFinance.go.ui.viewmodel.ArFinanceViewModelFactory
import com.ArFinance.go.ui.viewmodel.DebtsViewModel
import com.ArFinance.go.utils.CurrencyFormatter
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

class DebtsFragment : Fragment() {

    private var _binding: FragmentDebtsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DebtsViewModel by viewModels {
        ArFinanceViewModelFactory((requireActivity().application as ArFinanceApp).repository)
    }

    private lateinit var debtAdapter: DebtAdapter
    private var wallets: List<WalletEntity> = emptyList()
    private var currentType: DebtType = DebtType.DEBT

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDebtsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        debtAdapter = DebtAdapter(
            onPay = { debt -> showPaymentDialog(debt) },
            onHistory = { debt -> showPaymentHistoryDialog(debt) },
            onEditOrDelete = { debt -> showDebtOptionsDialog(debt) }
        )
        binding.rvDebts.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = debtAdapter
        }

        binding.btnBackDebts.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.chipDebtTab.setOnClickListener { viewModel.selectType(DebtType.DEBT) }
        binding.chipReceivableTab.setOnClickListener { viewModel.selectType(DebtType.RECEIVABLE) }
        binding.fabAddDebt.setOnClickListener { showDebtFormDialog(null) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    currentType = state.selectedType
                    wallets = state.wallets
                    binding.tvTotalActiveDebt.text = CurrencyFormatter.formatRupiah(state.totalActiveDebt)
                    binding.tvTotalActiveReceivable.text = CurrencyFormatter.formatRupiah(state.totalActiveReceivable)
                    debtAdapter.submitList(state.debts)
                    binding.tvDebtsEmpty.visibility = if (state.debts.isEmpty()) View.VISIBLE else View.GONE
                }
            }
        }
    }

    private fun showDebtOptionsDialog(debt: DebtEntity) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(debt.partyName)
            .setItems(arrayOf("Edit Catatan", "Hapus Catatan")) { _, which ->
                if (which == 0) {
                    showDebtFormDialog(debt)
                } else {
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Hapus Catatan")
                        .setMessage("Hapus catatan ${debt.partyName}?")
                        .setNegativeButton("Batal", null)
                        .setPositiveButton("Hapus") { _, _ -> viewModel.deleteDebt(debt) }
                        .show()
                }
            }
            .show()
    }

    private fun showDebtFormDialog(editDebt: DebtEntity?) {
        val ctx = requireContext()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val etParty = EditText(ctx).apply {
            hint = "Nama Pihak (Pemberi / Penerima)"
            setText(editDebt?.partyName.orEmpty())
        }
        val etAmount = EditText(ctx).apply {
            hint = "Nominal Total (Rp)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(editDebt?.totalAmount?.toString().orEmpty())
        }
        val etDesc = EditText(ctx).apply {
            hint = "Deskripsi / Keterangan"
            setText(editDebt?.description.orEmpty())
        }
        var txDateMillis = editDebt?.transactionDateMillis ?: DateRangeHelper.startOfDayMillis(LocalDate.now())
        var dueDateMillis = editDebt?.dueDateMillis ?: DateRangeHelper.startOfDayMillis(LocalDate.now().plusDays(14))

        val tvDue = TextView(ctx).apply {
            text = "Jatuh Tempo: ${DateRangeHelper.formatDate(dueDateMillis)} (Ketuk untuk ubah)"
            setPadding(0, 18, 0, 10)
            setOnClickListener {
                val picker = MaterialDatePicker.Builder.datePicker()
                    .setTitleText("Pilih Tanggal Jatuh Tempo")
                    .setSelection(dueDateMillis)
                    .build()
                picker.addOnPositiveButtonClickListener { sel ->
                    dueDateMillis = DateRangeHelper.startOfDayMillis(DateRangeHelper.toLocalDate(sel))
                    text = "Jatuh Tempo: ${DateRangeHelper.formatDate(dueDateMillis)}"
                }
                picker.show(parentFragmentManager, "debt_due_date")
            }
        }
        val cbReminder = CheckBox(ctx).apply {
            text = "Aktifkan pengingat jatuh tempo"
            isChecked = editDebt?.reminderEnabled ?: true
        }

        container.addView(etParty)
        container.addView(etAmount)
        container.addView(etDesc)
        container.addView(tvDue)
        container.addView(cbReminder)

        val title = if (editDebt == null) {
            if (currentType == DebtType.DEBT) "Tambah Hutang" else "Tambah Piutang"
        } else {
            "Edit Catatan"
        }

        MaterialAlertDialogBuilder(ctx)
            .setTitle(title)
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                val party = etParty.text.toString().trim()
                val total = etAmount.text.toString().trim().toLongOrNull() ?: 0L
                if (party.isEmpty() || total <= 0L) {
                    Toast.makeText(ctx, "Nama pihak dan nominal wajib valid", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val entity = editDebt?.copy(
                    partyName = party,
                    totalAmount = total,
                    dueDateMillis = dueDateMillis,
                    description = etDesc.text.toString().trim(),
                    reminderEnabled = cbReminder.isChecked
                ) ?: DebtEntity(
                    type = currentType,
                    partyName = party,
                    totalAmount = total,
                    transactionDateMillis = txDateMillis,
                    dueDateMillis = dueDateMillis,
                    description = etDesc.text.toString().trim(),
                    reminderEnabled = cbReminder.isChecked
                )
                viewModel.saveDebt(entity, isEdit = editDebt != null) { res ->
                    res.onFailure {
                        Toast.makeText(ctx, it.localizedMessage ?: "Gagal menyimpan", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .show()
    }

    private fun showPaymentDialog(debt: DebtEntity) {
        if (wallets.isEmpty()) {
            Toast.makeText(requireContext(), "Tidak ada dompet tersedia", Toast.LENGTH_SHORT).show()
            return
        }
        val remaining = (debt.totalAmount - debt.paidAmount).coerceAtLeast(0L)
        if (remaining <= 0L) return

        val ctx = requireContext()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val spinnerWallet = Spinner(ctx).apply {
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, wallets.map { "${it.name} (${CurrencyFormatter.formatRupiah(it.currentBalance)})" })
        }
        val etAmount = EditText(ctx).apply {
            hint = "Nominal Pembayaran (Sisa: ${CurrencyFormatter.formatRupiah(remaining)})"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(remaining.toString())
        }
        val etNote = EditText(ctx).apply {
            hint = "Catatan (opsional)"
        }
        container.addView(spinnerWallet)
        container.addView(etAmount)
        container.addView(etNote)

        MaterialAlertDialogBuilder(ctx)
            .setTitle(if (debt.type == DebtType.DEBT) "Bayar Hutang ke ${debt.partyName}" else "Terima Piutang dari ${debt.partyName}")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setNeutralButton("Lunasi Penuh") { _, _ ->
                val wallet = wallets[spinnerWallet.selectedItemPosition.coerceIn(wallets.indices)]
                viewModel.recordPayment(debt.id, wallet.id, remaining, "Pelunasan penuh") { res ->
                    res.onFailure {
                        Toast.makeText(ctx, it.localizedMessage ?: "Gagal memproses pelunasan", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setPositiveButton("Bayar") { _, _ ->
                val amount = etAmount.text.toString().trim().toLongOrNull() ?: 0L
                val wallet = wallets[spinnerWallet.selectedItemPosition.coerceIn(wallets.indices)]
                if (amount <= 0L) {
                    Toast.makeText(ctx, "Nominal pembayaran harus > 0", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                viewModel.recordPayment(debt.id, wallet.id, amount, etNote.text.toString().trim()) { res ->
                    res.onFailure {
                        Toast.makeText(ctx, it.localizedMessage ?: "Gagal memproses pembayaran", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .show()
    }

    private fun showPaymentHistoryDialog(debt: DebtEntity) {
        lifecycleScope.launch {
            val payments = viewModel.observePayments(debt.id).first()
            val lines = if (payments.isEmpty()) {
                arrayOf("Belum ada riwayat cicilan atau pelunasan.")
            } else {
                payments.map { p ->
                    "${CurrencyFormatter.formatRupiah(p.amount)} · ${DateRangeHelper.formatDate(p.paymentDateMillis)}" +
                        if (p.note.isNotBlank()) "\n${p.note}" else ""
                }.toTypedArray()
            }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Riwayat Pembayaran: ${debt.partyName}")
                .setItems(lines, null)
                .setPositiveButton("Tutup", null)
                .show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
