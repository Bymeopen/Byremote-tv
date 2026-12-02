package id.byremote.tv.controller.ui

import id.byremote.tv.controller.ChannelType

enum class TvKind { GOOGLE_TV, BLUETOOTH, SAMSUNG_LG, NON_SMART, UNKNOWN }

enum class CardNote {
    NONE,
    /** Samsung/LG: kontrol Wi-Fi tersedia sebagai percobaan (belum teruji di TV nyata). */
    EXPERIMENTAL,
    /** Ponsel tanpa pemancar IR. */
    NO_IR_EMITTER,
    /** Tidak ada saluran yang bisa dipakai untuk jenis ini di ponsel ini. */
    NO_USABLE_CHANNEL,
}

data class TvKindCard(val kind: TvKind, val channels: List<ChannelType>, val note: CardNote)

enum class OnboardingStep { KIND, DISCOVERY, PAIRING, ROOM_NAME, IR_WIZARD, BLUETOOTH_GUIDE, VENDOR_PAIR, DONE }

/**
 * Pemilih jenis TV dan alur onboarding (FR-ONB-001): ≤3 layar sampai remote pertama pada jalur Google TV.
 * Kartu hanya memuat saluran yang benar-benar dapat dipakai di ponsel ini; alasan lain dinyatakan jujur lewat [CardNote].
 */
object OnboardingModel {
    fun cards(hasIrEmitter: Boolean, hasBluetoothHid: Boolean): List<TvKindCard> {
        fun channels(vararg wanted: ChannelType) = wanted.filter { it != ChannelType.IR || hasIrEmitter }.filter { it != ChannelType.BT_HID || hasBluetoothHid }
        fun card(kind: TvKind, wanted: List<ChannelType>, extra: CardNote = CardNote.NONE): TvKindCard {
            val usable = channels(*wanted.toTypedArray())
            val note = when {
                usable.isEmpty() -> CardNote.NO_USABLE_CHANNEL
                ChannelType.IR in wanted && !hasIrEmitter && extra == CardNote.NONE -> CardNote.NO_IR_EMITTER
                else -> extra
            }
            return TvKindCard(kind, usable, note)
        }
        return listOf(
            card(TvKind.GOOGLE_TV, listOf(ChannelType.REMOTE_V2, ChannelType.BT_HID)),
            // Tepat di bawah kartu Wi-Fi: HP dipasangkan ke TV lewat Bluetooth sebagai perangkat input (remote, keyboard, mouse, gamepad).
            card(TvKind.BLUETOOTH, listOf(ChannelType.BT_HID)),
            card(TvKind.SAMSUNG_LG, listOf(ChannelType.VENDOR_LAN, ChannelType.IR, ChannelType.BT_HID), CardNote.EXPERIMENTAL),
            card(TvKind.NON_SMART, listOf(ChannelType.IR)),
            card(TvKind.UNKNOWN, listOf(ChannelType.REMOTE_V2, ChannelType.IR, ChannelType.BT_HID)),
        )
    }

    /** Langkah berikutnya setelah memilih jenis; saluran pertama pada kartu menentukan jalur. */
    fun nextAfterKind(card: TvKindCard): OnboardingStep = when (card.channels.firstOrNull()) {
        ChannelType.REMOTE_V2 -> OnboardingStep.DISCOVERY
        ChannelType.VENDOR_LAN -> OnboardingStep.VENDOR_PAIR
        ChannelType.IR -> OnboardingStep.IR_WIZARD
        ChannelType.BT_HID -> OnboardingStep.BLUETOOTH_GUIDE
        null -> OnboardingStep.KIND
    }

    /**
     * Jumlah langkah sampai remote pertama untuk indikator "Langkah n dari N" (tanpa layar nama ruangan: nama bawaan dipakai, FR-ONB-001 ≤3).
     * Google TV dan "tidak tahu" melewati penemuan dan kode (3); Samsung/LG dan TV biasa hanya satu langkah setelah memilih jenis (2).
     */
    fun totalSteps(kind: TvKind): Int = when (kind) {
        TvKind.GOOGLE_TV, TvKind.UNKNOWN -> 3
        TvKind.SAMSUNG_LG, TvKind.NON_SMART, TvKind.BLUETOOTH -> 2
    }

    /**
     * Nomor langkah per layar onboarding (UXR-123): "Langkah n dari N" konsisten di Penemuan, Pairing, panduan Bluetooth, dan wizard IR.
     * Jalur 3 langkah (Google TV, tidak tahu): jenis → penemuan → pairing; Bluetooth dan IR yang dibuka dari penemuan adalah langkah 3.
     * Jalur 2 langkah (Samsung/LG, TV biasa): jenis → wizard IR atau panduan Bluetooth.
     */
    fun stepOf(kind: TvKind, screen: OnboardingStep): Pair<Int, Int> {
        val total = totalSteps(kind)
        return when (screen) {
            OnboardingStep.KIND -> 1 to total
            OnboardingStep.DISCOVERY -> 2 to 3
            OnboardingStep.PAIRING -> 3 to 3
            OnboardingStep.IR_WIZARD, OnboardingStep.BLUETOOTH_GUIDE -> total to total
            else -> total to total
        }
    }

    /** Jalur Google TV: KIND → DISCOVERY → PAIRING → remote (nama ruangan bawaan; ROOM_NAME tidak lagi ditampilkan). Jumlah layar sampai remote pertama (FR-ONB-001 ≤3 layar interaktif). */
    fun googleTvPath(): List<OnboardingStep> = listOf(OnboardingStep.KIND, OnboardingStep.DISCOVERY, OnboardingStep.PAIRING, OnboardingStep.DONE)

    const val DEFAULT_ROOM_NAME_KEY = "living_room"
}
