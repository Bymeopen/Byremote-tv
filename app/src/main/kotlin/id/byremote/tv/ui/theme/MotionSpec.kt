package id.byremote.tv.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.byremote.tv.controller.ui.Motion
import kotlinx.coroutines.delay

/**
 * Satu-satunya tempat kurva dan spesifikasi gerak untuk Compose. Angka (durasi, jeda stagger, skala tekan) ada di [Motion] (modul controller, teruji JVM);
 * berkas ini menerjemahkannya menjadi easing dan spec animasi. Semua animasi hanya memakai transformasi/alfa/warna (fase gambar), tanpa memicu relayout berulang.
 */
object MotionSpec {
    /** Ease-out (dekselerasi): mulai cepat, berhenti pelan. Untuk elemen MASUK dan perubahan keadaan. Setara cubic-bezier(0, 0, 0, 1) milik Material "standard decelerate". */
    val EaseOut: Easing = CubicBezierEasing(0f, 0f, 0f, 1f)
    /** Ease-in (akselerasi): mulai pelan, berakhir cepat. Untuk elemen KELUAR. Setara cubic-bezier(0.3, 0, 1, 1) milik Material "standard accelerate". */
    val EaseIn: Easing = CubicBezierEasing(0.3f, 0f, 1f, 1f)

    fun <T> enter(durationMs: Int = Motion.MEDIUM_MS): FiniteAnimationSpec<T> = tween(durationMs, easing = EaseOut)
    fun <T> exit(durationMs: Int = Motion.MEDIUM_MS): FiniteAnimationSpec<T> = tween(durationMs, easing = EaseIn)
    /** Kembali ke ukuran normal dengan pegas (sedikit membal). */
    fun <T> pressSpring(): FiniteAnimationSpec<T> = spring(dampingRatio = Motion.PRESS_DAMPING, stiffness = Motion.PRESS_STIFFNESS)

    /** Jeda masuk item ke-[index] (0-based); null = tidak di-stagger (di luar [Motion.STAGGER_MAX_ITEMS] pertama, muncul langsung). */
    fun staggerDelayMs(index: Int): Long? = if (index in 0 until Motion.STAGGER_MAX_ITEMS) index * Motion.STAGGER_MS else null
}

/** true bila pengguna mematikan animasi sistem (Opsi pengembang / Aksesibilitas "Hapus animasi": skala durasi animator 0). Dipasang oleh [ByremoteTheme]. */
val LocalReducedMotion = compositionLocalOf { false }

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try { android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f } catch (_: Exception) { false }
    }
}

/** Skala tombol saat ditekan: [Motion.PRESS_SCALE] lalu kembali ke 1 dengan pegas. Dengan "reduce motion" tidak ada skala. */
@Composable
fun animatedPressScale(pressed: Boolean): State<Float> {
    val reduced = LocalReducedMotion.current
    return androidx.compose.animation.core.animateFloatAsState(if (pressed && !reduced) Motion.PRESS_SCALE else 1f, MotionSpec.pressSpring(), label = "pressScale")
}

/** Menerapkan skala tekan di fase gambar (tanpa rekomposisi atau relayout). */
fun Modifier.pressScale(scale: State<Float>): Modifier = graphicsLayer { scaleX = scale.value; scaleY = scale.value }

/** Masuk berurutan: pudar + naik [STAGGER_RISE_DP] dp dengan ease-out, tertunda 50 ms per item untuk [Motion.STAGGER_MAX_ITEMS] item pertama; selebihnya langsung tampil. */
@Composable
fun Modifier.staggerIn(index: Int): Modifier {
    val reduced = LocalReducedMotion.current
    val delayMs = MotionSpec.staggerDelayMs(index)
    val skip = reduced || delayMs == null
    val progress = remember { Animatable(if (skip) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay(delayMs ?: 0L)
            progress.animateTo(1f, MotionSpec.enter())
        }
    }
    return graphicsLayer { alpha = progress.value; translationY = (1f - progress.value) * STAGGER_RISE_DP.dp.toPx() }
}

private const val STAGGER_RISE_DP = 12

/** Titik asal skala/geser dari elemen pemicu (mis. pegangan panel di tepi bawah), bukan dari tengah layar. */
val OriginBottomCenter = TransformOrigin(0.5f, 1f)
