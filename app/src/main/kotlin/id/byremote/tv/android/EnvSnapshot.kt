package id.byremote.tv.android

import android.app.ActivityManager
import android.app.NotificationManager
import android.app.usage.UsageStatsManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.ConsumerIrManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import java.util.Locale

/**
 * Potret lingkungan perangkat untuk log dan laporan. Sengaja TANPA data pribadi atau pengenal: tanpa SSID/BSSID, tanpa alamat IP
 * (hanya ada/tidaknya IPv4/IPv6 dan panjang prefiks), tanpa nama perangkat Bluetooth, serial, atau ID iklan. Setiap pembacaan dibungkus
 * [safe]: API yang tidak ada/izin dicabut menghasilkan "?" dan tidak pernah melempar. Nama field menghindari kata yang disamarkan DiagLog.
 */
object EnvSnapshot {
    /** Kelompok → (nama → nilai). Nama kelompok dipakai sebagai nama peristiwa log (`sys_env_<kelompok>`, jaringan: `net_env`). */
    fun groups(ctx: Context): Map<String, Map<String, String>> = linkedMapOf(
        "device" to device(),
        "screen" to screen(ctx),
        "power" to power(ctx),
        "features" to features(ctx),
        "radio" to radio(ctx),
        "network" to network(ctx),
    )

    /** Peta datar `kelompok.nama` → nilai untuk laporan. */
    fun flat(ctx: Context): Map<String, String> = buildMap { for ((g, m) in groups(ctx)) for ((k, v) in m) put("$g.$k", v) }

    private inline fun <T> safe(block: () -> T): String = try { block().toString() } catch (_: Exception) { "?" } // SecurityException, NPE vendor, API tak ada

    private fun device() = linkedMapOf(
        "sdk" to Build.VERSION.SDK_INT.toString(), "release" to Build.VERSION.RELEASE, "patch" to Build.VERSION.SECURITY_PATCH,
        "abi" to (Build.SUPPORTED_ABIS.firstOrNull() ?: "?"), "build_display" to Build.DISPLAY, "brand" to Build.BRAND,
        "uptime_ms" to SystemClock.elapsedRealtime().toString(),
        "process_age_ms" to safe { SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime() },
        "tz_offset_min" to (java.util.TimeZone.getDefault().rawOffset / 60_000).toString(),
    )

