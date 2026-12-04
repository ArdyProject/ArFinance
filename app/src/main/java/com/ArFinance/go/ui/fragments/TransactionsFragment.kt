package com.ArFinance.go.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.util.Pair
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.ArFinance.go.ArFinanceApp
import com.ArFinance.go.data.database.entity.CategoryEntity
import com.ArFinance.go.databinding.FragmentTransactionsBinding
import com.ArFinance.go.models.TransactionSortOption
import com.ArFinance.go.models.TransactionType
import com.ArFinance.go.ui.MainActivity
import com.ArFinance.go.ui.adapters.TransactionAdapter
import com.ArFinance.go.ui.viewmodel.ArFinanceViewModelFactory
import com.ArFinance.go.ui.viewmodel.TransactionsViewModel
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class TransactionsFragment : Fragment() {

    private var _binding: FragmentTransactionsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: TransactionsViewModel by viewModels {
        ArFinanceViewModelFactory((requireActivity().application as ArFinanceApp).repository)
    }

    private lateinit var txAdapter: TransactionAdapter
    private var availableCategories: List<CategoryEntity> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTransactionsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        txAdapter = TransactionAdapter(
            onItemClick = { item ->
                (activity as? MainActivity)?.openTransactionForm(editTransactionId = item.id)
            },
            onItemLongClick = { item ->
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Hapus Transaksi")
                    .setMessage("Hapus transaksi ${item.categoryName} senilai Rp ${item.amount}?")
                    .setNegativeButton("Batal", null)
                    .setPositiveButton("Hapus") { _, _ ->
                        viewModel.deleteTransaction(item.id)
                    }
                    .show()
            }
        )

        binding.rvTransactions.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = txAdapter
        }

        binding.fabAddTransaction.setOnClickListener {
            (activity as? MainActivity)?.openTransactionForm()
        }

        binding.etSearchTransactions.doAfterTextChanged { text ->
            viewModel.setSearch(text?.toString().orEmpty())
        }

        binding.btnFilterType.setOnClickListener { showTypeFilterDialog() }
        binding.btnFilterCategory.setOnClickListener { showCategoryFilterDialog() }
        binding.btnFilterDate.setOnClickListener { showDateFilterPicker() }
        binding.btnSortTransactions.setOnClickListener { showSortDialog() }
        binding.btnResetFilters.setOnClickListener {
            binding.etSearchTransactions.setText("")
            viewModel.clearFilters()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    availableCategories = state.categories
                    txAdapter.submitList(state.items)
                    binding.tvTransactionsEmpty.visibility = if (state.items.isEmpty()) View.VISIBLE else View.GONE

                    binding.btnFilterType.text = when (state.filter.typeFilter) {
                        null -> "Jenis: Semua"
                        TransactionType.INCOME -> "Jenis: Pemasukan"
                        TransactionType.EXPENSE -> "Jenis: Pengeluaran"
                        TransactionType.TRANSFER -> "Jenis: Transfer"
                        TransactionType.SAVINGS_DEPOSIT -> "Jenis: Setor Tabungan"
                        TransactionType.SAVINGS_WITHDRAWAL -> "Jenis: Tarik Tabungan"
                        TransactionType.DEBT_PAYMENT -> "Jenis: Cicil Hutang"
                        TransactionType.RECEIVABLE_COLLECTION -> "Jenis: Terima Piutang"
                    }

                    val catName = state.filter.categoryIdFilter?.let { cid ->
                        state.categories.firstOrNull { it.id == cid }?.name
                    } ?: "Semua"
                    binding.btnFilterCategory.text = "Kategori: $catName"

                    binding.btnFilterDate.text = if (state.filter.startDateMillis != null) "Tanggal: Aktif" else "Tanggal: Semua"

                    binding.btnSortTransactions.text = when (state.filter.sortOption) {
                        TransactionSortOption.DATE_DESC -> "Urut: Terbaru"
                        TransactionSortOption.DATE_ASC -> "Urut: Terlama"
                        TransactionSortOption.AMOUNT_DESC -> "Urut: Terbesar"
                        TransactionSortOption.AMOUNT_ASC -> "Urut: Terkecil"
                    }
                }
            }
        }
    }

    private fun showTypeFilterDialog() {
        val labels = arrayOf(
            "Semua Jenis",
            "Pemasukan",
            "Pengeluaran",
            "Transfer Internal",
            "Setoran Tabungan",
            "Penarikan Tabungan"
        )
        val types = arrayOf<TransactionType?>(
            null,
            TransactionType.INCOME,
            TransactionType.EXPENSE,
            TransactionType.TRANSFER,
            TransactionType.SAVINGS_DEPOSIT,
            TransactionType.SAVINGS_WITHDRAWAL
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Filter Jenis Transaksi")
            .setItems(labels) { _, which ->
                viewModel.setTypeFilter(types[which])
            }
            .show()
    }

    private fun showCategoryFilterDialog() {
        val labels = listOf("Semua Kategori") + availableCategories.map { "${it.name} (${it.type.name})" }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Filter Kategori")
            .setItems(labels.toTypedArray()) { _, which ->
                if (which == 0) {
                    viewModel.setCategoryFilter(null)
                } else {
                    viewModel.setCategoryFilter(availableCategories[which - 1].id)
                }
            }
            .show()
    }

    private fun showDateFilterPicker() {
        val picker = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText("Filter Rentang Tanggal")
            .setSelection(Pair(MaterialDatePicker.thisMonthInUtcMilliseconds(), MaterialDatePicker.todayInUtcMilliseconds()))
            .build()
        picker.addOnPositiveButtonClickListener { pair ->
            viewModel.setDateRange(pair.first, pair.second)
        }
        picker.show(parentFragmentManager, "tx_date_filter")
    }

    private fun showSortDialog() {
        val labels = arrayOf("Tanggal Terbaru", "Tanggal Terlama", "Nominal Terbesar", "Nominal Terkecil")
        val options = arrayOf(
            TransactionSortOption.DATE_DESC,
            TransactionSortOption.DATE_ASC,
            TransactionSortOption.AMOUNT_DESC,
            TransactionSortOption.AMOUNT_ASC
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Urutkan Transaksi")
            .setItems(labels) { _, which ->
                viewModel.setSortOption(options[which])
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
