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
        // Google-hosted Maven Central mirror prevents a single Central edge failure
        // from blocking clean test shards that do not have every artifact cached.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
        // This Kadb transitive dependency is published on JitPack only.
        // Route its group exclusively to JitPack so Maven Central cannot be
        // queried for it (Central currently returns 429 for this nonexistent
        // coordinate, which otherwise aborts Android runtime classpath resolution).
        exclusiveContent {
            forRepository {
                maven { url = uri("https://jitpack.io") }
            }
            filter {
                includeGroup("com.github.Flyfish233")
            }
        }
    }
}

rootProject.name = "Friday"
include(":mobile:app")

include(":mobile:shizuku-hidden-api-stub")
