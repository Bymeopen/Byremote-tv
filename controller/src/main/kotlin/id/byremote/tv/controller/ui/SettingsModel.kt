package id.byremote.tv.controller.ui

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class ButtonSize { STANDARD, LARGE }
enum class NavMode { DPAD, TOUCHPAD }

/** Pengaturan pengguna (FR-SET-001). Default mengikuti keputusan pemilik (ADR 0006). */
data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val buttonSize: ButtonSize = ButtonSize.STANDARD,
    val defaultNav: NavMode = NavMode.DPAD,
    val haptics: Boolean = true,
    val holdToRepeat: Boolean = true,
    val enterAsOk: Boolean = false,
    /** Volume fisik ponsel → TV hanya saat layar Remote terlihat; MATI default. */
    val physicalVolumeKeys: Boolean = false,
    /** Vol±/Play di notifikasi; MATI default ("Putuskan" selalu ada). */
    val notificationActions: Boolean = false,
    val touchpadSensitivity: Int = 2,
    val swipeThresholdDp: Float = TouchpadGestureModel.DEFAULT_THRESHOLD_DP,
    val highContrast: Boolean = false,
) {
    init { require(touchpadSensitivity in 1..3) { "sensitivitas 1..3" } }

    /** Pengali ukuran tombol; tidak pernah di bawah target sentuh minimum. */
    fun keyHeightDp(): Int = if (buttonSize == ButtonSize.LARGE) Sizes.KEY_HEIGHT + Spacing.L else Sizes.KEY_HEIGHT
}
