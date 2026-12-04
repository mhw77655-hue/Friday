package ai.friday.assistant.cognitive.seed

import ai.friday.assistant.cognitive.Goal
import ai.friday.assistant.cognitive.GoalPriority
import ai.friday.assistant.cognitive.GoalStatus
import ai.friday.assistant.cognitive.Subgoal
import ai.friday.assistant.cognitive.SubgoalStatus
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IndividualGoalContinuityReplayTest {
    private fun tempDir(): File = File.createTempFile("friday-goal-replay-", ".dir").apply {
        delete()
        mkdirs()
    }

    @Test
    fun `replaying the same durable snapshot across restarts is idempotent`() {
        val directory = tempDir()
        try {
            val goal = Goal(
                id = "goal-continuity",
                description = "Preserve unfinished commitments across restarts.",
                priority = GoalPriority.HIGH,
                createdAt = 1_000L,
                successCriteria = listOf("Same identity", "Same active commitment"),
                status = GoalStatus.ACTIVE
            )
            val subgoals = listOf(
                Subgoal(
                    id = "goal-subtask-a",
                    goalId = goal.id,
                    description = "Complete the first independent workstream.",
                    status = SubgoalStatus.COMPLETED,
                    createdAt = 1_100L
                ),
                Subgoal(
                    id = "goal-subtask-b",
                    goalId = goal.id,
                    description = "Resume the second workstream after restart.",
                    status = SubgoalStatus.IN_PROGRESS,
                    createdAt = 1_200L,
                    dependencies = listOf("goal-subtask-a")
                )
            )

            IndividualGoalContinuityStore(directory) { 2_000L }
                .save("friday-stable-individual", goal, subgoals)
            val firstRestore = IndividualGoalContinuityStore(directory)
                .load("friday-stable-individual") as GoalContinuityLoad.Restored

            // Simulate replay of the same persisted state after another process restart.
            IndividualGoalContinuityStore(directory) { 3_000L }
                .save(
                    "friday-stable-individual",
                    firstRestore.continuity.goal,
                    firstRestore.continuity.subgoals
                )
            val secondRestore = IndividualGoalContinuityStore(directory)
                .load("friday-stable-individual") as GoalContinuityLoad.Restored

            assertEquals(firstRestore.continuity.goal, secondRestore.continuity.goal)
            assertEquals(firstRestore.continuity.subgoals, secondRestore.continuity.subgoals)
            assertEquals(3_000L, secondRestore.continuity.updatedAtMs)
            assertEquals(2, secondRestore.continuity.subgoals.size)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `restoring another individuals snapshot never reassigns its goal`() {
        val directory = tempDir()
        try {
            val goal = Goal(
                id = "private-goal",
                description = "Keep the individual's private commitment.",
                createdAt = 1L,
                status = GoalStatus.ACTIVE
            )
            IndividualGoalContinuityStore(directory).save("individual-a", goal, emptyList())

            val wrongIdentity = IndividualGoalContinuityStore(directory).load("individual-b")
            assertTrue(wrongIdentity is GoalContinuityLoad.IdentityMismatch)
            val original = IndividualGoalContinuityStore(directory).load("individual-a")
                as GoalContinuityLoad.Restored
            assertEquals(goal, original.continuity.goal)
        } finally {
            directory.deleteRecursively()
        }
    }
}
