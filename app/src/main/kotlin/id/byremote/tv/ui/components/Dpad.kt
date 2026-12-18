package id.byremote.tv.ui.components

import androidx.compose.foundation.Canvas
import id.byremote.tv.controller.ui.Motion
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.background
import androidx.compose.material3.Text
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.ui.Sizes
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import id.byremote.tv.controller.ui.Tactile
import id.byremote.tv.ui.theme.LocalTactile

/** Satu zona D-pad: tombol logis, ikon, label aksesibilitas, dan apakah aktif. */
class DpadZone(val key: RemoteKey, val icon: ImageVector, val description: String, val enabled: Boolean, val label: String? = null)

/**
 * D-pad cincin: ukuran mengikuti ruang tersedia (maks 320 dp); zona dan dekorasi diskalakan agar panah tetap di dalam bezel. Sentuh seluruh cincin dihitung per kuadran, jadi segmen kecil tetap terjangkau. Gambar di Canvas; tiap zona juga punya kotak semantik transparan supaya TalkBack
 * dapat memfokuskannya satu per satu. Tekan-tahan memanggil [onHoldStart]/[onHoldEnd] (ulang oleh pemanggil); tap memanggil [onTap].
 */
@Composable
fun DpadRing(
    up: DpadZone, down: DpadZone, left: DpadZone, right: DpadZone, ok: DpadZone,
    onTap: (RemoteKey) -> Unit, onDisabledTap: (RemoteKey) -> Unit,
    onHoldStart: (RemoteKey) -> Unit, onHoldEnd: () -> Unit,
    modifier: Modifier = Modifier, haptics: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    val t = LocalTactile.current
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        // Ukuran cincin tidak pernah melebihi ruang yang tersedia (saat panel angka/media terbuka ruangnya sempit); zona mengikuti ukuran cincin
        // supaya panah tetap di dalam bezel. Area sentuh tetap seluruh cincin (hit-test sudut), jadi segmen kecil tidak mengurangi keterjangkauan.
        val side: Dp = minOf(maxWidth, maxHeight, MAX_SIDE_DP.dp)
        val okSize = (side.value * 0.38f).dp
        val segment = ((side.value - okSize.value) / 2f).dp
        Box(Modifier.size(side), contentAlignment = Alignment.Center) {
            val ringShadow = if (t.raised) Modifier.shadow(10.dp, CircleShape, clip = false, ambientColor = Color(t.shadow), spotColor = Color(t.shadow)) else Modifier
            Canvas(
                Modifier.size(side).then(ringShadow).testTag("dpad_ring").pointerInput(up, down, left, right) {
                    // Sudut cincin (di luar kotak segmen) juga menekan arah terdekat: dihitung dari sudut sentuh terhadap pusat, kuadran 45°.
                    awaitEachGesture {
                        val down0 = awaitFirstDown()
                        val c = Offset(size.width / 2f, size.height / 2f); val v = down0.position - c
                        if (v.getDistance() > minOf(size.width, size.height) / 2f) return@awaitEachGesture
                        val z = if (kotlin.math.abs(v.x) > kotlin.math.abs(v.y)) (if (v.x > 0) right else left) else (if (v.y > 0) down else up)
                        if (!z.enabled) { if (waitForUpOrCancellation() != null) onDisabledTap(z.key); return@awaitEachGesture }
                        onHoldStart(z.key)
                        val up1 = waitForUpOrCancellation()
                        onHoldEnd()
                        if (up1 != null) { if (haptics) haptic.performHapticFeedback(HapticFeedbackType.Confirm); onTap(z.key) }
                    }
                },
            ) {
                drawClickpadRing(t, okSize.toPx(), (side.value / FULL_SIDE_DP).coerceIn(0.5f, 1f))
            }
            @Composable
            fun zone(z: DpadZone, size: Dp, dx: Dp, dy: Dp, isCenter: Boolean) {
                var pressed by remember { mutableStateOf(false) }
                val press = animatedPress(pressed && z.enabled)
                val glow by animateFloatAsState(if (pressed && z.enabled) 1f else 0f, id.byremote.tv.ui.theme.MotionSpec.enter(Motion.SHORT_MS), label = "dpadGlow")
                val glowColor = Color(t.arrow)
                Box(
                    Modifier
                        .offset(dx, dy)
                        .size(size)
                        .drawBehind { if (glow > 0f && !isCenter) drawCircle(glowColor.copy(alpha = 0.16f * glow), radius = this.size.minDimension * 0.42f) }
                        .let { if (isCenter) it.tactileSurface(CircleShape, t.okTop, t.okBottom, t.okEdge, pressed = { press.value }, flat = !z.enabled) else it }
                        .alpha(if (z.enabled) 1f else DISABLED_ALPHA)
                        .semantics(mergeDescendants = true) {
                            contentDescription = z.description; role = Role.Button
                            onClick(label = z.description) { if (z.enabled) onTap(z.key) else onDisabledTap(z.key); true }
                            if (!z.enabled) disabled()
                        }
                        .pointerInput(z.enabled, z.key) {
                            awaitEachGesture {
                                awaitFirstDown()
                                pressed = true
                                try {
                                    if (!z.enabled) { if (waitForUpOrCancellation() != null) onDisabledTap(z.key); return@awaitEachGesture }
                                    onHoldStart(z.key)
                                    val up = waitForUpOrCancellation()
                                    onHoldEnd()
                                    if (up != null) { if (haptics) haptic.performHapticFeedback(HapticFeedbackType.Confirm); onTap(z.key) }
                                } finally { pressed = false }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val lift = Modifier.graphicsLayer { translationY = TACTILE_DEPTH.toPx() * press.value * (if (isCenter && t.raised) 1f else 0f) }
                    if (z.label != null) Text(z.label, style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace, letterSpacing = 1.sp), color = Color(t.okText), modifier = lift)
                    else Icon(z.icon, null, tint = Color(t.arrow), modifier = Modifier.size(minOf(28f, size.value * 0.6f).dp))
                }
            }
            val reach = (side.value / 2f - segment.value / 2f).dp
            zone(up, segment, 0.dp, -reach, false)
            zone(down, segment, 0.dp, reach, false)
            zone(left, segment, -reach, 0.dp, false)
            zone(right, segment, reach, 0.dp, false)
            zone(ok, okSize, 0.dp, 0.dp, true)
        }
    }
}

