plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "id.byremote.tv"
    compileSdk = 36

    defaultConfig {
        applicationId = "id.byremote.tv"
        minSdk = 28
        targetSdk = 36 // FR-SET-003: jangan naik ke 37 sebelum alur izin jaringan lokal selesai
        versionCode = 1
        versionName = "1.0.0-rc"
    }

    lint {
        // Disengaja: targetSdk tetap 36 sampai alur izin jaringan lokal selesai (FR-SET-003); compileSdk dipin ke yang diverifikasi.
        disable += setOf("OldTargetApi", "GradleDependency")
    }

    // Database IR (ir-db/) ikut dikemas sebagai aset; path di app: tv/<Merek>/<berkas>.ir
    sourceSets.getByName("main").assets.srcDir("$rootDir/ir-db")

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}

dependencies {
    implementation(project(":core-protocol"))
    implementation(project(":driver-atv"))
    implementation(project(":driver-ir"))
    implementation(project(":driver-bthid"))
    implementation(project(":controller"))
    implementation(project(":data"))
    implementation(libs.room.runtime)
    implementation(libs.coroutines.core)
    implementation(libs.coroutines.android)
}
