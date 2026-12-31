package app.airpodsandroid.corelab.core

data class InsetValues(
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
)

/** Merge safe drawing areas and IME so the scrolling viewport is never covered by system UI. */
object WindowInsetPolicy {
    fun contentPadding(safeArea: InsetValues, ime: InsetValues): InsetValues = InsetValues(
        left = maxOf(safeArea.left, ime.left),
        top = maxOf(safeArea.top, ime.top),
        right = maxOf(safeArea.right, ime.right),
        bottom = maxOf(safeArea.bottom, ime.bottom),
    )
}