/** Cincin klikpad Konsep A: bezel (gradien + bibir), sumur, dan tanda tick. Tick hanya hiasan (bukan target sentuh); skala berfungsi menunggu Fase 2 (UXR-201). */
private fun DrawScope.drawClickpadRing(t: Tactile, okPx: Float, k: Float) {
    val r = size.minDimension / 2f
    val c = center
    val lip = (4 * k).dp.toPx()
    if (t.raised) {
        val bodyR = r - lip / 2f
        drawCircle(Color(t.bezelEdge), bodyR, Offset(c.x, c.y + lip / 2f))
        val bezel = Brush.verticalGradient(listOf(Color(t.bezelTop), Color(t.bezelBottom)), c.y - r, c.y + r)
        drawCircle(bezel, bodyR, Offset(c.x, c.y - lip / 2f))
        clipRect(bottom = c.y - r * 0.35f) { drawCircle(Color(t.highlight), bodyR, Offset(c.x, c.y - lip / 2f), style = Stroke(1.5.dp.toPx())) }
    } else {
        drawCircle(Color(t.bezelTop), r)
        drawCircle(Color(t.bezelEdge), r - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
    }
    val wellR = r - (18 * k).dp.toPx()
    val well = if (t.raised) Brush.verticalGradient(listOf(Color(t.wellTop), Color(t.wellBottom)), c.y - wellR, c.y + wellR) else Brush.verticalGradient(listOf(Color(t.wellTop), Color(t.wellTop)))
    drawCircle(well, wellR, c)
    if (!t.raised) drawCircle(Color(t.bezelEdge), wellR, c, style = Stroke(1.5.dp.toPx()))
    val tick = Color(t.tick)
    val count = if (k < 0.8f) 36 else 60
    for (i in 0 until count) {
        // Garis skala di arah panah (atas/kanan/bawah/kiri) dihilangkan supaya panah tidak bertabrakan dengan garis.
        if (i % (count / 4) == 0) continue
        val major = i % (count / 12) == 0
        val a = Math.toRadians(i * 360.0 / count - 90.0)
        val r0 = wellR - (5 * k).dp.toPx(); val r1 = r0 - ((if (major) 11 else 7) * k).dp.toPx()
        val cs = kotlin.math.cos(a).toFloat(); val sn = kotlin.math.sin(a).toFloat()
        drawLine(tick, Offset(c.x + r0 * cs, c.y + r0 * sn), Offset(c.x + r1 * cs, c.y + r1 * sn), strokeWidth = ((if (major) 2.2f else 1.5f) * k).dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
    }
}

private const val MAX_SIDE_DP = 320
private const val FULL_SIDE_DP = 240f
