plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.protobuf)
}

kotlin { jvmToolchain(21) }

dependencies {
    api(libs.protobuf.javalite)
    implementation(libs.coroutines.core)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.bouncycastle.pkix)
}

protobuf {
    protoc { artifact = libs.protoc.get().toString() }
    generateProtoTasks {
        all().configureEach { builtins { named("java") { option("lite") } } }
    }
}

tasks.test { useJUnitPlatform() }
