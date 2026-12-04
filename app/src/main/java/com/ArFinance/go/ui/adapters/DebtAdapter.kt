package com.ArFinance.go.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ArFinance.go.R
import com.ArFinance.go.data.database.entity.DebtEntity
import com.ArFinance.go.databinding.ItemDebtBinding
import com.ArFinance.go.domain.DateRangeHelper
import com.ArFinance.go.models.DebtStatus
import com.ArFinance.go.models.DebtType
import com.ArFinance.go.utils.CurrencyFormatter

class DebtAdapter(
    private val onPay: (DebtEntity) -> Unit,
    private val onHistory: (DebtEntity) -> Unit,
    private val onEditOrDelete: (DebtEntity) -> Unit
) : ListAdapter<DebtEntity, DebtAdapter.DebtViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DebtViewHolder {
        val binding = ItemDebtBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return DebtViewHolder(binding)
    }

    override fun onBindViewHolder(holder: DebtViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class DebtViewHolder(private val binding: ItemDebtBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(debt: DebtEntity) {
            val ctx = binding.root.context
            val remaining = (debt.totalAmount - debt.paidAmount).coerceAtLeast(0L)
            binding.tvDebtParty.text = debt.partyName
            binding.tvDebtAmount.text = "Sisa: ${CurrencyFormatter.formatRupiah(remaining)} / Total: ${CurrencyFormatter.formatRupiah(debt.totalAmount)}"
            binding.tvDebtDueDate.text = "Jatuh Tempo: ${DateRangeHelper.formatDate(debt.dueDateMillis)}" +
                if (debt.description.isNotBlank()) " · ${debt.description}" else ""

            when (debt.status) {
                DebtStatus.PAID -> {
                    binding.tvDebtStatus.text = "Lunas"
                    binding.tvDebtStatus.setTextColor(ContextCompat.getColor(ctx, R.color.semantic_income))
                    binding.btnDebtPay.isEnabled = false
                }
                DebtStatus.PARTIAL -> {
                    binding.tvDebtStatus.text = "Sebagian"
                    binding.tvDebtStatus.setTextColor(ContextCompat.getColor(ctx, R.color.semantic_warning))
                    binding.btnDebtPay.isEnabled = true
                }
                DebtStatus.UNPAID -> {
                    binding.tvDebtStatus.text = "Belum Lunas"
                    binding.tvDebtStatus.setTextColor(ContextCompat.getColor(ctx, R.color.semantic_expense))
                    binding.btnDebtPay.isEnabled = true
                }
            }

            binding.btnDebtPay.text = if (debt.type == DebtType.DEBT) "Bayar / Cicil" else "Terima Dana"
            binding.btnDebtPay.setOnClickListener { onPay(debt) }
            binding.btnDebtHistory.setOnClickListener { onHistory(debt) }
            binding.root.setOnClickListener { onEditOrDelete(debt) }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<DebtEntity>() {
        override fun areItemsTheSame(oldItem: DebtEntity, newItem: DebtEntity): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: DebtEntity, newItem: DebtEntity): Boolean =
            oldItem == newItem
    }
}
