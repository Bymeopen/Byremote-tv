plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Aplikasi uji kedua: dipasang di HP KEDUA sebagai "TV palsu" (sisi penerima) untuk menguji Bluetooth HID klasik dan LE dari Byremote tanpa TV.
android {
    namespace = "id.byremote.hidprobe"
    compileSdk = 37

    defaultConfig {
        applicationId = "id.byremote.hidprobe"
        minSdk = 28
        targetSdk = 36
        versionCode = 10
        versionName = "0.10"
    }

    lint { disable += setOf("OldTargetApi", "GradleDependency", "UseKtx", "MissingApplicationIcon") }
    dependenciesInfo { includeInApk = false; includeInBundle = false }
    buildFeatures { compose = true }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    // Versi yang sama dengan :app, supaya hanya artefak yang sudah ada di gradle/verification-metadata.xml yang dipakai (tidak menambah kepercayaan baru).
    constraints { implementation("androidx.annotation:annotation:1.11.0") }
    implementation(project(":driver-bthid")) // deskriptor HID Byremote, untuk membandingkan Report Map yang dibaca lewat GATT
    implementation(libs.coroutines.core)
    implementation(libs.coroutines.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlin.test)
}
