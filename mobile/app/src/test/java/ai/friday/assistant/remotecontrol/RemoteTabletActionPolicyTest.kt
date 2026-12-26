package ai.friday.assistant.remotecontrol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RemoteTabletActionPolicyTest {
    @Test fun acceptsOneBoundedSequentialBatch() {
        RemoteTabletActionPolicy.validate(listOf(
            RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.SNAPSHOT),
            RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.OPEN_APP, packageName = "com.android.chrome"),
            RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.TYPE, text = "Build a static page"),
            RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.BACK)
        ), allowedPackages = setOf("com.android.chrome"))
    }

    @Test fun rejectsEmptyAndOversizedBatches() {
        assertThrows(IllegalArgumentException::class.java) {
            RemoteTabletActionPolicy.validate(emptyList())
        }
        assertThrows(IllegalArgumentException::class.java) {
            RemoteTabletActionPolicy.validate(List(33) { RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.BACK) })
        }
    }

    @Test fun rejectsUnknownOrRawShellLikeActionsByConstruction() {
        assertThrows(IllegalArgumentException::class.java) {
            RemoteTabletActionPolicy.Kind.valueOf("SHELL")
        }
    }

    @Test fun rejectsMalformedCoordinatesAndPackageNames() {
        assertThrows(IllegalArgumentException::class.java) {
            RemoteTabletActionPolicy.validate(listOf(
                RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.TAP, x = -1, y = 10)
            ))
        }
        assertThrows(IllegalArgumentException::class.java) {
            RemoteTabletActionPolicy.validate(listOf(
                RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.OPEN_APP, packageName = "../chrome")
            ))
        }
    }

    @Test fun rejectsOversizedTextAndWaits() {
        assertThrows(IllegalArgumentException::class.java) {
            RemoteTabletActionPolicy.validate(listOf(
                RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.TYPE, text = "x".repeat(16_385))
            ))
        }
        assertThrows(IllegalArgumentException::class.java) {
            RemoteTabletActionPolicy.validate(listOf(
                RemoteTabletActionPolicy.Step(RemoteTabletActionPolicy.Kind.WAIT_FOR, waitMs = 15_001)
            ))
        }
    }

    @Test fun certificatePinMustBeValidAndMatchExactly() {
        val pin = "a".repeat(64)
        RemoteTabletActionPolicy.requirePinnedCertificateMatch(pin, pin)
        assertThrows(IllegalArgumentException::class.java) {
            RemoteTabletActionPolicy.requirePinnedCertificateMatch(pin, "b".repeat(64))
        }
        assertThrows(IllegalArgumentException::class.java) {
            RemoteTabletActionPolicy.validatePinnedCertificateFingerprint("aa:bb")
        }
    }

    @Test fun openAppRequiresExactOwnerApprovedPackageAllowlist() {
        val launch = listOf(RemoteTabletActionPolicy.Step(
            RemoteTabletActionPolicy.Kind.OPEN_APP, packageName = "com.android.chrome"
        ))
        assertThrows(IllegalArgumentException::class.java) {
            RemoteTabletActionPolicy.validate(launch)
        }
        assertThrows(IllegalArgumentException::class.java) {
            RemoteTabletActionPolicy.validate(launch, allowedPackages = setOf("com.example.other"))
        }
        RemoteTabletActionPolicy.validate(launch, allowedPackages = setOf("com.android.chrome"))
    }

}
