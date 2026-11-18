plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.ksp)
}

android {
    namespace = "id.byremote.tv.data"
    compileSdk = 36
    defaultConfig { minSdk = 28 }
    testOptions { unitTests.isIncludeAndroidResources = true }
    sourceSets.getByName("test").assets.srcDir("$projectDir/schemas")
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    api(project(":controller"))
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.coroutines.core)
    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.ext)
    testImplementation(libs.room.testing)
    testImplementation(libs.kotlin.test)
}

// Lint membaca sumber hasil KSP kedua varian; tanpa urutan ini analisis gagal dengan FileNotFoundException pada ChannelDao_Impl.kt.
tasks.matching { it.name.startsWith("lintAnalyze") || it.name.startsWith("lintReport") }.configureEach {
    dependsOn("kspDebugKotlin", "kspReleaseKotlin")
}
