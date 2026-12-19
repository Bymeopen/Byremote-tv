package id.byremote.tv.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import id.byremote.tv.R
import id.byremote.tv.controller.DisabledReason

fun reasonRes(reason: DisabledReason): Int = when (reason) {
    DisabledReason.NOT_CONNECTED -> R.string.reason_not_connected
    DisabledReason.NEEDS_WIFI -> R.string.reason_needs_wifi
    DisabledReason.NEEDS_BLUETOOTH -> R.string.reason_needs_bluetooth
    DisabledReason.TEXT_NOT_ON_IR -> R.string.reason_text_not_on_ir
    DisabledReason.POWER_ON_UNAVAILABLE -> R.string.reason_power_on_unavailable
    DisabledReason.IR_CODE_MISSING -> R.string.reason_ir_code_missing
    DisabledReason.KEY_UNAVAILABLE -> R.string.reason_key_unavailable
}

@Composable
fun reasonText(reason: DisabledReason): String {
    val peer = LocalPeerNeutral.current
    return when {
        peer && reason == DisabledReason.NOT_CONNECTED -> stringResource(R.string.reason_not_connected_peer)
        peer && reason == DisabledReason.POWER_ON_UNAVAILABLE -> stringResource(R.string.reason_power_on_unavailable_peer)
        else -> stringResource(reasonRes(reason))
    }
}
