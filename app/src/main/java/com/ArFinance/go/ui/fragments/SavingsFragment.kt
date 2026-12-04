package com.ArFinance.go.ui.fragments

import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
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
import com.ArFinance.go.data.database.entity.SavingsGoalEntity
import com.ArFinance.go.data.database.entity.WalletEntity
import com.ArFinance.go.databinding.FragmentSavingsBinding
import com.ArFinance.go.domain.DateRangeHelper
import com.ArFinance.go.models.SavingsHistoryType
import com.ArFinance.go.ui.adapters.SavingsGoalAdapter
import com.ArFinance.go.ui.viewmodel.ArFinanceViewModelFactory
import com.ArFinance.go.ui.viewmodel.SavingsViewModel
import com.ArFinance.go.utils.CurrencyFormatter
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

class SavingsFragment : Fragment() {

    private var _binding: FragmentSavingsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SavingsViewModel by viewModels {
        ArFinanceViewModelFactory((requireActivity().application as ArFinanceApp).repository)
    }

    private lateinit var goalAdapter: SavingsGoalAdapter
    private var wallets: List<WalletEntity> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSavingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        goalAdapter = SavingsGoalAdapter(
            onDeposit = { goal -> showDepositWithdrawDialog(goal, isDeposit = true) },
            onWithdraw = { goal -> showDepositWithdrawDialog(goal, isDeposit = false) },
            onHistory = { goal -> showHistoryDialog(goal) },
            onEditOrDelete = { goal -> showGoalOptionsDialog(goal) }
        )

