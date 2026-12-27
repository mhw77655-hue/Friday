package ai.friday.assistant.bootstrap.plan

import androidx.work.Constraints
import androidx.work.NetworkType

/**
 * Cloud-only Builder work must remain queued while the handset is disconnected.
 * WorkManager enforces this before invoking a worker, so offline time does not
 * consume the task's failure/retry budget.
 */
internal fun cloudNetworkConstraints(): Constraints =
    Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()
