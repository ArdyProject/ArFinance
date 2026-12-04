package com.ArFinance.go.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ArFinance.go.data.database.entity.SavingsGoalEntity
import com.ArFinance.go.databinding.ItemSavingsGoalBinding
import com.ArFinance.go.domain.DateRangeHelper
import com.ArFinance.go.utils.CurrencyFormatter

class SavingsGoalAdapter(
    private val onDeposit: (SavingsGoalEntity) -> Unit,
    private val onWithdraw: (SavingsGoalEntity) -> Unit,
    private val onHistory: (SavingsGoalEntity) -> Unit,
    private val onEditOrDelete: (SavingsGoalEntity) -> Unit
) : ListAdapter<SavingsGoalEntity, SavingsGoalAdapter.GoalViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GoalViewHolder {
        val binding = ItemSavingsGoalBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return GoalViewHolder(binding)
    }

    override fun onBindViewHolder(holder: GoalViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class GoalViewHolder(private val binding: ItemSavingsGoalBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(goal: SavingsGoalEntity) {
            val pct = if (goal.targetAmount <= 0L) 0 else ((goal.currentAmount * 100.0) / goal.targetAmount).toInt().coerceIn(0, 100)
            binding.tvGoalName.text = goal.name
            binding.tvGoalPercent.text = "$pct%"
            binding.tvGoalAmounts.text = "${CurrencyFormatter.formatRupiah(goal.currentAmount)} / ${CurrencyFormatter.formatRupiah(goal.targetAmount)}"
            binding.tvGoalDates.text = "Mulai ${DateRangeHelper.formatDate(goal.startDateMillis)} · Target ${DateRangeHelper.formatDate(goal.targetDateMillis)}"
            binding.progressGoal.progress = pct

            binding.btnGoalDeposit.setOnClickListener { onDeposit(goal) }
            binding.btnGoalWithdraw.setOnClickListener { onWithdraw(goal) }
            binding.btnGoalHistory.setOnClickListener { onHistory(goal) }
            binding.root.setOnClickListener { onEditOrDelete(goal) }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<SavingsGoalEntity>() {
        override fun areItemsTheSame(oldItem: SavingsGoalEntity, newItem: SavingsGoalEntity): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: SavingsGoalEntity, newItem: SavingsGoalEntity): Boolean =
            oldItem == newItem
    }
}
