package app.airpodsandroid.manager

import app.airpodsandroid.manager.model.FoldSnapshot
import app.airpodsandroid.manager.model.HingeBoundsPx
import app.airpodsandroid.manager.model.LayoutMode
import app.airpodsandroid.manager.model.LayoutOverride
import app.airpodsandroid.manager.model.RealPosture
import app.airpodsandroid.manager.model.classifyFold
import app.airpodsandroid.manager.model.resolveLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PostureLayoutTest {
    private val hinge = HingeBoundsPx(left = 0, top = 1100, right = 1080, bottom = 1160)

    @Test
    fun onlySeparatingHorizontalHalfOpenedFoldIsTabletop() {
        val tabletop = classifyFold(FoldSnapshot(true, true, true, hinge))
        assertEquals(RealPosture.Tabletop(hinge), tabletop)

        assertEquals(RealPosture.Flat, classifyFold(null))
        assertEquals(RealPosture.Flat, classifyFold(FoldSnapshot(false, true, true, hinge)))
        assertEquals(RealPosture.Flat, classifyFold(FoldSnapshot(true, false, true, hinge)))
        assertEquals(RealPosture.Flat, classifyFold(FoldSnapshot(true, true, false, hinge)))
    }

    @Test
    fun automaticLayoutUsesWidthAndRealPosture() {
        val narrow = resolveLayout(LayoutOverride.AUTO, RealPosture.Flat, widthDp = 359)
        assertEquals(LayoutMode.COMPACT, narrow.mode)
        assertFalse(narrow.isManual)
        assertNull(narrow.hinge)

        val wide = resolveLayout(LayoutOverride.AUTO, RealPosture.Flat, widthDp = 720)
        assertEquals(LayoutMode.EXPANDED, wide.mode)
        assertFalse(wide.isManual)

        val folded = resolveLayout(LayoutOverride.AUTO, RealPosture.Tabletop(hinge), widthDp = 400)
        assertEquals(LayoutMode.TABLETOP, folded.mode)
        assertEquals(hinge, folded.hinge)
        assertFalse(folded.isManual)
    }

    @Test
    fun manualLayoutOverridesAreNeverPresentedAsPhysicalPosture() {
        assertTrue(resolveLayout(LayoutOverride.COMPACT, RealPosture.Flat, 1000).isManual)
        val expanded = resolveLayout(LayoutOverride.EXPANDED, RealPosture.Flat, 360)
        assertTrue(expanded.isManual)
        assertEquals(LayoutMode.EXPANDED, expanded.mode)
        val tabletop = resolveLayout(LayoutOverride.TABLETOP, RealPosture.Flat, 360)
        assertTrue(tabletop.isManual)
        assertEquals(LayoutMode.TABLETOP, tabletop.mode)
    }
}
