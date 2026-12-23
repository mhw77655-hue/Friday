package ai.friday.assistant.bootstrap.plan

/**
 * Deterministic authorization boundary for locally planned Builder tasks.
 *
 * The model proposes an operation; it never grants itself authority. Friday
 * derives owner approval from the operation and resource provenance, then the
 * executor must enforce the same operation scope at the action boundary.
 */
internal object ObjectiveTaskAuthorizationPolicy {
    private val operations = setOf(
        "READ_ONLY",
        "CREATE_BRANCH",
        "EDIT_BRANCH",
        "RUN_TESTS",
        "OPEN_PULL_REQUEST",
        "COMMENT_PULL_REQUEST",
        "MERGE_MAIN",
        "INSTALL_BUILD",
        "SPEND_MONEY",
        "DELETE_RESOURCE",
        "CHANGE_SECRETS",
        "PUBLISH_RELEASE",
        "UNKNOWN"
    )

    private val resourceOrigins = setOf(
        "NOT_APPLICABLE",
        "FRIDAY_CREATED",
        "OWNER_CREATED",
        "EXTERNAL",
        "UNKNOWN"
    )

    private val protectedOperations = setOf(
        "MERGE_MAIN",
        "INSTALL_BUILD",
        "SPEND_MONEY",
        "CHANGE_SECRETS",
        "UNKNOWN"
    )

    fun validate(operation: String, resourceOrigin: String) {
        require(operation in operations) { "A work item has an unsupported operation." }
        require(resourceOrigin in resourceOrigins) { "A work item has an unsupported resource origin." }
        if (operation == "DELETE_RESOURCE") {
            require(resourceOrigin != "NOT_APPLICABLE") {
                "A deletion must declare who created or owns the target resource."
            }
        } else {
            require(resourceOrigin == "NOT_APPLICABLE") {
                "Only deletion tasks may declare resource provenance."
            }
        }
    }

    fun requiresOwnerApproval(
        operation: String,
        resourceOrigin: String,
        reversible: Boolean
    ): Boolean {
        validate(operation, resourceOrigin)
        if (operation in protectedOperations) return true
        if (operation == "DELETE_RESOURCE") return resourceOrigin != "FRIDAY_CREATED"
        return !reversible
    }
}
