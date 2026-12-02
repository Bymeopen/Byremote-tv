package id.byremote.tv.controller.ui

enum class SheetPosition { HIDDEN, PEEK, EXPANDED }

/**
 * Panel keyboard persisten non-modal (FR-KBD-001): tiga posisi; **hanya handle** yang menggeser; mengetuk handle memutar posisi
 * (syarat M3 agar ada alternatif satu-pointer); TalkBack punya tombol Tampilkan/Sembunyikan.
 */
class KeyboardSheetModel(initial: SheetPosition = SheetPosition.PEEK, private val dragThresholdDp: Float = DEFAULT_DRAG_THRESHOLD_DP) {
    var position: SheetPosition = initial
        private set

    /** [deltaDp] negatif = ke atas. Seretan di bawah ambang diabaikan. */
    fun onHandleDragEnd(deltaDp: Float) {
        position = when {
            deltaDp <= -dragThresholdDp -> when (position) { SheetPosition.HIDDEN -> SheetPosition.PEEK; else -> SheetPosition.EXPANDED }
            deltaDp >= dragThresholdDp -> when (position) { SheetPosition.EXPANDED -> SheetPosition.PEEK; else -> SheetPosition.HIDDEN }
            else -> position
        }
    }

    /** Seretan yang dimulai di luar handle (mis. touchpad) tidak menggeser panel. */
    @Suppress("UNUSED_PARAMETER")
    fun onDragOutsideHandle(deltaDp: Float) = Unit

    fun onHandleTap() {
        position = when (position) {
            SheetPosition.HIDDEN -> SheetPosition.PEEK
            SheetPosition.PEEK -> SheetPosition.EXPANDED
            SheetPosition.EXPANDED -> SheetPosition.HIDDEN
        }
    }

    /** TV meminta papan ketik (FR-KBD-003): naik ke Peek bila tersembunyi. */
    fun onImeShowRequest() { if (position == SheetPosition.HIDDEN) position = SheetPosition.PEEK }

    /** TV meminta papan ketik dan papan ketik aplikasi dipakai: panel naik penuh supaya papan ketik terlihat (bukan hanya mengintip). */
    fun onKeyboardRequested() { if (position != SheetPosition.EXPANDED) position = SheetPosition.EXPANDED }

    /** Memilih tab selain papan ketik saat panel hanya mengintip: isinya baru terlihat bila panel dinaikkan, jadi ketukan tab tidak boleh terasa tanpa efek. */
    fun onNonKeyboardTabSelected() { if (position == SheetPosition.PEEK) position = SheetPosition.EXPANDED }

    /** Tombol eksplisit untuk TalkBack: Tampilkan/Sembunyikan. */
    fun onAccessibilityToggle() { position = if (position == SheetPosition.HIDDEN) SheetPosition.PEEK else SheetPosition.HIDDEN }

    companion object { const val DEFAULT_DRAG_THRESHOLD_DP = 48f }
}
