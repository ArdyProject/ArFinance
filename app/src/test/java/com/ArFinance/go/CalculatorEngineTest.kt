package com.ArFinance.go

import com.ArFinance.go.domain.CalculatorEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorEngineTest {

    @Test
    fun `basic arithmetic operations evaluate accurately`() {
        val add = CalculatorEngine.evaluate("150000+50000")
        assertTrue(add is CalculatorEngine.EvalResult.Success)
        assertEquals(200000L, (add as CalculatorEngine.EvalResult.Success).roundedRupiah)

        val mulSub = CalculatorEngine.evaluate("25000×4-15000")
        assertTrue(mulSub is CalculatorEngine.EvalResult.Success)
        assertEquals(85000L, (mulSub as CalculatorEngine.EvalResult.Success).roundedRupiah)
    }

    @Test
    fun `percentage and decimals calculate properly`() {
        val pct = CalculatorEngine.evaluate("100000×10%")
        assertTrue(pct is CalculatorEngine.EvalResult.Success)
        assertEquals(10000L, (pct as CalculatorEngine.EvalResult.Success).roundedRupiah)

        val dec = CalculatorEngine.evaluate("12.5×1000")
        assertTrue(dec is CalculatorEngine.EvalResult.Success)
        assertEquals(12500L, (dec as CalculatorEngine.EvalResult.Success).roundedRupiah)
    }

    @Test
    fun `division by zero returns error safely`() {
        val divZero = CalculatorEngine.evaluate("50000÷0")
        assertTrue(divZero is CalculatorEngine.EvalResult.Error)
    }

    @Test
    fun `invalid syntax returns error safely`() {
        val invalid = CalculatorEngine.evaluate("500++")
        assertTrue(invalid is CalculatorEngine.EvalResult.Error)
    }
}
