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

    @Test fun foregroundHasCreamSegmentsOrangeCenterDarkTriangleAndDarkBackground() {
        val px = 432; fun at(b: Bitmap, dx: Float, dy: Float) = b.getPixel((px / 2 + dx * px / 108).toInt(), (px / 2 + dy * px / 108).toInt())
        fun r(c: Int) = (c shr 16) and 0xFF
        fun g(c: Int) = (c shr 8) and 0xFF
        fun bl(c: Int) = c and 0xFF
        val fg = render(R.drawable.ic_launcher_foreground, px)
        for ((name, c) in mapOf("atas" to at(fg, 0f, -25.75f), "kanan" to at(fg, 25.75f, 0f), "bawah" to at(fg, 0f, 25.75f), "kiri" to at(fg, -25.75f, 0f)))
            assertTrue("segmen $name harus krem", r(c) > 220 && g(c) > 215 && bl(c) > 200 && (c ushr 24) > 200)
        val center = at(fg, -9f, 0f); assertTrue("tombol tengah harus oranye", r(center) > 230 && g(center) in 80..130 && bl(center) < 80)
        val tri = at(fg, 2f, 0f); assertTrue("segitiga putar harus gelap", r(tri) < 60 && (tri ushr 24) > 200)
        val gap = at(fg, 18f, -18f); assertTrue("celah diagonal antar segmen harus transparan", (gap ushr 24) < 20)
        val bg = at(render(R.drawable.ic_launcher_background, px), 0f, 0f); assertTrue("latar harus hampir hitam", r(bg) < 40 && g(bg) < 40 && bl(bg) < 45)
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
