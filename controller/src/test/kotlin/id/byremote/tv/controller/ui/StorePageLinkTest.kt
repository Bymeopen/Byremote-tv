package id.byremote.tv.controller.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StorePageLinkTest {
    private val play = "https://play.google.com/store/apps/details?id="

    @Test fun namaPaketMenjadiHalamanPlayStore() {
        assertEquals(play + "com.netflix.ninja", AppShortcuts.normalizeLink("  com.netflix.ninja "))
        assertEquals(play + "id.co.contoh_tv.app2", AppShortcuts.normalizeLink("id.co.contoh_tv.app2"))
    }

    @Test fun alamatDanSkemaTidakDiubah() {
        for (l in listOf("netflix.com", "www.vidio.com", "vidio.co.id", "com.netflix", "netflix://", "https://app.primevideo.com", "com.a b.c", "com.x.y;rm"))
            assertEquals(l, AppShortcuts.normalizeLink(l), l)
    }

    @Test fun simpanMemakaiTautanHasilKonversiDanValid() {
        val (list, error) = AppShortcuts.upsert(emptyList(), null, "Netflix", "com.netflix.ninja")
        assertEquals(null, error)
        assertEquals(play + "com.netflix.ninja", list.single().link)
        assertTrue(AppShortcuts.isStorePage(list.single().link))
        assertFalse(AppShortcuts.isStorePage("https://play.google.com/store/apps"))
    }
}
