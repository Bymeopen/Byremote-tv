package id.byremote.tv.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.test.core.app.ApplicationProvider
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.ui.theme.ByremoteTheme

/** Ambil string dari resource sebenarnya sehingga tes tidak bergantung pada locale Robolectric. */
fun str(@StringRes id: Int, vararg args: Any): String = ApplicationProvider.getApplicationContext<Context>().getString(id, *args)

@Composable
fun Themed(settings: Settings = Settings(), content: @Composable () -> Unit) = ByremoteTheme(settings, content)
