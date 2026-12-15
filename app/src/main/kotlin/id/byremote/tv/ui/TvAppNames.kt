package id.byremote.tv.ui

/** Nama ramah untuk paket aplikasi Android TV yang umum; null bila tidak dikenal (UI lalu menampilkan nama paket apa adanya). */
object TvAppNames {
    private val names = mapOf(
        "com.google.android.youtube.tv" to "YouTube", "com.google.android.youtube.tvunplugged" to "YouTube TV", "com.google.android.youtube.tvmusic" to "YouTube Music",
        "com.netflix.ninja" to "Netflix", "com.android.vending" to "Google Play Store", "com.google.android.tvlauncher" to "Beranda",
        "com.google.android.apps.tv.launcherx" to "Beranda", "com.google.android.leanbacklauncher" to "Beranda", "com.android.tv.settings" to "Pengaturan",
        "com.google.android.tv.settings" to "Pengaturan", "com.amazon.amazonvideo.livingroom" to "Prime Video", "com.disney.disneyplus" to "Disney+",
        "com.spotify.tv.android" to "Spotify", "com.google.android.katniss" to "Asisten Google", "com.google.android.tvrecommendations" to "Beranda",
        "com.vidio.android.tv" to "Vidio", "com.mxtech.videoplayer.ad" to "MX Player", "com.google.android.play.games" to "Play Games",
        "com.android.chrome" to "Chrome", "com.google.android.apps.youtube.music" to "YouTube Music", "tv.twitch.android.app" to "Twitch",
        "com.hbo.hbonow" to "Max", "com.wbd.stream" to "Max", "com.apple.atve.androidtv.appletv" to "Apple TV", "com.google.android.videos" to "Google TV",
        "com.plexapp.android" to "Plex", "org.videolan.vlc" to "VLC", "com.google.android.apps.tv.dreamx" to "Screensaver",
    )

    fun friendly(pkg: String?): String? = pkg?.let { names[it] }
}
