package com.ArFinance.go.ui.fragments

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.util.Pair
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.ArFinance.go.ArFinanceApp
import com.ArFinance.go.R
import com.ArFinance.go.databinding.FragmentStatisticsBinding
import com.ArFinance.go.models.DateFilterPreset
import com.ArFinance.go.ui.viewmodel.ArFinanceViewModelFactory
import com.ArFinance.go.ui.viewmodel.StatisticsViewModel
import com.ArFinance.go.utils.CurrencyFormatter
import com.google.android.material.datepicker.MaterialDatePicker
import kotlinx.coroutines.launch
import java.util.Locale

class StatisticsFragment : Fragment() {

    private var _binding: FragmentStatisticsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: StatisticsViewModel by viewModels {
        ArFinanceViewModelFactory((requireActivity().application as ArFinanceApp).repository)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentStatisticsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBackStats.setOnClickListener { parentFragmentManager.popBackStack() }

        binding.chipStatsWeek.setOnClickListener { viewModel.setPreset(DateFilterPreset.THIS_WEEK) }
        binding.chipStatsMonth.setOnClickListener { viewModel.setPreset(DateFilterPreset.THIS_MONTH) }
        binding.chipStatsYear.setOnClickListener { viewModel.setPreset(DateFilterPreset.THIS_YEAR) }
        binding.chipStatsCustom.setOnClickListener { showCustomRangePicker() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    binding.tvStatsPeriodLabel.text = state.dateRange.label
                    binding.tvStatsIncomeTotal.text = "Masuk: ${CurrencyFormatter.formatRupiah(state.totalIncome)}"
                    binding.tvStatsExpenseTotal.text = "Keluar: ${CurrencyFormatter.formatRupiah(state.totalExpense)}"

                    binding.chartStatsBar.setData(state.periodChartPoints)
                    binding.chartStatsDonut.setData(state.categoryBreakdown)
                    binding.chartStatsBalanceLine.setData(state.periodChartPoints)

                    renderCategoryLegend(state)
                    renderSavingsAndBudgetRows(state)
                }
            }
        }
    }

    private fun renderCategoryLegend(state: com.ArFinance.go.ui.viewmodel.StatisticsUiState) {
        val ctx = requireContext()
        binding.layoutCategoryLegend.removeAllViews()
        if (state.categoryBreakdown.isEmpty()) {
            val empty = TextView(ctx).apply {
                text = "Belum ada pengeluaran pada periode ini."
                setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                textSize = 12f
            }
            binding.layoutCategoryLegend.addView(empty)
            return
        }

        state.categoryBreakdown.forEach { item ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 8, 0, 8)
            }
            val swatch = View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(24, 24).apply {
                    marginEnd = 16
                    gravity = android.view.Gravity.CENTER_VERTICAL
                }
                val color = runCatching { Color.parseColor(item.colorHex) }
                    .getOrDefault(ContextCompat.getColor(ctx, R.color.accent_primary))
                setBackgroundColor(color)
            }
            val label = TextView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                text = "${item.categoryName} (${String.format(Locale.US, "%.1f%%", item.percentage)})"
                setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
                textSize = 13f
            }
            val value = TextView(ctx).apply {
                text = CurrencyFormatter.formatRupiah(item.totalAmount)
                setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                textSize = 13f
            }
            row.addView(swatch)
            row.addView(label)
            row.addView(value)
            binding.layoutCategoryLegend.addView(row)
        }
    }

    private fun renderSavingsAndBudgetRows(state: com.ArFinance.go.ui.viewmodel.StatisticsUiState) {
        val ctx = requireContext()
        binding.layoutStatsSavingsAndBudgets.removeAllViews()

        val savingsTitle = TextView(ctx).apply {
            text = "Target Tabungan (${state.savingsGoals.size})"
            setTextColor(ContextCompat.getColor(ctx, R.color.accent_primary))
            textSize = 13f
            setPadding(0, 4, 0, 6)
        }
        binding.layoutStatsSavingsAndBudgets.addView(savingsTitle)

        if (state.savingsGoals.isEmpty()) {
            binding.layoutStatsSavingsAndBudgets.addView(TextView(ctx).apply {
                text = "Belum ada target tabungan."
                setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                textSize = 12f
            })
        } else {
            state.savingsGoals.forEach { goal ->
                val pct = if (goal.targetAmount <= 0L) 0 else ((goal.currentAmount * 100.0) / goal.targetAmount).toInt()
                binding.layoutStatsSavingsAndBudgets.addView(TextView(ctx).apply {
                    text = "• ${goal.name}: ${CurrencyFormatter.formatRupiah(goal.currentAmount)} / ${CurrencyFormatter.formatRupiah(goal.targetAmount)} ($pct%)"
                    setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
                    textSize = 12f
                    setPadding(0, 4, 0, 4)
                })
            }
        }

        val budgetTitle = TextView(ctx).apply {
            text = "Penggunaan Anggaran Bulan Ini (${state.budgetUsage.size})"
            setTextColor(ContextCompat.getColor(ctx, R.color.accent_primary))
            textSize = 13f
            setPadding(0, 16, 0, 6)
        }
        binding.layoutStatsSavingsAndBudgets.addView(budgetTitle)

        if (state.budgetUsage.isEmpty()) {
            binding.layoutStatsSavingsAndBudgets.addView(TextView(ctx).apply {
                text = "Belum ada anggaran bulan ini."
                setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                textSize = 12f
            })
        } else {
            state.budgetUsage.forEach { b ->
                binding.layoutStatsSavingsAndBudgets.addView(TextView(ctx).apply {
                    text = "• ${b.categoryName}: ${CurrencyFormatter.formatRupiah(b.spentAmount)} / ${CurrencyFormatter.formatRupiah(b.limitAmount)} (${b.percentage}%)"
                    setTextColor(
                        if (b.isExceeded) ContextCompat.getColor(ctx, R.color.semantic_expense)
                        else ContextCompat.getColor(ctx, R.color.text_primary)
                    )
                    textSize = 12f
                    setPadding(0, 4, 0, 4)
                })
            }
        }
    }

    private fun showCustomRangePicker() {
        val picker = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText("Pilih Rentang Tanggal Statistik")
            .setSelection(Pair(MaterialDatePicker.thisMonthInUtcMilliseconds(), MaterialDatePicker.todayInUtcMilliseconds()))
            .build()
        picker.addOnPositiveButtonClickListener { sel ->
            val start = sel.first ?: return@addOnPositiveButtonClickListener
            val end = sel.second ?: return@addOnPositiveButtonClickListener
            viewModel.setCustomRange(start, end)
        }
        picker.show(parentFragmentManager, "stats_custom_range")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
