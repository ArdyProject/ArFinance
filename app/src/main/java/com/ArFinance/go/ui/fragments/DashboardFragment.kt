package com.ArFinance.go.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.util.Pair
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.ArFinance.go.ArFinanceApp
import com.ArFinance.go.R
import com.ArFinance.go.databinding.FragmentDashboardBinding
import com.ArFinance.go.models.DateFilterPreset
import com.ArFinance.go.ui.MainActivity
import com.ArFinance.go.ui.adapters.TransactionAdapter
import com.ArFinance.go.ui.viewmodel.ArFinanceViewModelFactory
import com.ArFinance.go.ui.viewmodel.DashboardViewModel
import com.ArFinance.go.utils.CurrencyFormatter
import com.google.android.material.datepicker.MaterialDatePicker
import kotlinx.coroutines.launch

class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DashboardViewModel by viewModels {
        ArFinanceViewModelFactory((requireActivity().application as ArFinanceApp).repository)
    }

    private lateinit var recentAdapter: TransactionAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        recentAdapter = TransactionAdapter(
            onItemClick = { item ->
                (activity as? MainActivity)?.openTransactionForm(editTransactionId = item.id)
            }
        )
        binding.rvDashboardRecent.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = recentAdapter
        }

        binding.btnQuickAddTx.setOnClickListener {
            (activity as? MainActivity)?.openTransactionForm()
        }

        binding.tvSeeAllTransactions.setOnClickListener {
            (activity as? MainActivity)?.switchRootTab(TransactionsFragment(), R.id.nav_transactions)
        }

        binding.chipToday.setOnClickListener { viewModel.setPreset(DateFilterPreset.TODAY) }
        binding.chipWeek.setOnClickListener { viewModel.setPreset(DateFilterPreset.THIS_WEEK) }
        binding.chipMonth.setOnClickListener { viewModel.setPreset(DateFilterPreset.THIS_MONTH) }
        binding.chipYear.setOnClickListener { viewModel.setPreset(DateFilterPreset.THIS_YEAR) }
        binding.chipCustom.setOnClickListener { showCustomDateRangePicker() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    binding.tvPeriodLabel.text = "Periode: ${state.dateRange.label}"
                    binding.tvTotalBalance.text = CurrencyFormatter.formatRupiah(state.summary.totalWalletBalance)
                    binding.tvPeriodIncome.text = CurrencyFormatter.formatRupiah(state.summary.periodIncome)
                    binding.tvPeriodExpense.text = CurrencyFormatter.formatRupiah(state.summary.periodExpense)
                    binding.tvNetCashflow.text = CurrencyFormatter.formatRupiah(state.summary.netCashflow, showPlusSign = true)
                    binding.tvTotalSavings.text = CurrencyFormatter.formatRupiah(state.summary.totalSavingsBalance)
                    binding.tvDashboardDebt.text = CurrencyFormatter.formatRupiah(state.summary.activeDebtRemaining)
                    binding.tvDashboardReceivable.text = CurrencyFormatter.formatRupiah(state.summary.activeReceivableRemaining)

                    val budgetPct = if (state.summary.budgetTotalLimit <= 0L) {
                        0
                    } else {
                        ((state.summary.budgetTotalSpent * 100.0) / state.summary.budgetTotalLimit).toInt()
                    }
                    binding.tvBudgetProgressSummary.text = if (state.summary.budgetTotalLimit <= 0L) {
                        "Belum diatur"
                    } else {
                        "$budgetPct% terpakai"
                    }
                    binding.progressDashboardBudget.progress = budgetPct.coerceIn(0, 100)

                    binding.chartDashboardBar.setData(state.chartPoints)
                    recentAdapter.submitList(state.recentTransactions)
                    binding.tvDashboardEmpty.visibility = if (state.recentTransactions.isEmpty()) View.VISIBLE else View.GONE
                }
            }
        }
    }

    private fun showCustomDateRangePicker() {
        val picker = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText("Pilih Rentang Tanggal")
            .setSelection(Pair(MaterialDatePicker.thisMonthInUtcMilliseconds(), MaterialDatePicker.todayInUtcMilliseconds()))
            .build()
        picker.addOnPositiveButtonClickListener { selection ->
            val start = selection.first ?: return@addOnPositiveButtonClickListener
            val end = selection.second ?: return@addOnPositiveButtonClickListener
            viewModel.setCustomRange(start, end)
        }
        picker.show(parentFragmentManager, "dashboard_date_range")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
