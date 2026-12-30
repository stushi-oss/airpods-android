package app.airpodsandroid.probe.core

data class InsetValues(
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
)

/** Pure merge rule for the edge-to-edge probe viewport. */
object WindowInsetPolicy {
    fun contentPadding(safeArea: InsetValues, ime: InsetValues): InsetValues = InsetValues(
        left = maxOf(safeArea.left, ime.left),
        top = maxOf(safeArea.top, ime.top),
        right = maxOf(safeArea.right, ime.right),
        bottom = maxOf(safeArea.bottom, ime.bottom),
    )
}
