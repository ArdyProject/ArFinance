package com.ArFinance.go.ui.adapters

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ArFinance.go.R
import com.ArFinance.go.databinding.ItemBudgetBinding
import com.ArFinance.go.models.BudgetProgressItem
import com.ArFinance.go.utils.CurrencyFormatter

class BudgetAdapter(
    private val onItemClick: (BudgetProgressItem) -> Unit
) : ListAdapter<BudgetProgressItem, BudgetAdapter.BudgetViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BudgetViewHolder {
        val binding = ItemBudgetBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return BudgetViewHolder(binding)
    }

    override fun onBindViewHolder(holder: BudgetViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class BudgetViewHolder(private val binding: ItemBudgetBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: BudgetProgressItem) {
            val ctx = binding.root.context
            binding.tvBudgetCategory.text = item.categoryName
            binding.tvBudgetPercent.text = "${item.percentage}%"
            binding.tvBudgetSpentLimit.text = "Terpakai: ${CurrencyFormatter.formatRupiah(item.spentAmount)} dari ${CurrencyFormatter.formatRupiah(item.limitAmount)}"
            binding.tvBudgetRemaining.text = if (item.remainingAmount >= 0L) {
                "Sisa anggaran: ${CurrencyFormatter.formatRupiah(item.remainingAmount)}"
            } else {
                "Melebihi batas: ${CurrencyFormatter.formatRupiah(kotlin.math.abs(item.remainingAmount))}"
            }

            binding.progressBudget.progress = item.percentage.coerceIn(0, 100)

            when {
                item.isExceeded -> {
                    val errColor = ContextCompat.getColor(ctx, R.color.semantic_expense)
                    binding.tvBudgetPercent.setTextColor(errColor)
                    binding.progressBudget.progressTintList = ColorStateList.valueOf(errColor)
                    binding.tvBudgetWarning.visibility = View.VISIBLE
                    binding.tvBudgetWarning.setTextColor(errColor)
                    binding.tvBudgetWarning.text = "Peringatan: Anggaran kategori ini telah terlampaui!"
                }
                item.isWarning -> {
                    val warnColor = ContextCompat.getColor(ctx, R.color.semantic_warning)
                    binding.tvBudgetPercent.setTextColor(warnColor)
                    binding.progressBudget.progressTintList = ColorStateList.valueOf(warnColor)
                    binding.tvBudgetWarning.visibility = View.VISIBLE
                    binding.tvBudgetWarning.setTextColor(warnColor)
                    binding.tvBudgetWarning.text = "Perhatian: Penggunaan anggaran mendekati batas (${item.percentage}%)."
                }
                else -> {
                    val okColor = ContextCompat.getColor(ctx, R.color.accent_primary)
                    binding.tvBudgetPercent.setTextColor(okColor)
                    binding.progressBudget.progressTintList = ColorStateList.valueOf(okColor)
                    binding.tvBudgetWarning.visibility = View.GONE
                }
            }

            binding.root.setOnClickListener { onItemClick(item) }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<BudgetProgressItem>() {
        override fun areItemsTheSame(oldItem: BudgetProgressItem, newItem: BudgetProgressItem): Boolean =
            oldItem.budgetId == newItem.budgetId

        override fun areContentsTheSame(oldItem: BudgetProgressItem, newItem: BudgetProgressItem): Boolean =
            oldItem == newItem
    }
}
