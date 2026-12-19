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
fun reasonText(reason: DisabledReason): String =
    if (reason == DisabledReason.NOT_CONNECTED && LocalPeerNeutral.current) stringResource(R.string.reason_not_connected_peer) else stringResource(reasonRes(reason))
