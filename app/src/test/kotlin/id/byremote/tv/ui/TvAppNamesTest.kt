package id.byremote.tv.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TvAppNamesTest {
    @Test fun knownPackagesGetFriendlyNames() {
        assertEquals("YouTube", TvAppNames.friendly("com.google.android.youtube.tv"))
        assertEquals("Google Play Store", TvAppNames.friendly("com.android.vending"))
        assertEquals("Beranda", TvAppNames.friendly("com.google.android.tvlauncher"))
    }
    @Test fun unknownOrNullPackagesAreNull() { assertNull(TvAppNames.friendly("com.contoh.tak.dikenal")); assertNull(TvAppNames.friendly(null)) }
}