        binding.rvSavingsGoals.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = goalAdapter
        }

        binding.fabAddGoal.setOnClickListener { showGoalFormDialog(null) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    wallets = state.wallets
                    binding.tvTotalSavingsHeader.text = CurrencyFormatter.formatRupiah(state.totalSavings)
                    goalAdapter.submitList(state.goals)
                    binding.tvSavingsEmpty.visibility = if (state.goals.isEmpty()) View.VISIBLE else View.GONE
                }
            }
        }
    }

    private fun showGoalOptionsDialog(goal: SavingsGoalEntity) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(goal.name)
            .setItems(arrayOf("Edit Target", "Hapus Target")) { _, which ->
                if (which == 0) {
                    showGoalFormDialog(goal)
                } else {
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Hapus Target Tabungan")
                        .setMessage("Hapus target \"${goal.name}\"?")
                        .setNegativeButton("Batal", null)
                        .setPositiveButton("Hapus") { _, _ -> viewModel.deleteGoal(goal) }
                        .show()
                }
            }
            .show()
    }

    private fun showGoalFormDialog(editGoal: SavingsGoalEntity?) {
        val ctx = requireContext()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val etName = EditText(ctx).apply {
            hint = "Nama Target (misal: Dana Darurat)"
            setText(editGoal?.name.orEmpty())
        }
        val etTarget = EditText(ctx).apply {
            hint = "Nominal Target (Rp)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(editGoal?.targetAmount?.toString().orEmpty())
        }
        val etDesc = EditText(ctx).apply {
            hint = "Deskripsi (opsional)"
            setText(editGoal?.description.orEmpty())
        }

        var startMillis = editGoal?.startDateMillis ?: DateRangeHelper.startOfDayMillis(LocalDate.now())
        var targetMillis = editGoal?.targetDateMillis ?: DateRangeHelper.startOfDayMillis(LocalDate.now().plusMonths(6))

        val tvTargetDate = TextView(ctx).apply {
            text = "Target Selesai: ${DateRangeHelper.formatDate(targetMillis)} (Ketuk untuk ubah)"
            setPadding(0, 20, 0, 12)
            setOnClickListener {
                val picker = MaterialDatePicker.Builder.datePicker()
                    .setTitleText("Pilih Tanggal Target Selesai")
                    .setSelection(targetMillis)
                    .build()
                picker.addOnPositiveButtonClickListener { sel ->
                    targetMillis = DateRangeHelper.startOfDayMillis(DateRangeHelper.toLocalDate(sel))
                    text = "Target Selesai: ${DateRangeHelper.formatDate(targetMillis)}"
                }
                picker.show(parentFragmentManager, "goal_target_date")
            }
        }

        container.addView(etName)
        container.addView(etTarget)
        container.addView(etDesc)
        container.addView(tvTargetDate)

        MaterialAlertDialogBuilder(ctx)
            .setTitle(if (editGoal == null) "Buat Target Tabungan" else "Edit Target Tabungan")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                val name = etName.text.toString().trim()
                val targetAmount = etTarget.text.toString().trim().toLongOrNull() ?: 0L
                if (name.isEmpty() || targetAmount <= 0L) {
                    Toast.makeText(ctx, "Nama dan nominal target wajib valid", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val entity = editGoal?.copy(
                    name = name,
                    targetAmount = targetAmount,
                    targetDateMillis = targetMillis,
                    description = etDesc.text.toString().trim()
                ) ?: SavingsGoalEntity(
                    name = name,
                    targetAmount = targetAmount,
                    startDateMillis = startMillis,
                    targetDateMillis = targetMillis,
                    description = etDesc.text.toString().trim()
                )
                viewModel.saveGoal(entity, isEdit = editGoal != null) { res ->
                    res.onFailure {
                        Toast.makeText(ctx, it.localizedMessage ?: "Gagal menyimpan target", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .show()
    }

    private fun showDepositWithdrawDialog(goal: SavingsGoalEntity, isDeposit: Boolean) {
        if (wallets.isEmpty()) {
            Toast.makeText(requireContext(), "Tidak ada dompet tersedia", Toast.LENGTH_SHORT).show()
            return
        }
        val ctx = requireContext()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val spinnerWallet = Spinner(ctx).apply {
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, wallets.map { "${it.name} (${CurrencyFormatter.formatRupiah(it.currentBalance)})" })
        }
        val etAmount = EditText(ctx).apply {
            hint = "Nominal (Rp)"
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val etNote = EditText(ctx).apply {
            hint = "Catatan (opsional)"
        }
        container.addView(spinnerWallet)
        container.addView(etAmount)
        container.addView(etNote)

        MaterialAlertDialogBuilder(ctx)
            .setTitle(if (isDeposit) "Setor ke ${goal.name}" else "Tarik dari ${goal.name}")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Proses") { _, _ ->
                val amount = etAmount.text.toString().trim().toLongOrNull() ?: 0L
                val wallet = wallets[spinnerWallet.selectedItemPosition.coerceIn(wallets.indices)]
                val note = etNote.text.toString().trim()
                if (amount <= 0L) {
                    Toast.makeText(ctx, "Nominal harus lebih dari 0", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val callback: (Result<Unit>) -> Unit = { res ->
                    res.onFailure {
                        Toast.makeText(ctx, it.localizedMessage ?: "Operasi gagal", Toast.LENGTH_SHORT).show()
                    }
                }
                if (isDeposit) {
                    viewModel.deposit(goal.id, wallet.id, amount, note, callback)
                } else {
                    viewModel.withdraw(goal.id, wallet.id, amount, note, callback)
                }
            }
            .show()
    }

    private fun showHistoryDialog(goal: SavingsGoalEntity) {
        lifecycleScope.launch {
            val history = viewModel.observeHistory(goal.id).first()
            val lines = if (history.isEmpty()) {
                arrayOf("Belum ada riwayat setoran atau penarikan.")
            } else {
                history.map { h ->
                    val label = if (h.type == SavingsHistoryType.DEPOSIT) "Setoran" else "Penarikan"
                    "$label ${CurrencyFormatter.formatRupiah(h.amount)} · ${DateRangeHelper.formatDate(h.timestamp)}" +
                        if (h.note.isNotBlank()) "\n${h.note}" else ""
                }.toTypedArray()
            }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Riwayat: ${goal.name}")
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
