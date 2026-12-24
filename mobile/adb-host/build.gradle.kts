plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.multiplatform")
}

kotlin {
    androidTarget()
    sourceSets {
        commonMain.dependencies {
            // Android/JDK 17 uses the compatible 1.5-to-18 bytecode artifacts; keep BC at 1.86.
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
            implementation("org.bouncycastle:bcprov-jdk15to18:1.86")
            implementation("org.bouncycastle:bcpkix-jdk15to18:1.86")
            implementation("com.squareup.okio:okio:3.18.2")
        }
        androidMain.dependencies {
            implementation("com.github.Flyfish233:spake2-java:1.1.1") {
                exclude(group = "org.bouncycastle", module = "bcprov-jdk18on")
            }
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
