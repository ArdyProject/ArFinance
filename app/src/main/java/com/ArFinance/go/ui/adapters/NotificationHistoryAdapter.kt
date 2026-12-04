package com.ArFinance.go.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ArFinance.go.data.database.entity.NotificationHistoryEntity
import com.ArFinance.go.databinding.ItemNotificationBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NotificationHistoryAdapter(
    private val onRecordTransaction: (NotificationHistoryEntity) -> Unit,
    private val onDelete: (NotificationHistoryEntity) -> Unit
) : ListAdapter<NotificationHistoryEntity, NotificationHistoryAdapter.NotifViewHolder>(DiffCallback) {

    private val timeFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NotifViewHolder {
        val binding = ItemNotificationBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return NotifViewHolder(binding)
    }

    override fun onBindViewHolder(holder: NotifViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class NotifViewHolder(private val binding: ItemNotificationBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: NotificationHistoryEntity) {
            binding.tvNotifAppName.text = if (item.isRecorded) "${item.appName} · Sudah Dicatat" else item.appName
            binding.tvNotifTime.text = timeFormat.format(Date(item.timestamp))
            binding.tvNotifTitle.text = item.title
            binding.tvNotifContent.text = item.content

            binding.btnRecordFromNotif.setOnClickListener { onRecordTransaction(item) }
            binding.btnDeleteNotif.setOnClickListener { onDelete(item) }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<NotificationHistoryEntity>() {
        override fun areItemsTheSame(oldItem: NotificationHistoryEntity, newItem: NotificationHistoryEntity): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: NotificationHistoryEntity, newItem: NotificationHistoryEntity): Boolean =
            oldItem == newItem
    }
}
