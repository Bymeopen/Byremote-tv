package id.byremote.tv.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import id.byremote.tv.controller.ui.Layout
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import id.byremote.tv.R
import id.byremote.tv.controller.ui.Sizes
import id.byremote.tv.controller.ui.Spacing
import id.byremote.tv.ui.components.BackIcon
import id.byremote.tv.ui.components.KeyButton
import androidx.compose.material3.Text

/** Kerangka layar sekunder: bilah judul dengan tombol kembali, isi bergulir, inset edge-to-edge dan IME. */
@Composable
fun ScreenScaffold(title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier, scroll: Boolean = true, actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {}, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Box(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding(), contentAlignment = Alignment.TopCenter) {
    Column(Modifier.widthIn(max = Layout.CONTENT_MAX_DP.dp).fillMaxSize().padding(horizontal = Spacing.L.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = Sizes.TOP_BAR.dp).padding(vertical = Spacing.XS.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            if (onBack != null) KeyButton(null, stringResource(R.string.cd_back), BackIcon, true, onBack, {}, height = Sizes.MIN_TOUCH.dp)
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f).semantics { heading() })
            actions()
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().let { if (scroll) it.verticalScroll(rememberScrollState()) else it }.padding(bottom = Spacing.L.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.S.dp),
        ) { content() }
    }
    }
}
