plugins {
  id("com.android.application") version "8.5.2"
  id("org.jetbrains.kotlin.android") version "1.9.24"
}
android {
  namespace = "ai.friday.next"
  compileSdk = 34
  ndkVersion = "26.3.11579264"
  defaultConfig {
    applicationId = "ai.friday.next"
    minSdk = 28
    targetSdk = 34
    versionCode = 1
    versionName = "0.1"
    ndk { abiFilters += "arm64-v8a" }
    externalNativeBuild { cmake { arguments += listOf("-DCMAKE_BUILD_TYPE=Release", "-DANDROID_STL=c++_static") } }
  }
  externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt"); version = "3.22.1" } }
  compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
  kotlinOptions { jvmTarget = "17" }
}
