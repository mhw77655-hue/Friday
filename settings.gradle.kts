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
        // SPAKE2-Java 1.0.5 is a JitPack-only coordinate. Route this
        // group exclusively to JitPack so a Maven Central 429 for a
        // non-existent Central artifact cannot abort resolution before
        // Gradle reaches the repository that actually hosts it.
        exclusiveContent {
            forRepository {
                maven {
                    url = uri("https://jitpack.io")
                }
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
