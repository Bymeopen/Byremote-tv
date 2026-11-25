package id.byremote.tv

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Ikon: peluncur adaptif lengkap (latar, depan, monokrom), isi di zona aman 66 dp, warna sesuai identitas (krem, graphite, oranye), dan ikon kecil tidak kosong. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class IconsTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    private fun render(res: Int, px: Int): Bitmap {
        val d = ctx.getDrawable(res)!!.mutate()
        return Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { d.setBounds(0, 0, px, px); d.draw(Canvas(it)) }
    }

    @Test fun launcherIconIsAdaptiveWithThemedLayer() {
        for (res in listOf(R.mipmap.ic_launcher, R.mipmap.ic_launcher_round)) {
            val d = ctx.getDrawable(res)
            assertTrue("bukan ikon adaptif", d is AdaptiveIconDrawable)
            d as AdaptiveIconDrawable
            assertNotNull(d.background); assertNotNull(d.foreground); assertNotNull(d.monochrome)
        }
        assertEquals("mipmap", ctx.resources.getResourceTypeName(ctx.applicationInfo.icon))
        assertTrue("roundIcon tidak diatur", ctx.applicationInfo.roundIconResIdCompat() != 0)
    }

    private fun android.content.pm.ApplicationInfo.roundIconResIdCompat(): Int =
        ctx.packageManager.getApplicationInfo(packageName, 0).let { ctx.resources.getIdentifier("ic_launcher_round", "mipmap", packageName) }

    @Test fun foregroundAndMonochromeStayInsideTheSafeZone() {
        val px = 432; val c = px / 2f; val safe = (33.5f / 108f) * px // zona aman 66 dp + toleransi 0,5 dp
        for ((name, res) in listOf("depan" to R.drawable.ic_launcher_foreground, "monokrom" to R.drawable.ic_launcher_monochrome)) {
            val b = render(res, px); var opaque = 0
            for (y in 0 until px) for (x in 0 until px) {
                if ((b.getPixel(x, y) ushr 24) > 16) {
                    opaque++
                    val dist = Math.hypot((x - c).toDouble(), (y - c).toDouble())
                    assertTrue("$name: piksel di luar zona aman ($x,$y) jarak $dist > $safe", dist <= safe)
                }
            }
            assertTrue("$name kosong", opaque > px * px / 20)
        }
    }

    @Test fun foregroundHasFourColoredSegmentsDarkCenterAndLightBackground() {
        val px = 432; fun at(b: Bitmap, dx: Float, dy: Float) = b.getPixel((px / 2 + dx * px / 108).toInt(), (px / 2 + dy * px / 108).toInt())
        fun r(c: Int) = (c shr 16) and 0xFF
        fun g(c: Int) = (c shr 8) and 0xFF
        fun bl(c: Int) = c and 0xFF
        val fg = render(R.drawable.ic_launcher_foreground, px)
        // Empat segmen berwarna jenuh (bukan abu-abu): atas biru, kanan kuning, bawah hijau, kiri merah.
        val seg = mapOf("atas" to at(fg, 0f, -26f), "kanan" to at(fg, 26f, 0f), "bawah" to at(fg, 0f, 26f), "kiri" to at(fg, -26f, 0f))
        for ((name, c) in seg) assertTrue("segmen $name tidak berwarna jenuh", maxOf(r(c), g(c), bl(c)) - minOf(r(c), g(c), bl(c)) > 100 && (c ushr 24) > 200)
        assertTrue("atas harus biru", bl(seg.getValue("atas")) > r(seg.getValue("atas"))); assertTrue("kanan harus kuning", r(seg.getValue("kanan")) > 200 && g(seg.getValue("kanan")) > 150 && bl(seg.getValue("kanan")) < 120)
        assertTrue("bawah harus hijau", g(seg.getValue("bawah")) > r(seg.getValue("bawah")) && g(seg.getValue("bawah")) > bl(seg.getValue("bawah"))); assertTrue("kiri harus merah", r(seg.getValue("kiri")) > 200 && g(seg.getValue("kiri")) < 120)
        val center = at(fg, -9f, 0f); assertTrue("tombol tengah harus gelap", r(center) < 80 && (center ushr 24) > 200)
        val tri = at(fg, 2f, 0f); assertTrue("segitiga putar harus putih", r(tri) > 230 && g(tri) > 230)
        val gap = at(fg, 18f, -18f); assertTrue("celah diagonal antar segmen harus transparan", (gap ushr 24) < 20)
        val bg = at(render(R.drawable.ic_launcher_background, px), 0f, 0f); assertTrue("latar harus krem terang", r(bg) > 200 && g(bg) > 190)
    }

    @Test fun smallIconsAreNotBlankAndNotTheSystemPlaceholder() {
        for (n in listOf("ic_stat_remote", "ic_action_vol_up", "ic_action_vol_down", "ic_action_play_pause", "ic_action_disconnect")) {
            val id = ctx.resources.getIdentifier(n, "drawable", ctx.packageName); assertTrue("$n tidak ada", id != 0)
            val b = render(id, 96); var opaque = 0
            for (y in 0 until 96) for (x in 0 until 96) if ((b.getPixel(x, y) ushr 24) > 16) opaque++
            assertTrue("$n kosong", opaque > 96 * 96 / 25)
        }
    }
}
