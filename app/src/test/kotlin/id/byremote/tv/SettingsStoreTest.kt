package id.byremote.tv

import androidx.test.core.app.ApplicationProvider
import id.byremote.tv.controller.ui.AppShortcut
import id.byremote.tv.controller.ui.AppShortcuts
import id.byremote.tv.controller.ui.Settings
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsStoreTest {
    private fun store() = SettingsStore(ApplicationProvider.getApplicationContext())

    @Test fun shortcutsDefaultToTheBuiltInListThenPersistEditsAndCanBeResetOrEmptied() {
        val s = store(); s.resetShortcuts()
        assertEquals(AppShortcuts.DEFAULTS, s.loadShortcuts())
        val mine = listOf(AppShortcut("A", "https://a.id"), AppShortcut("B", "app://b"))
        s.saveShortcuts(mine); assertEquals(mine, store().loadShortcuts()) // instance baru membaca dari penyimpanan
        s.saveShortcuts(emptyList()); assertEquals(emptyList(), store().loadShortcuts()) // dihapus semua ≠ bawaan
        s.resetShortcuts(); assertEquals(AppShortcuts.DEFAULTS, store().loadShortcuts())
    }

    @Test fun hidSubclassAndVoiceModePersistAndAnUnknownStoredSubclassFallsBackToTheDefault() {
        val s = store()
        assertEquals("REMOTE", s.load().btSubclass)
        s.save(Settings(btSubclass = "COMBO", voicePhone = true)); val back = store().load()
        assertEquals("COMBO", back.btSubclass); assertEquals(true, back.voicePhone)
        s.save(Settings(btHostConnect = true)); assertEquals(true, store().load().btHostConnect)
        s.save(Settings(btTransport = "BLE")); assertEquals("BLE", store().load().btTransport)
        s.save(Settings(btTransport = "BOGUS")); assertEquals("CLASSIC", store().load().btTransport)
        s.save(Settings(btSubclass = "BOGUS")); assertEquals("REMOTE", store().load().btSubclass)
    }

    // Build debug: log lengkap bawaan (perintah dan pesan TV terlihat); rilis: mati. Pilihan pengguna yang sudah disimpan menang.
    @Test fun verboseLogDefaultsToTheBuildTypeAndPersists() {
        val s = store(); assertEquals(id.byremote.tv.BuildConfig.DEBUG, s.load().verboseLog)
        s.save(Settings(verboseLog = false)); assertEquals(false, store().load().verboseLog)
        s.save(Settings(verboseLog = true)); assertEquals(true, store().load().verboseLog)
    }

    @Test fun everyThemePersistsAcrossInstances() {
        for (m in id.byremote.tv.controller.ui.ThemeMode.entries) {
            store().save(Settings(theme = m)); assertEquals(m, store().load().theme, "tema $m tidak tersimpan")
        }
    }

    @Test fun unknownStoredThemeFallsBackToDefault() {
        val prefs = ApplicationProvider.getApplicationContext<android.content.Context>().getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
        // Nama tema dari versi lain/masa depan tidak boleh membuat aplikasi gagal: kembali ke bawaan.
        prefs.edit().putString("theme", "TEMA_DARI_MASA_DEPAN").commit()
        assertEquals(Settings().theme, store().load().theme)
    }

    @Test fun micDisclosureIsRemembered() {
        val s = store(); assertEquals(false, s.micDisclosed())
        s.setMicDisclosed(); assertEquals(true, store().micDisclosed())
    }
}
