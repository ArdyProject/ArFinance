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
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.ArFinance.go.ArFinanceApp
import com.ArFinance.go.data.database.entity.CategoryEntity
import com.ArFinance.go.databinding.FragmentBudgetsBinding
import com.ArFinance.go.models.BudgetProgressItem
import com.ArFinance.go.ui.adapters.BudgetAdapter
import com.ArFinance.go.ui.viewmodel.ArFinanceViewModelFactory
import com.ArFinance.go.ui.viewmodel.BudgetsViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class BudgetsFragment : Fragment() {

    private var _binding: FragmentBudgetsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: BudgetsViewModel by viewModels {
        ArFinanceViewModelFactory((requireActivity().application as ArFinanceApp).repository)
    }

    private lateinit var budgetAdapter: BudgetAdapter
    private var expenseCategories: List<CategoryEntity> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBudgetsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        budgetAdapter = BudgetAdapter { item ->
            showBudgetOptionsDialog(item)
        }
        binding.rvBudgets.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = budgetAdapter
        }

        binding.btnBackBudgets.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.btnBudgetPrevMonth.setOnClickListener { viewModel.previousMonth() }
        binding.btnBudgetNextMonth.setOnClickListener { viewModel.nextMonth() }
        binding.fabAddBudget.setOnClickListener { showAddOrEditBudgetDialog(null) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    expenseCategories = state.expenseCategories
                    binding.tvBudgetMonthTitle.text = state.monthTitle
                    budgetAdapter.submitList(state.items)
                    binding.tvBudgetsEmpty.visibility = if (state.items.isEmpty()) View.VISIBLE else View.GONE
                }
            }
        }
    }

    private fun showBudgetOptionsDialog(item: BudgetProgressItem) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Anggaran ${item.categoryName}")
            .setItems(arrayOf("Ubah Batas Anggaran", "Hapus Anggaran")) { _, which ->
                if (which == 0) {
                    showAddOrEditBudgetDialog(item)
                } else {
                    viewModel.deleteBudget(item.budgetId, item.categoryId, item.limitAmount)
                }
            }
            .show()
    }

    private fun showAddOrEditBudgetDialog(editItem: BudgetProgressItem?) {
        if (expenseCategories.isEmpty()) {
            Toast.makeText(requireContext(), "Tidak ada kategori pengeluaran", Toast.LENGTH_SHORT).show()
            return
        }
        val ctx = requireContext()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val spinnerCat = Spinner(ctx).apply {
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, expenseCategories.map { it.name })
            if (editItem != null) {
                val idx = expenseCategories.indexOfFirst { it.id == editItem.categoryId }
                if (idx >= 0) setSelection(idx)
                isEnabled = false
            }
        }
        val etLimit = EditText(ctx).apply {
            hint = "Batas Pengeluaran Bulanan (Rp)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(editItem?.limitAmount?.toString().orEmpty())
        }
        container.addView(spinnerCat)
        container.addView(etLimit)

        MaterialAlertDialogBuilder(ctx)
            .setTitle(if (editItem == null) "Buat Anggaran Bulanan" else "Ubah Anggaran")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                val cat = expenseCategories[spinnerCat.selectedItemPosition.coerceIn(expenseCategories.indices)]
                val limit = etLimit.text.toString().trim().toLongOrNull() ?: 0L
                if (limit <= 0L) {
                    Toast.makeText(ctx, "Masukkan batas anggaran lebih dari 0", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                viewModel.saveBudget(cat.id, limit) { res ->
                    res.onFailure {
                        Toast.makeText(ctx, it.localizedMessage ?: "Gagal menyimpan anggaran", Toast.LENGTH_SHORT).show()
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
