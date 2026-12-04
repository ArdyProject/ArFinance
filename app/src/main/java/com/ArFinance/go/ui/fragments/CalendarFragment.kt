package com.ArFinance.go.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.ArFinance.go.ArFinanceApp
import com.ArFinance.go.databinding.FragmentCalendarBinding
import com.ArFinance.go.domain.DateRangeHelper
import com.ArFinance.go.models.TransactionType
import com.ArFinance.go.ui.MainActivity
import com.ArFinance.go.ui.adapters.CalendarDayAdapter
import com.ArFinance.go.ui.adapters.TransactionAdapter
import com.ArFinance.go.ui.viewmodel.ArFinanceViewModelFactory
import com.ArFinance.go.ui.viewmodel.CalendarViewModel
import com.ArFinance.go.utils.CurrencyFormatter
import kotlinx.coroutines.launch

class CalendarFragment : Fragment() {

    private var _binding: FragmentCalendarBinding? = null
    private val binding get() = _binding!!

    private val viewModel: CalendarViewModel by viewModels {
        ArFinanceViewModelFactory((requireActivity().application as ArFinanceApp).repository)
    }

    private lateinit var dayAdapter: CalendarDayAdapter
    private lateinit var txAdapter: TransactionAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCalendarBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        dayAdapter = CalendarDayAdapter { date ->
            viewModel.selectDate(date)
        }
        binding.rvCalendarGrid.apply {
            layoutManager = GridLayoutManager(requireContext(), 7)
            adapter = dayAdapter
        }

        txAdapter = TransactionAdapter(
            onItemClick = { item ->
                (activity as? MainActivity)?.openTransactionForm(editTransactionId = item.id)
            }
        )
        binding.rvCalendarTransactions.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = txAdapter
        }

        binding.btnCalPrevMonth.setOnClickListener { viewModel.previousMonth() }
        binding.btnCalNextMonth.setOnClickListener { viewModel.nextMonth() }

        binding.chipCalAll.setOnClickListener { viewModel.setTypeFilter(null) }
        binding.chipCalIncome.setOnClickListener { viewModel.setTypeFilter(TransactionType.INCOME) }
        binding.chipCalExpense.setOnClickListener { viewModel.setTypeFilter(TransactionType.EXPENSE) }
        binding.chipCalTransfer.setOnClickListener { viewModel.setTypeFilter(TransactionType.TRANSFER) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    binding.tvCalMonthTitle.text = state.monthTitle
                    dayAdapter.submitList(state.dayCells)

                    val dateLabel = DateRangeHelper.formatDate(DateRangeHelper.startOfDayMillis(state.selectedDate))
                    binding.tvSelectedDateTitle.text = "Transaksi: $dateLabel"
                    binding.tvCalDayIncome.text = "Masuk: ${CurrencyFormatter.formatRupiah(state.selectedDayIncome)}"
                    binding.tvCalDayExpense.text = "Keluar: ${CurrencyFormatter.formatRupiah(state.selectedDayExpense)}"

                    txAdapter.submitList(state.selectedDayTransactions)
                    binding.tvCalEmpty.visibility = if (state.selectedDayTransactions.isEmpty()) View.VISIBLE else View.GONE
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
