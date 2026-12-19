package ai.friday.assistant.policy

/**
 * Friday's shipped runtime policy.
 *
 * The individual owns continuity and chooses local capabilities/models. Remote
 * inference, hosted Builder workers, remote phone-action judges and the
 * embedded OmniRoute gateway are deliberately disabled in the zero-budget,
 * offline-first product.
 *
 * Keep these switches false until the owner explicitly changes the product
 * constraints and the complete security/privacy review is repeated.
 */
internal object FridayLocalOnlyPolicy {
    const val externalInferenceEnabled: Boolean = false
    const val builderCloudEnabled: Boolean = false
    const val remotePhoneDecisionEnabled: Boolean = false
    const val embeddedOmniRouteEnabled: Boolean = false
    const val builderRequiresOwnerApproval: Boolean = true
}
