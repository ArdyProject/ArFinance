package com.ArFinance.go.ui.fragments

import android.app.TimePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.ArFinance.go.ArFinanceApp
import com.ArFinance.go.data.database.entity.CategoryEntity
import com.ArFinance.go.data.database.entity.TransactionEntity
import com.ArFinance.go.data.database.entity.WalletEntity
import com.ArFinance.go.databinding.BottomSheetTransactionFormBinding
import com.ArFinance.go.domain.DateRangeHelper
import com.ArFinance.go.models.CategoryType
import com.ArFinance.go.models.TransactionType
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.datepicker.MaterialDatePicker
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

class TransactionFormBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetTransactionFormBinding? = null
    private val binding get() = _binding!!

    private var selectedDateMillis: Long = DateRangeHelper.startOfDayMillis(LocalDate.now())
    private var selectedTimeString: String = DateRangeHelper.currentTimeString()
    private var selectedType: TransactionType = TransactionType.EXPENSE

    private var wallets: List<WalletEntity> = emptyList()
    private var allCategories: List<CategoryEntity> = emptyList()
    private var filteredCategories: List<CategoryEntity> = emptyList()
    private var editingTransaction: TransactionEntity? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetTransactionFormBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val app = requireActivity().application as ArFinanceApp
        val repo = app.repository
        val editId = arguments?.getLong(ARG_EDIT_ID, -1L) ?: -1L
        val prefillAmount = arguments?.getLong(ARG_PREFILL_AMOUNT, -1L) ?: -1L
        val prefillNote = arguments?.getString(ARG_PREFILL_NOTE).orEmpty()
        val prefillTypeName = arguments?.getString(ARG_PREFILL_TYPE)

        if (prefillAmount > 0L) {
            binding.etAmount.setText(prefillAmount.toString())
        }
        if (prefillNote.isNotBlank()) {
            binding.etNote.setText(prefillNote)
        }
        if (prefillTypeName != null) {
            selectedType = runCatching { TransactionType.valueOf(prefillTypeName) }.getOrDefault(TransactionType.EXPENSE)
        }

        lifecycleScope.launch {
            wallets = repo.getAllWallets()
            allCategories = repo.getAllCategories()

            if (editId > 0L) {
                editingTransaction = app.database.transactionDao().getById(editId)
                editingTransaction?.let { tx ->
                    binding.tvFormTitle.text = "Edit Transaksi"
                    selectedType = tx.type
                    selectedDateMillis = tx.dateMillis
                    selectedTimeString = tx.timeString
                    binding.etAmount.setText(tx.amount.toString())
                    binding.etNote.setText(tx.note)
                }
            }

            bindWallets()
            bindTypeChips()
            updateDateTimeButtons()
        }

        binding.chipTypeExpense.setOnClickListener {
            selectedType = TransactionType.EXPENSE
            refreshTypeDependentUi()
        }
        binding.chipTypeIncome.setOnClickListener {
            selectedType = TransactionType.INCOME
            refreshTypeDependentUi()
        }
        binding.chipTypeTransfer.setOnClickListener {
            selectedType = TransactionType.TRANSFER
            refreshTypeDependentUi()
        }

        binding.btnPickDate.setOnClickListener {
            val picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText("Tanggal Transaksi")
                .setSelection(selectedDateMillis)
                .build()
            picker.addOnPositiveButtonClickListener { millis ->
                selectedDateMillis = DateRangeHelper.startOfDayMillis(DateRangeHelper.toLocalDate(millis))
                updateDateTimeButtons()
            }
            picker.show(parentFragmentManager, "tx_form_date")
        }

        binding.btnPickTime.setOnClickListener {
            val parts = selectedTimeString.split(":")
            val hour = parts.getOrNull(0)?.toIntOrNull() ?: 12
            val min = parts.getOrNull(1)?.toIntOrNull() ?: 0
            TimePickerDialog(requireContext(), { _, h, m ->
                selectedTimeString = String.format(Locale.US, "%02d:%02d", h, m)
                updateDateTimeButtons()
            }, hour, min, true).show()
        }

        binding.btnCancelTx.setOnClickListener { dismiss() }
        binding.btnSaveTx.setOnClickListener { submitTransaction(repo) }
    }

    private fun bindWallets() {
        val walletNames = wallets.map { it.name }
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, walletNames)
        binding.spinnerWallet.adapter = adapter
        binding.spinnerTargetWallet.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, walletNames)

        editingTransaction?.let { tx ->
            val srcIdx = wallets.indexOfFirst { it.id == tx.walletId }
            if (srcIdx >= 0) binding.spinnerWallet.setSelection(srcIdx)
            val dstIdx = wallets.indexOfFirst { it.id == tx.targetWalletId }
            if (dstIdx >= 0) binding.spinnerTargetWallet.setSelection(dstIdx)
        } ?: run {
            if (wallets.size > 1) binding.spinnerTargetWallet.setSelection(1)
        }
    }

    private fun bindTypeChips() {
        when (selectedType) {
            TransactionType.INCOME -> binding.chipTypeIncome.isChecked = true
            TransactionType.TRANSFER -> binding.chipTypeTransfer.isChecked = true
            else -> binding.chipTypeExpense.isChecked = true
        }
        refreshTypeDependentUi()
    }

    private fun refreshTypeDependentUi() {
        val isTransfer = selectedType == TransactionType.TRANSFER
        binding.layoutTargetWallet.visibility = if (isTransfer) View.VISIBLE else View.GONE
        binding.layoutCategory.visibility = if (isTransfer) View.GONE else View.VISIBLE

        if (!isTransfer) {
            val catType = if (selectedType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
            filteredCategories = allCategories.filter { it.type == catType }
            val adapter = ArrayAdapter(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                filteredCategories.map { it.name }
            )
            binding.spinnerCategory.adapter = adapter
            editingTransaction?.categoryId?.let { cid ->
                val idx = filteredCategories.indexOfFirst { it.id == cid }
                if (idx >= 0) binding.spinnerCategory.setSelection(idx)
            }
        }
    }

    private fun updateDateTimeButtons() {
        binding.btnPickDate.text = DateRangeHelper.formatDate(selectedDateMillis)
        binding.btnPickTime.text = selectedTimeString
    }

    private fun submitTransaction(repo: com.ArFinance.go.data.repository.ArFinanceRepository) {
        val amount = binding.etAmount.text?.toString()?.trim()?.toLongOrNull()
        if (amount == null || amount <= 0L) {
            binding.etAmount.error = "Masukkan nominal lebih dari 0"
            return
        }
        if (wallets.isEmpty()) {
            Toast.makeText(requireContext(), "Buat dompet terlebih dahulu", Toast.LENGTH_SHORT).show()
            return
        }

        val wallet = wallets[binding.spinnerWallet.selectedItemPosition.coerceIn(wallets.indices)]
        var targetWalletId: Long? = null
        var categoryId: Long? = null

        if (selectedType == TransactionType.TRANSFER) {
            if (wallets.size < 2) {
                Toast.makeText(requireContext(), "Minimal diperlukan 2 dompet untuk transfer internal", Toast.LENGTH_SHORT).show()
                return
            }
            val target = wallets[binding.spinnerTargetWallet.selectedItemPosition.coerceIn(wallets.indices)]
            if (target.id == wallet.id) {
                Toast.makeText(requireContext(), "Dompet tujuan harus berbeda dari dompet asal", Toast.LENGTH_SHORT).show()
                return
            }
            targetWalletId = target.id
        } else if (filteredCategories.isNotEmpty()) {
            categoryId = filteredCategories[binding.spinnerCategory.selectedItemPosition.coerceIn(filteredCategories.indices)].id
        }

        val note = binding.etNote.text?.toString()?.trim().orEmpty()
        val existing = editingTransaction

        lifecycleScope.launch {
            val result = runCatching {
                if (existing != null) {
                    repo.updateTransaction(
                        existing.copy(
                            amount = amount,
                            type = selectedType,
                            categoryId = categoryId,
                            walletId = wallet.id,
                            targetWalletId = targetWalletId,
                            dateMillis = selectedDateMillis,
                            timeString = selectedTimeString,
                            note = note
                        )
                    )
                } else {
                    repo.insertTransaction(
                        TransactionEntity(
                            amount = amount,
                            type = selectedType,
                            categoryId = categoryId,
                            walletId = wallet.id,
                            targetWalletId = targetWalletId,
                            dateMillis = selectedDateMillis,
                            timeString = selectedTimeString,
                            note = note
                        )
                    )
                }
            }
            result.onSuccess {
                dismiss()
            }.onFailure { err ->
                Toast.makeText(requireContext(), err.localizedMessage ?: "Gagal menyimpan transaksi", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_PREFILL_AMOUNT = "prefill_amount"
        private const val ARG_PREFILL_NOTE = "prefill_note"
        private const val ARG_PREFILL_TYPE = "prefill_type"
        private const val ARG_EDIT_ID = "edit_id"

        fun newInstance(
            prefillAmount: Long? = null,
            prefillNote: String? = null,
            prefillType: TransactionType = TransactionType.EXPENSE,
            editTransactionId: Long? = null
        ): TransactionFormBottomSheet {
            return TransactionFormBottomSheet().apply {
                arguments = Bundle().apply {
                    if (prefillAmount != null) putLong(ARG_PREFILL_AMOUNT, prefillAmount)
                    if (prefillNote != null) putString(ARG_PREFILL_NOTE, prefillNote)
                    putString(ARG_PREFILL_TYPE, prefillType.name)
                    if (editTransactionId != null) putLong(ARG_EDIT_ID, editTransactionId)
                }
            }
        }
    }
}
