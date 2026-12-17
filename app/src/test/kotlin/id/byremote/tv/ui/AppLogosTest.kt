package id.byremote.tv.ui

import id.byremote.tv.controller.ui.AppShortcuts
import id.byremote.tv.ui.components.AppLogoKind
import id.byremote.tv.ui.components.appLogoKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AppLogosTest {
    @Test fun everyDefaultShortcutHasALogo() {
        val kinds = AppShortcuts.DEFAULTS.map { appLogoKind(it.name, it.link) }
        kinds.forEachIndexed { i, k -> assertNotNull("tanpa logo: ${AppShortcuts.DEFAULTS[i].name}", k) }
        assertEquals(AppLogoKind.entries.toSet(), kinds.filterNotNull().toSet()) // ketujuh logo terpakai, tidak ada yang bertukar
    }
    @Test fun recognisesByNameOrByLinkAfterTheUserEdits() {
        assertEquals(AppLogoKind.YOUTUBE, appLogoKind("Video", "https://www.youtube.com/tv"))
        assertEquals(AppLogoKind.NETFLIX, appLogoKind("Film", "nflx://www.netflix.com/browse"))
        assertEquals(AppLogoKind.DISNEY, appLogoKind("Hotstar", "https://x.example"))
        assertEquals(AppLogoKind.PLAY_STORE, appLogoKind("Toko", "market://launch?id=a"))
    }
    @Test fun unknownAppsGetNoLogo() { assertNull(appLogoKind("Radio Saya", "https://radio.example")) }
}
