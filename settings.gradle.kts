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
        maven {
            url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
            content {
                // This GitHub-hosted artifact is published by JitPack, not Maven Central.
                // Avoid probing Central for it; a Central edge 429 must not mask JitPack.
                excludeGroup("com.github.Flyfish233")
            }
        }
        mavenCentral {
            content {
                excludeGroup("com.github.Flyfish233")
            }
        }
        maven {
            url = uri("https://jitpack.io")
            content {
                includeGroup("com.github.Flyfish233")
            }
        }
    }
}

rootProject.name = "Friday"
include(":mobile:app")

include(":mobile:shizuku-hidden-api-stub")
