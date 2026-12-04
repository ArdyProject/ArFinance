package com.ArFinance.go.ui

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.ArFinance.go.ArFinanceApp
import com.ArFinance.go.R
import com.ArFinance.go.databinding.ActivityMainBinding
import com.ArFinance.go.models.TransactionType
import com.ArFinance.go.ui.fragments.BudgetsFragment
import com.ArFinance.go.ui.fragments.CalculatorFragment
import com.ArFinance.go.ui.fragments.CalendarFragment
import com.ArFinance.go.ui.fragments.DashboardFragment
import com.ArFinance.go.ui.fragments.DebtsFragment
import com.ArFinance.go.ui.fragments.MoreFragment
import com.ArFinance.go.ui.fragments.NotificationsFragment
import com.ArFinance.go.ui.fragments.SavingsFragment
import com.ArFinance.go.ui.fragments.SettingsFragment
import com.ArFinance.go.ui.fragments.StatisticsFragment
import com.ArFinance.go.ui.fragments.TransactionFormBottomSheet
import com.ArFinance.go.ui.fragments.TransactionsFragment
import com.ArFinance.go.utils.BiometricLockManager
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var isLocked = false
    private var wasInBackground = false
    private var isAuthenticating = false

    private val appLifecycleObserver = object : DefaultLifecycleObserver {
        override fun onStop(owner: LifecycleOwner) {
            wasInBackground = true
        }

        override fun onStart(owner: LifecycleOwner) {
            if (wasInBackground) {
                wasInBackground = false
                checkAndLockIfEnabled()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ProcessLifecycleOwner.get().lifecycle.addObserver(appLifecycleObserver)

        binding.btnUnlockApp.setOnClickListener {
            triggerBiometricUnlock()
        }

        setupBottomNavigation()

        if (savedInstanceState == null) {
            switchRootTab(DashboardFragment(), R.id.nav_dashboard)
            checkAndLockIfEnabled()
        }
    }

    private fun setupBottomNavigation() {
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            val fragment: Fragment = when (item.itemId) {
                R.id.nav_dashboard -> DashboardFragment()
                R.id.nav_transactions -> TransactionsFragment()
                R.id.nav_savings -> SavingsFragment()
                R.id.nav_calendar -> CalendarFragment()
                R.id.nav_more -> MoreFragment()
                else -> return@setOnItemSelectedListener false
            }
            supportFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit()
            true
        }
    }

    fun switchRootTab(fragment: Fragment, menuItemId: Int) {
        if (binding.bottomNavigation.selectedItemId != menuItemId) {
            binding.bottomNavigation.selectedItemId = menuItemId
        } else {
            supportFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit()
        }
    }

    fun navigateToSubScreen(screen: String) {
        val fragment: Fragment = when (screen) {
            "statistics" -> StatisticsFragment()
            "budgets" -> BudgetsFragment()
            "debts" -> DebtsFragment()
            "notifications" -> NotificationsFragment()
            "calculator" -> CalculatorFragment()
            "settings" -> SettingsFragment()
            else -> return
        }
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .addToBackStack(screen)
            .commit()
    }

    fun openTransactionForm(
        prefillAmount: Long? = null,
        prefillNote: String? = null,
        prefillType: TransactionType = TransactionType.EXPENSE,
        editTransactionId: Long? = null
    ) {
        val sheet = TransactionFormBottomSheet.newInstance(
            prefillAmount = prefillAmount,
            prefillNote = prefillNote,
            prefillType = prefillType,
            editTransactionId = editTransactionId
        )
        sheet.show(supportFragmentManager, "TransactionFormBottomSheet")
    }

    private fun checkAndLockIfEnabled() {
        val app = application as ArFinanceApp
        lifecycleScope.launch {
            val settings = app.repository.getOrCreateSettings()
            if (settings.appLockEnabled) {
                val availability = BiometricLockManager.checkAvailability(this@MainActivity)
                if (availability is BiometricLockManager.Availability.Available) {
                    showLockOverlay()
                    triggerBiometricUnlock()
                } else {
                    // Device has no screen lock anymore; avoid permanently locking out user
                    app.repository.updateSettings(settings.copy(appLockEnabled = false))
                    hideLockOverlay()
                }
            } else {
                hideLockOverlay()
            }
        }
    }

    private fun showLockOverlay() {
        isLocked = true
        binding.lockOverlay.visibility = View.VISIBLE
        binding.tvLockStatus.text = "Gunakan biometrik atau kunci layar perangkat untuk membuka data keuangan Anda."
    }

    private fun hideLockOverlay() {
        isLocked = false
        binding.lockOverlay.visibility = View.GONE
    }

    private fun triggerBiometricUnlock() {
        if (!isLocked || isAuthenticating) return
        isAuthenticating = true
        BiometricLockManager.authenticate(
            activity = this,
            onSuccess = {
                isAuthenticating = false
                hideLockOverlay()
            },
            onError = { errMsg ->
                isAuthenticating = false
                binding.tvLockStatus.text = errMsg
            }
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        ProcessLifecycleOwner.get().lifecycle.removeObserver(appLifecycleObserver)
    }
}
