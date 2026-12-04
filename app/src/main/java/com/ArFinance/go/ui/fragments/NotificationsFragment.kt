package com.ArFinance.go.ui.fragments

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.ArFinance.go.ArFinanceApp
import com.ArFinance.go.R
import com.ArFinance.go.databinding.FragmentNotificationsBinding
import com.ArFinance.go.models.TransactionType
import com.ArFinance.go.services.FinancialNotificationListenerService
import com.ArFinance.go.ui.MainActivity
import com.ArFinance.go.ui.adapters.NotificationHistoryAdapter
import com.ArFinance.go.ui.viewmodel.ArFinanceViewModelFactory
import com.ArFinance.go.ui.viewmodel.NotificationsViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class NotificationsFragment : Fragment() {

    private var _binding: FragmentNotificationsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: NotificationsViewModel by viewModels {
        ArFinanceViewModelFactory((requireActivity().application as ArFinanceApp).repository)
    }

    private lateinit var notifAdapter: NotificationHistoryAdapter
    private var currentAllowedPackages: Set<String> = emptySet()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentNotificationsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        notifAdapter = NotificationHistoryAdapter(
            onRecordTransaction = { item ->
                viewModel.markAsRecorded(item.id)
                (activity as? MainActivity)?.openTransactionForm(
                    prefillAmount = item.detectedAmount,
                    prefillNote = "${item.appName}: ${item.content}",
                    prefillType = TransactionType.EXPENSE
                )
            },
            onDelete = { item ->
                viewModel.deleteNotification(item.id)
            }
        )

        binding.rvNotifications.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = notifAdapter
        }

        binding.btnBackNotifications.setOnClickListener { parentFragmentManager.popBackStack() }

        binding.btnOpenNotifAccess.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Izin Akses Notifikasi")
                .setMessage("Aktifkan izin Notification Access untuk ArFinance hanya jika Anda ingin merekam riwayat notifikasi finansial secara lokal sebagai pengingat pencatatan manual.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Buka Pengaturan") { _, _ ->
                    startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
                .show()
        }

        binding.btnSelectAllowedApps.setOnClickListener {
            showAppSelectionDialog()
        }

        binding.etSearchNotifications.doAfterTextChanged { text ->
            viewModel.setSearch(text?.toString().orEmpty())
        }

        binding.btnClearAllNotifications.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Hapus Semua Riwayat")
                .setMessage("Hapus seluruh riwayat notifikasi yang tersimpan secara lokal?")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Hapus Semua") { _, _ -> viewModel.clearAll() }
                .show()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    currentAllowedPackages = state.allowedPackages
                    notifAdapter.submitList(state.items)
                    binding.tvNotifEmpty.visibility = if (state.items.isEmpty()) View.VISIBLE else View.GONE
                    refreshPermissionStatus()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionStatus()
    }

    private fun refreshPermissionStatus() {
        val ctx = requireContext()
        val enabled = FinancialNotificationListenerService.isNotificationAccessEnabled(ctx)
        if (enabled) {
            binding.tvNotifPermissionStatus.text = "Status Izin Akses Notifikasi: Aktif (${currentAllowedPackages.size} aplikasi dipilih)"
            binding.tvNotifPermissionStatus.setTextColor(ContextCompat.getColor(ctx, R.color.semantic_income))
        } else {
            binding.tvNotifPermissionStatus.text = "Status Izin Akses Notifikasi: Belum Aktif"
            binding.tvNotifPermissionStatus.setTextColor(ContextCompat.getColor(ctx, R.color.semantic_warning))
        }
    }

    private fun showAppSelectionDialog() {
        val pm = requireContext().packageManager
        val installed = pm.getInstalledApplications(0)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.packageName != requireContext().packageName }
            .map { appInfo ->
                val label = pm.getApplicationLabel(appInfo).toString()
                label to appInfo.packageName
            }
            .sortedBy { it.first.lowercase() }

        if (installed.isEmpty()) {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Pilih Aplikasi")
                .setMessage("Tidak ditemukan aplikasi pihak ketiga yang terpasang.")
                .setPositiveButton("Tutup", null)
                .show()
            return
        }

        val labels = installed.map { "${it.first}\n(${it.second})" }.toTypedArray()
        val packages = installed.map { it.second }
        val checked = BooleanArray(packages.size) { idx -> packages[idx] in currentAllowedPackages }
        val selected = currentAllowedPackages.toMutableSet()

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Aplikasi yang Diizinkan Dibaca")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                val pkg = packages[which]
                if (isChecked) selected.add(pkg) else selected.remove(pkg)
            }
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                viewModel.updateAllowedPackages(selected)
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
