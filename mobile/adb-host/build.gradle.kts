plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.multiplatform")
}

kotlin {
    androidTarget()
    sourceSets {
        commonMain.dependencies {
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
            implementation("org.bouncycastle:bcprov-jdk18on:1.86")
            implementation("org.bouncycastle:bcpkix-jdk18on:1.86")
            implementation("com.squareup.okio:okio:3.18.2")
        }
        androidMain.dependencies {
            implementation("com.github.Flyfish233:spake2-java:1.1.1")
            implementation("androidx.documentfile:documentfile:1.1.0")
            implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.1")
        }
    }
}

android {
    namespace = "ai.friday.assistant.remoteadb.kadb"
    compileSdk = 36
    defaultConfig {
        minSdk = 26
    }
}
