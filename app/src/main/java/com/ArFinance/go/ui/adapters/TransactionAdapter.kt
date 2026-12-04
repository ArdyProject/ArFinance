package com.ArFinance.go.ui.adapters

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ArFinance.go.R
import com.ArFinance.go.databinding.ItemTransactionBinding
import com.ArFinance.go.domain.DateRangeHelper
import com.ArFinance.go.models.TransactionDisplayItem
import com.ArFinance.go.models.TransactionType
import com.ArFinance.go.utils.CurrencyFormatter

class TransactionAdapter(
    private val onItemClick: (TransactionDisplayItem) -> Unit,
    private val onItemLongClick: (TransactionDisplayItem) -> Unit = {}
) : ListAdapter<TransactionDisplayItem, TransactionAdapter.TxViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TxViewHolder {
        val binding = ItemTransactionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TxViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TxViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class TxViewHolder(private val binding: ItemTransactionBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: TransactionDisplayItem) {
            val ctx = binding.root.context
            binding.tvTxCategory.text = item.categoryName

            val walletInfo = if (item.type == TransactionType.TRANSFER && !item.targetWalletName.isNullOrBlank()) {
                "${item.walletName} → ${item.targetWalletName}"
            } else {
                item.walletName
            }
            binding.tvTxMeta.text = "$walletInfo · ${DateRangeHelper.formatDate(item.dateMillis)} ${item.timeString}"

            if (item.note.isNotBlank()) {
                binding.tvTxNote.visibility = View.VISIBLE
                binding.tvTxNote.text = item.note
            } else {
                binding.tvTxNote.visibility = View.GONE
            }

            val stripColor = runCatching { Color.parseColor(item.categoryColorHex) }
                .getOrDefault(ContextCompat.getColor(ctx, R.color.accent_primary))
            binding.viewCategoryColor.setBackgroundColor(stripColor)

            when (item.type) {
                TransactionType.INCOME,
                TransactionType.SAVINGS_WITHDRAWAL,
                TransactionType.RECEIVABLE_COLLECTION -> {
                    binding.tvTxAmount.text = CurrencyFormatter.formatRupiah(item.amount, showPlusSign = true)
                    binding.tvTxAmount.setTextColor(ContextCompat.getColor(ctx, R.color.semantic_income))
                }
                TransactionType.EXPENSE,
                TransactionType.SAVINGS_DEPOSIT,
                TransactionType.DEBT_PAYMENT -> {
                    binding.tvTxAmount.text = "-${CurrencyFormatter.formatRupiah(item.amount)}"
                    binding.tvTxAmount.setTextColor(ContextCompat.getColor(ctx, R.color.semantic_expense))
                }
                TransactionType.TRANSFER -> {
                    binding.tvTxAmount.text = CurrencyFormatter.formatRupiah(item.amount)
                    binding.tvTxAmount.setTextColor(ContextCompat.getColor(ctx, R.color.semantic_transfer))
                }
            }

            binding.root.setOnClickListener { onItemClick(item) }
            binding.root.setOnLongClickListener {
                onItemLongClick(item)
                true
            }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<TransactionDisplayItem>() {
        override fun areItemsTheSame(oldItem: TransactionDisplayItem, newItem: TransactionDisplayItem): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: TransactionDisplayItem, newItem: TransactionDisplayItem): Boolean =
            oldItem == newItem
    }
}
