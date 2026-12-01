package zip.arcanum.calculator.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class CalculatorEngineTest {

    private val engine = CalculatorEngine()

    private fun press(vararg keys: String): CalculatorState =
        keys.fold(CalculatorState()) { s, k -> engine.processInput(s, k) }

    @Test
    fun leadingZerosAreKeptForThePin() {
        // The zeros show as typed, and the PIN is what was pressed (#207).
        val s = press("0", "5", "4", "2", "1", "5")
        assertEquals("054215", s.display)
        assertEquals("054215", s.typed)
        assertEquals("0042", press("0", "0", "4", "2").display)
        assertEquals("0042", press("0", "0", "4", "2").typed)
        assertEquals("0000", press("0", "0", "0", "0").typed)
    }

    @Test
    fun aLongPinIsKeptWhole() {
        assertEquals("123456789012", press(*"123456789012".map { it.toString() }.toTypedArray()).typed)
    }

    @Test
    fun backspaceTakesBackTheLastDigit() {
        assertEquals("05", press("0", "5", "7", "⌫").typed)
        assertEquals("0", press("0", "0", "⌫").typed)
        assertEquals("", press("⌫").typed)
    }

    @Test
    fun clearForgetsWhatWasTyped() {
        assertEquals("", press("0", "5", "AC").typed)
        assertEquals("12", press("0", "5", "AC", "1", "2").typed)
    }

    @Test
    fun onlyDigitKeysCount() {
        // The comma workaround people found still works, and operators add nothing.
        assertEquals("054215", press(".", "0", "5", "4", "2", "1", "5").typed)
        assertEquals("1234", press("1", "2", "+", "3", "4").typed)
        assertEquals("12", press("1", "2", "%", "+/-").typed)
    }

    @Test
    fun theStartingZeroIsOnlyAStandIn() {
        assertEquals("5", press("5").display)
        assertEquals("0", press("0").display)
        assertEquals("5", press("0", "⌫", "5").display)        // erased back to the stand-in
        assertEquals("04", press("3", "+", "0", "4").display)    // a new number after an operator
        assertEquals("5", press("3", "+", "5").display)
        assertEquals("7", press("3", "+", "0", "4", "=").display) // 3 + 04
        assertEquals("43", press("0", "0", "4", "2", "+", "1", "=").display)
        assertEquals("5", press("0", "%", "5").display)         // a computed 0 is a stand-in too
    }

    @Test
    fun arithmeticIsUnchanged() {
        assertEquals("7", press("3", "+", "4", "=").display)
        assertEquals("8", press("0", "2", "×", "4", "=").display)
        assertEquals("0.5", press(".", "5").display)
    }
}
