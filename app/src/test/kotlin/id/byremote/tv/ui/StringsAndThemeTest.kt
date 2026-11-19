package id.byremote.tv.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import id.byremote.tv.controller.ui.Palette
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.controller.ui.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StringsTest {
    private fun parse(path: String): Map<String, String> {
        val text = File(path).readText()
        return Regex("""<string name="([a-z0-9_]+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).findAll(text).associate { it.groupValues[1] to it.groupValues[2] }
    }
    private val id = parse("src/main/res/values/strings.xml")
    private val en = parse("src/main/res/values-en/strings.xml")

    @Test fun indonesianAndEnglishHaveTheSameKeys() {
        assertTrue(id.size >= 200, "terlalu sedikit string: ${id.size}")
        assertEquals(id.keys, en.keys)
    }

    @Test fun placeholdersMatchBetweenLanguages() {
        val re = Regex("""%\d\$[sd]""")
        for (k in id.keys) assertEquals(re.findAll(id.getValue(k)).map { it.value }.sorted().toList(), re.findAll(en.getValue(k)).map { it.value }.sorted().toList(), k)
    }

    // Keputusan pemilik (ADR 0006): teks UI tanpa kata ganti.
    @Test fun indonesianTextHasNoPronouns() {
        val pronoun = Regex("""\b(anda|kamu|saya|aku|engkau)\b|-(mu|ku)\b""", RegexOption.IGNORE_CASE)
        for ((k, v) in id) assertFalse(pronoun.containsMatchIn(v.replace(Regex("""%\d\$[sd]"""), "")), "kata ganti pada '$k': $v")
    }

    @Test fun noEmptyStrings() { for ((k, v) in id + en) assertTrue(v.isNotBlank(), k) }

    // Pesan galat wajib PRD §10 dipakai apa adanya.
    @Test fun mandatoryErrorTextsAreVerbatim() {
        assertEquals("Profil HID tidak tersedia di HP ini.", id.getValue("err_hid_profile"))
        assertEquals("Aplikasi lain sedang memakai fitur Bluetooth HID. Tutup aplikasi remote Bluetooth lain lalu coba lagi.", id.getValue("err_hid_conflict"))
        assertEquals("Ponsel dan TV berada di jaringan berbeda (%1\$s vs %2\$s). Sambungkan ponsel ke Wi-Fi yang sama dengan TV.", id.getValue("err_subnet_different"))
        assertEquals("TV ini tidak menyediakan layanan remote jaringan; gunakan IR.", id.getValue("disc_probe_adb"))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class ThemeTest {
    @get:Rule val rule = createComposeRule()

    @Composable private fun Capture(onScheme: (androidx.compose.material3.ColorScheme) -> Unit) { onScheme(MaterialTheme.colorScheme) }

    private fun schemeFor(mode: ThemeMode): androidx.compose.material3.ColorScheme {
        var got: androidx.compose.material3.ColorScheme? = null
        rule.setContent { Themed(Settings(theme = mode)) { Capture { got = it } } }
        rule.waitForIdle()
        return checkNotNull(got)
    }

    @Test fun lightAndDarkUseThePaletteAndNoMaterialPurple() {
        val light = schemeFor(ThemeMode.LIGHT)
        assertEquals(Color(Palette.LIGHT.primary), light.primary)
        assertEquals(Color(Palette.LIGHT.background), light.background)
        // Peran yang tidak diisi akan jatuh ke ungu bawaan Material (0xFF6650A4); semua peran utama harus berasal dari palet kita.
        val purple = setOf(Color(0xFF6650A4), Color(0xFF625B71), Color(0xFF7D5260), Color(0xFFEADDFF), Color(0xFFD0BCFF))
        for (c in listOf(light.primary, light.secondary, light.tertiary, light.primaryContainer, light.secondaryContainer, light.tertiaryContainer, light.surfaceTint, light.inversePrimary, light.surfaceVariant, light.outlineVariant)) assertFalse(c in purple)
    }

    // Regresi: sakelar "Kontras tinggi" tersimpan tetapi tidak mengubah apa pun.
    @Test fun highContrastSwitchSelectsTheHighContrastPalette() {
        var light: androidx.compose.material3.ColorScheme? = null
        rule.setContent { Themed(Settings(theme = ThemeMode.LIGHT, highContrast = true)) { Capture { light = it } } }
        rule.waitForIdle()
        assertEquals(Color(id.byremote.tv.controller.ui.PaletteHc.LIGHT.onBackground), light!!.onBackground)
        assertEquals(Color(id.byremote.tv.controller.ui.PaletteHc.LIGHT.outline), light!!.outline)
        assertFalse(Color(Palette.LIGHT.outline) == light!!.outline)
    }

    @Test fun highContrastDarkUsesPureBlackBackground() {
        var dark: androidx.compose.material3.ColorScheme? = null
        rule.setContent { Themed(Settings(theme = ThemeMode.DARK, highContrast = true)) { Capture { dark = it } } }
        rule.waitForIdle()
        assertEquals(Color(id.byremote.tv.controller.ui.PaletteHc.DARK.background), dark!!.background)
        assertEquals(Color(0xFF000000), dark!!.background)
    }

    @Test fun darkThemeUsesTheDarkPalette() {
        val dark = schemeFor(ThemeMode.DARK)
        assertEquals(Color(Palette.DARK.primary), dark.primary)
        assertEquals(Color(Palette.DARK.surface), dark.surface)
        assertEquals(Color(Palette.DARK.error), dark.error)
    }
}
