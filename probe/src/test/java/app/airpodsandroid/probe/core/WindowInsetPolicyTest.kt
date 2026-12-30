package app.airpodsandroid.probe.core

import org.junit.Assert.assertEquals
import org.junit.Test

class WindowInsetPolicyTest {
    @Test
    fun systemBarsAndCutoutReserveEveryEdge() {
        val result = WindowInsetPolicy.contentPadding(
            safeArea = InsetValues(left = 44, top = 132, right = 18, bottom = 72),
            ime = InsetValues(),
        )

        assertEquals(InsetValues(left = 44, top = 132, right = 18, bottom = 72), result)
    }

    @Test
    fun imeExpandsViewportPaddingWithoutShrinkingSystemBarSafeArea() {
        val result = WindowInsetPolicy.contentPadding(
            safeArea = InsetValues(left = 12, top = 132, right = 12, bottom = 72),
            ime = InsetValues(left = 0, top = 0, right = 0, bottom = 820),
        )

        assertEquals(InsetValues(left = 12, top = 132, right = 12, bottom = 820), result)
    }
}
