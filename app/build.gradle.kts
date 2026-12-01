plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "id.byremote.tv"
    // Compose 1.12 mensyaratkan compileSdk 37; targetSdk TETAP 36 (FR-SET-003: perilaku runtime Android 17 belum diadopsi).
    compileSdk = 37

    defaultConfig {
        applicationId = "id.byremote.tv"
        minSdk = 28
        targetSdk = 36 // FR-SET-003: jangan naik ke 37 sebelum alur izin jaringan lokal selesai
        versionCode = 1
        versionName = "1.0.0-rc"
        // Identitas build untuk laporan/log: commit + tanda "-dirty" bila ada perubahan belum dicommit. Nama versi sama di semua build rc.
        val gitId: String = try {
            providers.exec { commandLine("git", "describe", "--always", "--dirty", "--abbrev=8"); isIgnoreExitValue = true }.standardOutput.asText.get().trim().ifEmpty { "unknown" }
        } catch (e: Exception) { "unknown" }
        buildConfigField("String", "GIT_ID", "\"$gitId\"")
    }

    lint {
        // Disengaja: targetSdk tetap 36 sampai alur izin jaringan lokal selesai (FR-SET-003); compileSdk dipin ke yang diverifikasi.
        // UseKtx: core-ktx sengaja tidak dipakai (ukuran APK). PluralsCandidate: bahasa Indonesia tidak punya bentuk jamak.
        disable += setOf("OldTargetApi", "GradleDependency", "UseKtx", "PluralsCandidate")
    }

    // Tanpa blob metadata dependensi bertanda tangan Google di APK (F-Droid/reprodusibilitas): metadata hanya berguna untuk Play.
    dependenciesInfo { includeInApk = false; includeInBundle = false }

    buildFeatures { compose = true; buildConfig = true }
    testOptions { unitTests.isIncludeAndroidResources = true }

    // Database IR (ir-db/) ikut dikemas sebagai aset; path di app: tv/<Merek>/<berkas>.ir
    sourceSets.getByName("main").assets.srcDir("$rootDir/ir-db")

    // Rilis hanya ditandatangani bila kunci pemilik diberikan lewat lingkungan; kunci rilis TIDAK ada di repositori.
    signingConfigs {
        // Debug: bila ada signing/debug.keystore (berkas PRIVAT milik pemilik, di-ignore git) pakai itu supaya tanda tangan sama di tiap build;
        // bila tidak ada (clone bersih, CI), AGP memakai keystore debug bawaannya sehingga build tetap jalan. Lihat signing/README.md.
        val projectDebugKeystore = rootProject.file("signing/debug.keystore")
        if (projectDebugKeystore.exists()) {
            getByName("debug") { storeFile = projectDebugKeystore; storePassword = "android"; keyAlias = "androiddebugkey"; keyPassword = "android" }
        }
        val releaseStore = System.getenv("BYREMOTE_KEYSTORE")
        if (!releaseStore.isNullOrBlank()) {
            create("release") {
                storeFile = file(releaseStore)
                storePassword = System.getenv("BYREMOTE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("BYREMOTE_KEY_ALIAS")
                keyPassword = System.getenv("BYREMOTE_KEY_PASSWORD")
                enableV2Signing = true
                enableV3Signing = true // memungkinkan rotasi kunci di masa depan tanpa memutus pembaruan
            }
        }
    }

    buildTypes {
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}

// Versi build DEBUG (keputusan pemilik): versionName tetap "0.0.1", versionCode dari app/debug-version-code.txt dan naik SATU angka tiap pembaruan.
// Build rilis tetap memakai defaultConfig (1.0.0-rc). Naikkan angka di berkas itu sebelum membangun APK uji baru.
androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        val codeFile = rootProject.file("app/debug-version-code.txt")
        if (!codeFile.exists()) throw GradleException("app/debug-version-code.txt tidak ada: buat berkas berisi satu bilangan bulat >= 1 (versionCode build debug).")
        val code = codeFile.readText().trim().toIntOrNull()?.takeIf { it >= 1 }
            ?: throw GradleException("app/debug-version-code.txt harus berisi satu bilangan bulat >= 1, isinya: '${codeFile.readText().trim()}'")
        variant.outputs.forEach { out -> out.versionCode.set(code); out.versionName.set("0.0.1") }
    }
}

dependencies {
    implementation(project(":core-protocol"))
    implementation(project(":driver-atv"))
    implementation(project(":driver-vendor"))
    implementation(project(":driver-ir"))
    implementation(project(":driver-bthid"))
    implementation(project(":controller"))
    implementation(project(":data"))
    implementation(libs.room.runtime)
    implementation(libs.coroutines.core)
    implementation(libs.coroutines.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)

    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(libs.kotlin.test)
}
