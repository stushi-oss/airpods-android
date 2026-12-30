package app.airpodsandroid.manager

import app.airpodsandroid.manager.model.FoldSnapshot
import app.airpodsandroid.manager.model.HingeBoundsPx
import app.airpodsandroid.manager.model.LayoutMode
import app.airpodsandroid.manager.model.PreviewOverride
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
        val narrow = resolveLayout(PreviewOverride.AUTO, RealPosture.Flat, widthDp = 359)
        assertEquals(LayoutMode.COMPACT, narrow.mode)
        assertFalse(narrow.isPreview)
        assertNull(narrow.hinge)

        val wide = resolveLayout(PreviewOverride.AUTO, RealPosture.Flat, widthDp = 720)
        assertEquals(LayoutMode.EXPANDED, wide.mode)
        assertFalse(wide.isPreview)

        val folded = resolveLayout(PreviewOverride.AUTO, RealPosture.Tabletop(hinge), widthDp = 400)
        assertEquals(LayoutMode.TABLETOP, folded.mode)
        assertEquals(hinge, folded.hinge)
        assertFalse(folded.isPreview)
    }

    @Test
    fun replaceablePreviewsAreAlwaysLabelledAsPreviews() {
        assertTrue(resolveLayout(PreviewOverride.COMPACT, RealPosture.Flat, 1000).isPreview)
        val expanded = resolveLayout(PreviewOverride.EXPANDED, RealPosture.Flat, 360)
        assertTrue(expanded.isPreview)
        assertEquals(LayoutMode.EXPANDED, expanded.mode)
        val tabletop = resolveLayout(PreviewOverride.TABLETOP, RealPosture.Flat, 360)
        assertTrue(tabletop.isPreview)
        assertEquals(LayoutMode.TABLETOP, tabletop.mode)
        assertTrue(tabletop.label.contains("非真实转轴"))
    }
}
