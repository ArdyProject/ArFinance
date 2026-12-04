package com.ArFinance.go.ui.adapters

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.ArFinance.go.R
import com.ArFinance.go.databinding.ItemCalendarDayBinding
import com.ArFinance.go.ui.viewmodel.CalendarDayCell
import java.time.LocalDate

class CalendarDayAdapter(
    private val onDateSelected: (LocalDate) -> Unit
) : RecyclerView.Adapter<CalendarDayAdapter.DayViewHolder>() {

    private var cells: List<CalendarDayCell> = emptyList()

    fun submitList(newCells: List<CalendarDayCell>) {
        cells = newCells
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DayViewHolder {
        val binding = ItemCalendarDayBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return DayViewHolder(binding)
    }

    override fun onBindViewHolder(holder: DayViewHolder, position: Int) {
        holder.bind(cells[position])
    }

    override fun getItemCount(): Int = cells.size

    inner class DayViewHolder(private val binding: ItemCalendarDayBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(cell: CalendarDayCell) {
            val ctx = binding.root.context
            if (cell.date == null || cell.dayNumber == null) {
                binding.tvCalDayNum.text = ""
                binding.dotIncome.visibility = View.GONE
                binding.dotExpense.visibility = View.GONE
                binding.cellContainer.background = null
                binding.root.setOnClickListener(null)
                return
            }

            binding.tvCalDayNum.text = cell.dayNumber.toString()
            binding.dotIncome.visibility = if (cell.incomeTotal > 0L) View.VISIBLE else View.GONE
            binding.dotExpense.visibility = if (cell.expenseTotal > 0L) View.VISIBLE else View.GONE

            val bg = GradientDrawable().apply {
                cornerRadius = 16f
                when {
                    cell.isSelected -> {
                        setColor(ContextCompat.getColor(ctx, R.color.accent_soft))
                        setStroke(3, ContextCompat.getColor(ctx, R.color.accent_primary))
                    }
                    cell.isToday -> {
                        setColor(ContextCompat.getColor(ctx, R.color.bg_elevated))
                        setStroke(2, ContextCompat.getColor(ctx, R.color.border_subtle))
                    }
                    else -> {
                        setColor(android.graphics.Color.TRANSPARENT)
                    }
                }
            }
            binding.cellContainer.background = bg
            binding.tvCalDayNum.setTextColor(
                if (cell.isSelected) ContextCompat.getColor(ctx, R.color.accent_primary)
                else ContextCompat.getColor(ctx, R.color.text_primary)
            )
            binding.root.setOnClickListener { onDateSelected(cell.date) }
        }
    }
}
