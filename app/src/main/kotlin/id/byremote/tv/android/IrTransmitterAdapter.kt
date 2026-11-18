package id.byremote.tv.android

import android.content.Context
import android.hardware.ConsumerIrManager
import id.byremote.tv.driver.ir.IrTransmitter

/** Adaptor tipis `ConsumerIrManager` (FR-IR-001). `transmit` memblokir; [id.byremote.tv.driver.ir.IrSender] memanggilnya di luar main thread. */
class IrTransmitterAdapter(context: Context) : IrTransmitter {
    private val manager: ConsumerIrManager? = context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

    override val hasEmitter: Boolean get() = manager?.hasIrEmitter() == true

    override val carrierRangesHz: List<IntRange>
        get() = manager?.carrierFrequencies.orEmpty().map { it.minFrequency..it.maxFrequency }

    override fun transmit(carrierHz: Int, durationsUs: IntArray) {
        checkNotNull(manager) { "ConsumerIrManager tidak tersedia" }.transmit(carrierHz, durationsUs)
    }
}
