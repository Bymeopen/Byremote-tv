package id.byremote.tv.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.byremote.tv.R
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.ui.Spacing
import id.byremote.tv.ui.components.Hint
import id.byremote.tv.ui.components.SecondaryAction
import id.byremote.tv.ui.components.SectionLabel

/** Panel uji (hanya debug): mengatur TV palsu untuk memeriksa banner, fallback, galat kirim, dan permintaan keyboard tanpa TV. */
@Composable
fun DemoScreen(
    channelsUp: Map<ChannelType, Boolean>, failSends: Boolean,
    onChannel: (ChannelType, Boolean) -> Unit, onFailSends: (Boolean) -> Unit, onImeRequest: () -> Unit, onLog: () -> Unit, onBack: () -> Unit,
) {
    ScreenScaffold(stringResource(R.string.demo_panel), onBack) {
        Hint(stringResource(R.string.demo_hint))
        SectionLabel(stringResource(R.string.demo_channels))
        for (type in ChannelType.entries.filter { it != ChannelType.VENDOR_LAN }) { // mode uji tidak menyimulasikan merek lain
            val label = stringResource(when (type) { ChannelType.REMOTE_V2, ChannelType.VENDOR_LAN -> R.string.chip_wifi; ChannelType.BT_HID -> R.string.chip_bluetooth; ChannelType.IR -> R.string.chip_ir })
            Row(Modifier.fillMaxWidth().padding(vertical = Spacing.XS.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                Switch(channelsUp[type] != false, { onChannel(type, it) })
            }
        }
        SectionLabel(stringResource(R.string.demo_faults))
        Row(Modifier.fillMaxWidth().padding(vertical = Spacing.XS.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.demo_fail_sends), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            Switch(failSends, onFailSends)
        }
        SecondaryAction(stringResource(R.string.demo_ime), onImeRequest, Modifier.fillMaxWidth())
        SecondaryAction(stringResource(R.string.log_title), onLog, Modifier.fillMaxWidth())
    }
}
