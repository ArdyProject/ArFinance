package com.ArFinance.go.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.ArFinance.go.databinding.FragmentCalculatorBinding
import com.ArFinance.go.domain.CalculatorEngine
import com.ArFinance.go.ui.MainActivity
import com.ArFinance.go.utils.CurrencyFormatter

class CalculatorFragment : Fragment() {

    private var _binding: FragmentCalculatorBinding? = null
    private val binding get() = _binding!!

    private var expression = ""
    private var lastValidRupiah: Long = 0L

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCalculatorBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBackCalc.setOnClickListener { parentFragmentManager.popBackStack() }

        val appendDigit: (String) -> Unit = { s ->
            expression += s
            updateDisplay(isEqualsPressed = false)
        }

        val appendOperator: (String) -> Unit = { op ->
            if (expression.isNotEmpty()) {
                val last = expression.last()
                if (last in charArrayOf('+', '-', '×', '÷')) {
                    expression = expression.dropLast(1) + op
                } else {
                    expression += op
                }
            } else if (op == "-") {
                expression = "-"
            }
            updateDisplay(isEqualsPressed = false)
        }

        binding.btnCalc0.setOnClickListener { appendDigit("0") }
        binding.btnCalc000.setOnClickListener { appendDigit("000") }
        binding.btnCalc1.setOnClickListener { appendDigit("1") }
        binding.btnCalc2.setOnClickListener { appendDigit("2") }
        binding.btnCalc3.setOnClickListener { appendDigit("3") }
        binding.btnCalc4.setOnClickListener { appendDigit("4") }
        binding.btnCalc5.setOnClickListener { appendDigit("5") }
        binding.btnCalc6.setOnClickListener { appendDigit("6") }
        binding.btnCalc7.setOnClickListener { appendDigit("7") }
        binding.btnCalc8.setOnClickListener { appendDigit("8") }
        binding.btnCalc9.setOnClickListener { appendDigit("9") }

        binding.btnCalcDot.setOnClickListener {
            val lastPart = expression.split('+', '-', '×', '÷').lastOrNull().orEmpty()
            if (!lastPart.contains('.')) {
                expression += if (lastPart.isEmpty()) "0." else "."
                updateDisplay(isEqualsPressed = false)
            }
        }

        binding.btnCalcPercent.setOnClickListener {
            if (expression.isNotEmpty() && expression.last().isDigit()) {
                expression += "%"
                updateDisplay(isEqualsPressed = false)
            }
        }

        binding.btnCalcAdd.setOnClickListener { appendOperator("+") }
        binding.btnCalcSub.setOnClickListener { appendOperator("-") }
        binding.btnCalcMul.setOnClickListener { appendOperator("×") }
        binding.btnCalcDiv.setOnClickListener { appendOperator("÷") }

        binding.btnCalcAC.setOnClickListener {
            expression = ""
            lastValidRupiah = 0L
            updateDisplay(isEqualsPressed = false)
        }

        binding.btnCalcBack.setOnClickListener {
            if (expression.isNotEmpty()) {
                expression = expression.dropLast(1)
                updateDisplay(isEqualsPressed = false)
            }
        }

        binding.btnCalcEq.setOnClickListener {
            updateDisplay(isEqualsPressed = true)
        }

        binding.btnCalcUseResult.setOnClickListener {
            updateDisplay(isEqualsPressed = true)
            if (lastValidRupiah > 0L) {
                (activity as? MainActivity)?.openTransactionForm(prefillAmount = lastValidRupiah)
            } else {
                binding.tvCalcError.visibility = View.VISIBLE
                binding.tvCalcError.text = "Hasil harus lebih besar dari Rp 0 untuk digunakan"
            }
        }

        updateDisplay(isEqualsPressed = false)
    }

    private fun updateDisplay(isEqualsPressed: Boolean) {
        binding.tvCalcExpression.text = expression.ifEmpty { "0" }
        val eval = CalculatorEngine.evaluate(expression)
        when (eval) {
            is CalculatorEngine.EvalResult.Success -> {
                binding.tvCalcError.visibility = View.GONE
                val positiveRupiah = CalculatorEngine.safePositiveRupiah(eval.value)
                lastValidRupiah = positiveRupiah
                binding.tvCalcResultRupiah.text = CurrencyFormatter.formatRupiah(eval.roundedRupiah)
                if (isEqualsPressed && expression.isNotEmpty()) {
                    expression = CalculatorEngine.formatResultNumber(eval.value)
                    binding.tvCalcExpression.text = expression
                }
            }
            is CalculatorEngine.EvalResult.Error -> {
                if (isEqualsPressed) {
                    binding.tvCalcError.visibility = View.VISIBLE
                    binding.tvCalcError.text = eval.message
                    lastValidRupiah = 0L
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
