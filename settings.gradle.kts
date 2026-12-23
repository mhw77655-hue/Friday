pluginManagement {
    repositories {
        google()
        // Keep CI resilient to transient Maven Central CDN misses while preserving
        // Maven Central as the canonical fallback for the same immutable coordinates.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        // SPAKE2 for Kadb is published by JitPack under this exact GitHub group.
        // Route it here before Maven Central: a Central 429 is a hard resolution
        // error and must not prevent Gradle from reaching the artifact's origin.
        maven {
            url = uri("https://jitpack.io")
            content { includeGroup("com.github.Flyfish233") }
        }
        // Google-hosted Maven Central mirror prevents a single Central edge failure
        // from blocking clean test shards that do not have every artifact cached.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
    }
}

rootProject.name = "Friday"
include(":mobile:app")

include(":mobile:shizuku-hidden-api-stub")
