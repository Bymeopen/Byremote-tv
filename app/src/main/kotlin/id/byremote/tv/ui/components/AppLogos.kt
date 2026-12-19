package id.byremote.tv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Nama paket yang dicoba (urut) untuk mengambil ikon asli dari aplikasi yang TERPASANG di HP ini; tanpa menyalin artwork ke dalam aplikasi. */
val AppLogoKind.packages: List<String> get() = when (this) {
    AppLogoKind.YOUTUBE -> listOf("com.google.android.youtube")
    AppLogoKind.NETFLIX -> listOf("com.netflix.mediaclient")
    AppLogoKind.PRIME_VIDEO -> listOf("com.amazon.avod.thirdpartyclient")
    AppLogoKind.DISNEY -> listOf("com.disney.disneyplus", "in.startv.hotstar", "in.startv.hotstar.dplus")
    AppLogoKind.VIDIO -> listOf("com.vidio.android")
    AppLogoKind.SPOTIFY -> listOf("com.spotify.music")
    AppLogoKind.PLAY_STORE -> listOf("com.android.vending")
}

private fun installedIcon(context: android.content.Context, kind: AppLogoKind): androidx.compose.ui.graphics.ImageBitmap? {
    for (pkg in kind.packages) {
        val d = try { context.packageManager.getApplicationIcon(pkg) } catch (_: Exception) { continue }
        return try {
            val px = 96
            val bmp = android.graphics.Bitmap.createBitmap(px, px, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            d.setBounds(0, 0, px, px); d.draw(c)
            bmp.asImageBitmap()
        } catch (_: Exception) { null }
    }
    return null
}

/** Logo: ikon asli aplikasi bila terpasang di HP (dibaca saat berjalan), jika tidak tanda sederhana gambar sendiri. */
@Composable
fun AppLogo(kind: AppLogoKind, size: Dp = 24.dp, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val icon = androidx.compose.runtime.remember(kind) { installedIcon(context, kind) }
    if (icon != null) androidx.compose.foundation.Image(icon, contentDescription = null, modifier = modifier.size(size).clip(androidx.compose.foundation.shape.RoundedCornerShape(size * 0.22f)))
    else AppLogoDrawn(kind, size, modifier)
}

enum class AppLogoKind { YOUTUBE, NETFLIX, PRIME_VIDEO, DISNEY, VIDIO, SPOTIFY, PLAY_STORE }

/** Mengenali aplikasi dari nama atau tautan pintasan (pintasan dapat disunting pengguna); null = tanpa logo. */
fun appLogoKind(name: String, link: String): AppLogoKind? {
    val n = name.lowercase(); val l = link.lowercase()
    return when {
        "youtube" in n || "youtube" in l -> AppLogoKind.YOUTUBE
        "netflix" in n || "netflix" in l || l.startsWith("nflx") -> AppLogoKind.NETFLIX
        "prime" in n || "primevideo" in l -> AppLogoKind.PRIME_VIDEO
        "disney" in n || "hotstar" in n || "disneyplus" in l -> AppLogoKind.DISNEY
        "vidio" in n || "vidio.com" in l -> AppLogoKind.VIDIO
        "spotify" in n || l.startsWith("spotify") -> AppLogoKind.SPOTIFY
        "play store" in n || "play.google" in l || "market://" in l -> AppLogoKind.PLAY_STORE
        else -> null
    }
}

/**
 * Cadangan bila aplikasi tidak terpasang: tanda sederhana tiap aplikasi, digambar sendiri (bukan berkas gambar resmi): bentuk dan warna khas supaya mudah dikenali di tombol kecil.
 * Nama dan logo asli adalah merek dagang pemiliknya; ini hanya penanda pintasan.
 */
@Composable
private fun AppLogoDrawn(kind: AppLogoKind, size: Dp, modifier: Modifier) {
    Canvas(modifier.size(size)) {
        when (kind) {
            AppLogoKind.YOUTUBE -> { rounded(Color(0xFFFF0000), 0.28f, heightFraction = 0.72f); triangle(Color.White, 0.42f, 0.34f, 0.42f, 0.66f, 0.70f, 0.50f) }
            AppLogoKind.NETFLIX -> {
                val w = this.size.width; val h = this.size.height
                drawRect(Color(0xFFB20710), Offset(w * 0.28f, h * 0.10f), Size(w * 0.14f, h * 0.80f))
                drawRect(Color(0xFFB20710), Offset(w * 0.58f, h * 0.10f), Size(w * 0.14f, h * 0.80f))
                drawPath(Path().apply { moveTo(w * 0.28f, h * 0.10f); lineTo(w * 0.42f, h * 0.10f); lineTo(w * 0.72f, h * 0.90f); lineTo(w * 0.58f, h * 0.90f); close() }, Color(0xFFE50914))
            }
            AppLogoKind.PRIME_VIDEO -> {
                rounded(Color(0xFF00A8E1), 0.22f)
                triangle(Color.White, 0.38f, 0.28f, 0.38f, 0.62f, 0.68f, 0.45f)
                drawArc(Color.White, 20f, 140f, false, Offset(this.size.width * 0.22f, this.size.height * 0.52f), Size(this.size.width * 0.56f, this.size.height * 0.30f), style = Stroke(this.size.width * 0.07f))
            }
            AppLogoKind.DISNEY -> {
                rounded(Color(0xFF0E6B7C), 0.22f)
                val w = this.size.width; val h = this.size.height
                drawArc(Color.White, -90f, 180f, false, Offset(w * 0.18f, h * 0.28f), Size(w * 0.34f, h * 0.44f), style = Stroke(w * 0.08f))
                drawLine(Color.White, Offset(w * 0.22f, h * 0.28f), Offset(w * 0.22f, h * 0.72f), strokeWidth = w * 0.08f)
                drawLine(Color.White, Offset(w * 0.64f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), strokeWidth = w * 0.07f)
                drawLine(Color.White, Offset(w * 0.74f, h * 0.40f), Offset(w * 0.74f, h * 0.60f), strokeWidth = w * 0.07f)
            }
            AppLogoKind.VIDIO -> {
                rounded(Color(0xFFE4002B), 0.22f)
                val w = this.size.width; val h = this.size.height
                drawPath(Path().apply { moveTo(w * 0.22f, h * 0.30f); lineTo(w * 0.40f, h * 0.30f); lineTo(w * 0.50f, h * 0.58f); lineTo(w * 0.60f, h * 0.30f); lineTo(w * 0.78f, h * 0.30f); lineTo(w * 0.50f, h * 0.78f); close() }, Color.White)
            }
            AppLogoKind.SPOTIFY -> {
                val w = this.size.width; val h = this.size.height
                drawCircle(Color(0xFF1DB954), radius = w / 2f)
                for ((i, r) in listOf(0.30f, 0.24f, 0.18f).withIndex()) {
                    val top = h * (0.30f + i * 0.14f); val half = w * r
                    drawArc(Color.Black, 200f, 140f, false, Offset(w / 2f - half, top), Size(half * 2f, half * 1.1f), style = Stroke(w * (0.085f - i * 0.012f)))
                }
            }
            AppLogoKind.PLAY_STORE -> {
                val w = this.size.width; val h = this.size.height
                val tl = Offset(w * 0.18f, h * 0.10f); val bl = Offset(w * 0.18f, h * 0.90f); val r = Offset(w * 0.88f, h * 0.50f); val c = Offset(w * 0.58f, h * 0.50f)
                fun tri(color: Color, a: Offset, b: Offset, d: Offset) = drawPath(Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(d.x, d.y); close() }, color)
                tri(Color(0xFF00A0FF), tl, bl, Offset(w * 0.48f, h * 0.50f)); tri(Color(0xFF00F076), tl, c, Offset(w * 0.48f, h * 0.50f))
                tri(Color(0xFFFF3A44), bl, c, Offset(w * 0.48f, h * 0.50f)); tri(Color(0xFFFFE000), tl.copy(y = h * 0.10f), r, c); tri(Color(0xFFFFE000), bl, r, c)
            }
        }
    }
}

private fun DrawScope.rounded(color: Color, radiusFraction: Float, heightFraction: Float = 1f) {
    val h = size.height * heightFraction
    drawRoundRect(color, Offset(0f, (size.height - h) / 2f), Size(size.width, h), CornerRadius(size.width * radiusFraction))
}

private fun DrawScope.triangle(color: Color, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
    val w = size.width; val h = size.height
    drawPath(Path().apply { moveTo(w * x1, h * y1); lineTo(w * x2, h * y2); lineTo(w * x3, h * y3); close() }, color)
}

@Composable
fun AppLogoOrNone(name: String, link: String, size: Dp = 24.dp) { appLogoKind(name, link)?.let { AppLogo(it, size) } ?: Box(Modifier.size(0.dp)) }