    private fun screen(ctx: Context): Map<String, String> {
        val c = ctx.resources.configuration; val dm = ctx.resources.displayMetrics
        return linkedMapOf(
            "width_px" to dm.widthPixels.toString(), "height_px" to dm.heightPixels.toString(), "density_dpi" to dm.densityDpi.toString(),
            "smallest_dp" to c.smallestScreenWidthDp.toString(), "orientation" to if (c.orientation == Configuration.ORIENTATION_LANDSCAPE) "landscape" else "portrait",
            "night" to ((c.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES).toString(), "font_scale" to c.fontScale.toString(),
            "locale" to Locale.getDefault().toLanguageTag(), "rtl" to (c.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL).toString(),
        )
    }

    private fun power(ctx: Context): Map<String, String> {
        val pm = ctx.getSystemService(PowerManager::class.java); val am = ctx.getSystemService(ActivityManager::class.java)
        val mem = ActivityManager.MemoryInfo().also { safe { am.getMemoryInfo(it) } }
        return linkedMapOf(
            "power_save" to safe { pm.isPowerSaveMode }, "doze" to safe { pm.isDeviceIdleMode }, "interactive" to safe { pm.isInteractive },
            "battery_opt_ignored" to safe { pm.isIgnoringBatteryOptimizations(ctx.packageName) }, "bg_restricted" to safe { am.isBackgroundRestricted },
            "standby_bucket" to safe { standbyName(ctx.getSystemService(UsageStatsManager::class.java).appStandbyBucket) },
            "notifications_enabled" to safe { ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled() },
            "memory_class_mb" to safe { am.memoryClass }, "low_ram" to safe { am.isLowRamDevice },
            "mem_total_mb" to (mem.totalMem / MB).toString(), "mem_avail_mb" to (mem.availMem / MB).toString(), "mem_low" to mem.lowMemory.toString(),
        )
    }

    private fun standbyName(bucket: Int) = when (bucket) { 10 -> "ACTIVE"; 20 -> "WORKING_SET"; 30 -> "FREQUENT"; 40 -> "RARE"; 45 -> "RESTRICTED"; 50 -> "NEVER"; else -> "BUCKET_$bucket" }

    private fun features(ctx: Context): Map<String, String> {
        val pm = ctx.packageManager
        fun has(f: String) = pm.hasSystemFeature(f).toString()
        return linkedMapOf(
            "feature_bluetooth" to has(PackageManager.FEATURE_BLUETOOTH), "feature_ble" to has(PackageManager.FEATURE_BLUETOOTH_LE), "feature_ir" to has(PackageManager.FEATURE_CONSUMER_IR),
            "feature_mic" to has(PackageManager.FEATURE_MICROPHONE), "feature_wifi" to has(PackageManager.FEATURE_WIFI), "feature_touch" to has(PackageManager.FEATURE_TOUCHSCREEN),
            "target_sdk" to ctx.applicationInfo.targetSdkVersion.toString(),
        )
    }

    // Setiap panggilan dibungkus safe{} yang menangkap SecurityException bila BLUETOOTH_CONNECT belum diberikan.
    @android.annotation.SuppressLint("MissingPermission")
    private fun radio(ctx: Context): Map<String, String> {
        val bt = ctx.getSystemService(BluetoothManager::class.java)?.adapter
        val ir = ctx.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
        return linkedMapOf(
            "bt_enabled" to safe { bt?.isEnabled ?: "no_adapter" }, "bt_state" to safe { when (bt?.state) { null -> "no_adapter"; 10 -> "OFF"; 11 -> "TURNING_ON"; 12 -> "ON"; 13 -> "TURNING_OFF"; else -> "STATE_${bt.state}" } },
            // Kemampuan sisi peripheral/HID: menjelaskan mengapa HID klasik atau iklan BLE gagal di ROM tertentu (log 19 Des: POCO F4 GT, registrasi HID tak dijawab).
            "ble_advertiser" to safe { bt?.bluetoothLeAdvertiser != null }, "ble_multi_adv" to safe { bt?.isMultipleAdvertisementSupported ?: false },
            "ble_ext_adv" to safe { bt?.isLeExtendedAdvertisingSupported ?: false }, "ble_2m_phy" to safe { bt?.isLe2MPhySupported ?: false },
            "hid_device_profile_state" to safe { bt?.getProfileConnectionState(19 /* BluetoothProfile.HID_DEVICE */) ?: "no_adapter" },
            "bt_scan_mode" to safe { when (bt?.scanMode) { null -> "no_adapter"; 20 -> "NONE"; 21 -> "CONNECTABLE"; 23 -> "CONNECTABLE_DISCOVERABLE"; else -> bt.scanMode.toString() } },
            "ir_emitter" to safe { ir?.hasIrEmitter() ?: false },
            "ir_carriers_hz" to safe { ir?.carrierFrequencies?.joinToString(",") { "${it.minFrequency}-${it.maxFrequency}" } ?: "none" },
        )
    }

    private fun network(ctx: Context): Map<String, String> {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val net = try { cm.activeNetwork } catch (_: Exception) { null }
        val caps = try { net?.let { cm.getNetworkCapabilities(it) } } catch (_: Exception) { null }
        val link = try { net?.let { cm.getLinkProperties(it) } } catch (_: Exception) { null }
        val out = linkedMapOf<String, String>()
        out["net_transports"] = caps?.let { c -> listOf("WIFI" to NetworkCapabilities.TRANSPORT_WIFI, "CELLULAR" to NetworkCapabilities.TRANSPORT_CELLULAR, "ETHERNET" to NetworkCapabilities.TRANSPORT_ETHERNET,
            "VPN" to NetworkCapabilities.TRANSPORT_VPN, "BLUETOOTH" to NetworkCapabilities.TRANSPORT_BLUETOOTH).filter { c.hasTransport(it.second) }.joinToString("+") { it.first }.ifEmpty { "OTHER" } } ?: "none"
        out["net_validated"] = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)?.toString() ?: "?"
        out["net_metered"] = caps?.let { (!it.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)).toString() } ?: "?"
        out["net_roaming"] = caps?.let { (!it.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_ROAMING)).toString() } ?: "?"
        out["net_vpn"] = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN)?.toString() ?: "?"
        // Alamat tidak pernah dicatat: hanya ada/tidaknya keluarga alamat dan panjang prefiks (mis. /24 = subnet kecil rumah).
        out["net_ipv4"] = link?.linkAddresses?.any { it.address is java.net.Inet4Address }?.toString() ?: "?"
        out["net_ipv6"] = link?.linkAddresses?.any { it.address is java.net.Inet6Address }?.toString() ?: "?"
        out["net_prefix_v4"] = link?.linkAddresses?.firstOrNull { it.address is java.net.Inet4Address }?.prefixLength?.toString() ?: "?"
        out["net_dns_count"] = link?.dnsServers?.size?.toString() ?: "?"
        out["net_private_dns"] = link?.let { safe { it.isPrivateDnsActive } } ?: "?"
        out["net_proxy"] = (link?.httpProxy != null).toString()
        out["net_data_saver"] = safe { when (cm.restrictBackgroundStatus) { 1 -> "DISABLED"; 2 -> "WHITELISTED"; 3 -> "ENABLED"; else -> "?" } }
        out.putAll(wifi(ctx))
        return out
    }

    @Suppress("DEPRECATION") // connectionInfo: pengganti (NetworkCallback+TransportInfo) tidak tersedia di minSdk 28
    private fun wifi(ctx: Context): Map<String, String> {
        val wm = ctx.applicationContext.getSystemService(WifiManager::class.java)
        val out = linkedMapOf("wifi_enabled" to safe { wm.isWifiEnabled })
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val onWifi = try { cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true } catch (_: Exception) { false }
        out["wifi_connected"] = onWifi.toString()
        val info = try { wm.connectionInfo } catch (_: Exception) { null }
        if (onWifi && info != null && info.frequency > 0) {
            val f = info.frequency
            out["wifi_band"] = when { f in 2400..2500 -> "2.4GHz"; f in 4900..5900 -> "5GHz"; f in 5925..7125 -> "6GHz"; else -> "?" }
            out["wifi_rssi_bucket"] = when { info.rssi >= -50 -> "4"; info.rssi >= -60 -> "3"; info.rssi >= -70 -> "2"; info.rssi >= -80 -> "1"; else -> "0" } // bukan nilai dBm mentah
            out["wifi_link_mbps"] = info.linkSpeed.toString()
        }
        return out
    }

    private const val MB = 1024L * 1024L
}
