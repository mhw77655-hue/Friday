package ai.friday.assistant.remotecontrol

/**
 * Typed, bounded plan accepted by the future remote-device broker.
 *
 * This is deliberately only the policy boundary: it does not open a socket,
 * invoke ADB, or claim that a tablet is connected. Transport code must call
 * this validator before every batch and must independently enforce owner grants.
 */
internal object RemoteTabletActionPolicy {
    const val MAX_STEPS = 32
    const val MAX_TEXT_CHARS = 16_384
    const val MAX_WAIT_MS = 15_000L

    enum class Kind {
        SNAPSHOT, UI_TREE, SCREENSHOT, TAP, TYPE, SWIPE, BACK, OPEN_APP, WAIT_FOR
    }

    data class Step(
        val kind: Kind,
        val x: Int? = null,
        val y: Int? = null,
        val endX: Int? = null,
        val endY: Int? = null,
        val text: String? = null,
        val packageName: String? = null,
        val waitMs: Long? = null
    )

    fun validate(steps: List<Step>, allowedPackages: Set<String> = emptySet()) {
        require(steps.isNotEmpty() && steps.size <= MAX_STEPS) { "remote_batch_size_invalid" }
        val approvedPackages = allowedPackages.toSet()
        steps.forEachIndexed { index, step ->
            when (step.kind) {
                Kind.SNAPSHOT, Kind.UI_TREE, Kind.SCREENSHOT, Kind.BACK ->
                    require(step.hasNoArguments()) { "remote_step_arguments_invalid_$index" }
                Kind.TAP -> {
                    require(step.x != null && step.x in 0..100_000 && step.y != null && step.y in 0..100_000) {
                        "remote_tap_coordinates_invalid_$index"
                    }
                    require(step.endX == null && step.endY == null && step.text == null &&
                        step.packageName == null && step.waitMs == null) {
                        "remote_step_arguments_invalid_$index"
                    }
                }
                Kind.SWIPE -> {
                    require(step.x != null && step.x in 0..100_000 && step.y != null && step.y in 0..100_000 &&
                        step.endX != null && step.endX in 0..100_000 && step.endY != null && step.endY in 0..100_000) {
                        "remote_swipe_coordinates_invalid_$index"
                    }
                    require(step.text == null && step.packageName == null && step.waitMs == null) {
                        "remote_step_arguments_invalid_$index"
                    }
                }
                Kind.TYPE -> {
                    require(!step.text.isNullOrEmpty() && step.text.length <= MAX_TEXT_CHARS) {
                        "remote_text_invalid_$index"
                    }
                    require(step.x == null && step.y == null && step.endX == null &&
                        step.endY == null && step.packageName == null && step.waitMs == null) {
                        "remote_step_arguments_invalid_$index"
                    }
                }
                Kind.OPEN_APP -> {
                    require(step.packageName?.matches(PACKAGE_NAME) == true) {
                        "remote_package_invalid_$index"
                    }
                    require(step.packageName in approvedPackages) {
                        "remote_package_not_owner_approved_$index"
                    }
                    require(step.x == null && step.y == null && step.endX == null &&
                        step.endY == null && step.text == null && step.waitMs == null) {
                        "remote_step_arguments_invalid_$index"
                    }
                }
                Kind.WAIT_FOR -> {
                    require(step.waitMs != null && step.waitMs in 1L..MAX_WAIT_MS) {
                        "remote_wait_invalid_$index"
                    }
                    require(step.x == null && step.y == null && step.endX == null &&
                        step.endY == null && step.text == null && step.packageName == null) {
                        "remote_step_arguments_invalid_$index"
                    }
                }
            }
        }
    }

    /** SHA-256 of the tablet's TLS leaf certificate, normalized lowercase hex. */
    fun validatePinnedCertificateFingerprint(fingerprint: String) {
        require(fingerprint.matches(FINGERPRINT)) { "remote_tls_fingerprint_invalid" }
    }

    fun requirePinnedCertificateMatch(expected: String, observed: String) {
        validatePinnedCertificateFingerprint(expected)
        validatePinnedCertificateFingerprint(observed)
        require(expected == observed) { "remote_tls_certificate_pin_mismatch" }
    }

    private fun Step.hasNoArguments(): Boolean =
        x == null && y == null && endX == null && endY == null &&
            text == null && packageName == null && waitMs == null

    private val PACKAGE_NAME = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")
    private val FINGERPRINT = Regex("^[0-9a-f]{64}$")
}
