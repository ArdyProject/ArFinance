package com.ArFinance.go.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.ArFinance.go.databinding.FragmentMoreBinding
import com.ArFinance.go.ui.MainActivity

class MoreFragment : Fragment() {

    private var _binding: FragmentMoreBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMoreBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val main = activity as? MainActivity ?: return
        binding.cardMenuStatistics.setOnClickListener { main.navigateToSubScreen("statistics") }
        binding.cardMenuBudgets.setOnClickListener { main.navigateToSubScreen("budgets") }
        binding.cardMenuDebts.setOnClickListener { main.navigateToSubScreen("debts") }
        binding.cardMenuNotifications.setOnClickListener { main.navigateToSubScreen("notifications") }
        binding.cardMenuCalculator.setOnClickListener { main.navigateToSubScreen("calculator") }
        binding.cardMenuSettings.setOnClickListener { main.navigateToSubScreen("settings") }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
