package ai.friday.assistant.onefriday

import ai.friday.assistant.anchor.AnchorEngine
import ai.friday.assistant.body.MemoryStorePort
import ai.friday.assistant.capability.CapabilityRegistry
import ai.friday.assistant.capability.DeterministicCapabilityRouter
import ai.friday.assistant.cloud.CloudModelRouter
import ai.friday.assistant.cloud.CloudResourceRouter
import ai.friday.assistant.cognition.workspace.ContinuityLaw
import ai.friday.assistant.cognition.workspace.CoreIdentity
import ai.friday.assistant.cognition.workspace.FileChangeLog
import ai.friday.assistant.cognition.workspace.FileIdentityEvidenceWorkspace
import ai.friday.assistant.cognition.workspace.InMemoryWorkspace
import ai.friday.assistant.cognition.workspace.RecordedTurns
import ai.friday.assistant.cognition.workspace.ReplayCheck
import ai.friday.assistant.cognition.workspace.Workspace
import ai.friday.assistant.cognitive.CognitiveEngine
import ai.friday.assistant.process.UnifiedProcessAlgorithm
import ai.friday.assistant.cognitive.seed.FridayIndividual
import ai.friday.assistant.cognitive.capability.CapabilityFabric
import ai.friday.assistant.cognitive.immune.ImmuneSystem
import ai.friday.assistant.continuity.ContinuityGate
import ai.friday.assistant.emotion.FusionLayerTier1
import ai.friday.assistant.env.ModelSource
import ai.friday.assistant.failure.FailureCategory
import ai.friday.assistant.failure.FailureReport
import ai.friday.assistant.failure.FailureSeverity
import ai.friday.assistant.failure.FailureSurface
import ai.friday.assistant.failure.Recoverability
import ai.friday.assistant.failure.RecoveryAction
import ai.friday.assistant.identity.IdentityContext
import ai.friday.assistant.identity.MentalStateHypothesis
import ai.friday.assistant.identity.PersonaTuner
import ai.friday.assistant.identity.PrdStageHistorySource
import ai.friday.assistant.identity.SelfModel
import ai.friday.assistant.identity.UserMentalStateEstimator
import ai.friday.assistant.identity.UserProfile
import ai.friday.assistant.identity.WorldModelService
import ai.friday.assistant.language.EgyptianArabicDialectDetector
import ai.friday.assistant.latency.LatencyPipeline
import ai.friday.assistant.memory.BlendedMemoryRetriever
import ai.friday.assistant.memory.EmbeddingProvider
import ai.friday.assistant.memory.MemoryGraphStore
import ai.friday.assistant.memory.MemoryImportanceScorer
import ai.friday.assistant.memory.SignalSplitScorer
import ai.friday.assistant.prediction.ExpectationStateEngine
import ai.friday.assistant.prediction.ExpectationStateOrgan
import ai.friday.assistant.prediction.JsonFileExpectationStore
import ai.friday.assistant.model.CognitiveAdmissionPolicy
import ai.friday.assistant.model.ModelBackend
import ai.friday.assistant.model.ModelManager
import ai.friday.assistant.model.OllamaModelBackend
import ai.friday.assistant.model.ResourceGovernor
import ai.friday.assistant.model.adapters.OllamaAdapter
import ai.friday.assistant.model.config.ProviderConfig
import ai.friday.assistant.resolution.CapabilityMemoryIndex
import ai.friday.assistant.resolution.FuzzyCommandResolver
import ai.friday.assistant.social.ConfidentialityFirewall
import ai.friday.assistant.social.PersonRelationshipModel
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect

/**
 * ONE-2-COMPOSITION: the ONE composition root for the turn path.
 *
 * A plain-JVM harness exists only in test sources to exercise this same root
 * with deterministic doubles. It is not a product host and is never packaged
 * in Friday. Android is the only production host.
 *
 * This class builds the turn path ONCE. Everything that decides a cognitive
 * outcome is decided here for Friday's Android production runtime:
 *
 *   storage dir / device reading / clock / speech sinks / stores -> [PlatformPorts]
 *   claim workspace, memory, identity, emotion, social, continuity,
 *   capability, model authority, cognitive engine, entry pipeline -> here
 *
 * [PlatformPorts] is an adapter, not a second decision maker: it can say where
 * a file goes and what the battery is doing, never how a turn is understood.
 * There is no `if (android)` branch anywhere below.
 *
 * It is wiring and nothing else. It holds no cognitive logic, settles no
 * meaning, and owns no outcome — VISION.md Section 13's checks on fixed
 * pipelines and permanent cognitive ownership.
 *
 * Not an ORGAN (no cognitive role, per Section 4). A composition root is the
 * order of construction. Desktop tests may assemble this same root with test
 * doubles, but AndroidPlatformPorts is the only production adapter.
 */
class TurnPathAssembly private constructor(
    /** The claim store every migrated organ publishes into and reads from. */
    val workspace: Workspace,
    val failureSurface: FailureSurface,
    val graphStore: MemoryGraphStore,
    val embeddingProvider: EmbeddingProvider,
    val retriever: BlendedMemoryRetriever,
    val signalScorer: SignalSplitScorer,
    val worldModel: WorldModelService,
    val userProfile: UserProfile,
    val mentalStateEstimator: UserMentalStateEstimator,
    val emotionFusion: FusionLayerTier1,
    val selfModel: SelfModel,
    val personaTuner: PersonaTuner,
    val identityContext: IdentityContext,
    val personRelationshipModel: PersonRelationshipModel,
    val confidentialityFirewall: ConfidentialityFirewall,
    val capabilityRegistry: CapabilityRegistry,
    val capabilityFabric: CapabilityFabric,
    val capabilityEvidenceLedger: ai.friday.assistant.cognitive.capability.CapabilityEvidenceLedger,
    val capabilityRouter: DeterministicCapabilityRouter,
    val fuzzyCommandResolver: FuzzyCommandResolver,
    val capabilityMemoryIndex: CapabilityMemoryIndex,
    val cloudModelRouter: CloudModelRouter,
    /** No-additional-payment provider pool reserved for Builder engineering tasks. */
    val builderCloudModelRouter: CloudResourceRouter = CloudModelRouter(emptyList()),
    val dialectDetector: EgyptianArabicDialectDetector,
    val continuityGate: ContinuityGate,
    val changeLog: FileChangeLog,
    val continuityLaw: ContinuityLaw,
    val replayCheck: ReplayCheck?,
    val memoryStore: MemoryStorePort,
    val backend: ModelBackend,
    val resourceGovernor: ResourceGovernor,
    val modelManager: ModelManager,
    val cognitiveAdmissionPolicy: CognitiveAdmissionPolicy,
    val anchorEngine: AnchorEngine,
    val engine: CognitiveEngine,
    /** Persistent app-local individual identity and model-free seed. */
    val individual: FridayIndividual,
    /** Adaptive event/organ coordinator for every production turn. */
    val processAlgorithm: UnifiedProcessAlgorithm,
    /** Person-scoped predictive-state learner and its production process organ. */
    val expectationEngine: ExpectationStateEngine,
    val expectationOrgan: ExpectationStateOrgan,
    /** Friday's turn entry point, wired from the shared cognitive engine and platform ports. */
    val pipeline: LatencyPipeline,
    /** The adapter this Friday was built from. */
    val ports: PlatformPorts
) {

    /**
     * Stable, open-key fingerprint of the cognitive composition this root owns.
     * Platform-supplied leaves are intentionally excluded: their concrete
     * implementations are recorded separately by [platformFingerprint].
     *
     * Life Tests persist this map in evidence packs so a model or host change
     * cannot silently make two scenarios exercise different compositions.
     */
    val componentFingerprint: Map<String, String> = linkedMapOf(
        "workspace" to workspace.javaClass.name,
        "retriever" to retriever.javaClass.name,
        "signalScorer" to signalScorer.javaClass.name,
        "worldModel" to worldModel.javaClass.name,
        "userProfile" to userProfile.javaClass.name,
        "mentalStateEstimator" to mentalStateEstimator.javaClass.name,
        "emotionFusion" to emotionFusion.javaClass.name,
        "selfModel" to selfModel.javaClass.name,
        "personaTuner" to personaTuner.javaClass.name,
        "identityContext" to identityContext.javaClass.name,
        "characterLedger" to (identityContext.characterLedger?.javaClass?.name ?: "absent"),
        "humanCognitiveEmotionalArchitecture" to identityContext.humanCognition.javaClass.name,
        "personRelationshipModel" to personRelationshipModel.javaClass.name,
        "confidentialityFirewall" to confidentialityFirewall.javaClass.name,
        "capabilityFabric" to capabilityFabric.javaClass.name,
        "capabilityRouter" to capabilityRouter.javaClass.name,
        "fuzzyCommandResolver" to fuzzyCommandResolver.javaClass.name,
        "capabilityMemoryIndex" to capabilityMemoryIndex.javaClass.name,
        "cloudModelRouter" to cloudModelRouter.javaClass.name,
        "builderCloudModelRouter" to builderCloudModelRouter.javaClass.name,
        "dialectDetector" to dialectDetector.javaClass.name,
        "continuityGate" to continuityGate.javaClass.name,
        "changeLog" to changeLog.javaClass.name,
        "continuityLaw" to continuityLaw.javaClass.name,
        "replayCheck" to (replayCheck?.javaClass?.name ?: "absent"),
        "resourceGovernor" to resourceGovernor.javaClass.name,
        "modelManager" to modelManager.javaClass.name,
        "cognitiveAdmissionPolicy" to cognitiveAdmissionPolicy.javaClass.name,
        "anchorEngine" to anchorEngine.javaClass.name,
        "engine" to engine.javaClass.name,
        "individual" to individual.javaClass.name,
        "processAlgorithm" to processAlgorithm.javaClass.name,
        "processOrgans" to processAlgorithm.registeredOrgans().joinToString(","),
        "expectationEngine" to expectationEngine.javaClass.name,
        "pipeline" to pipeline.javaClass.name,
    )

    /** Concrete host-provided leaves, kept separate from root-owned cognition. */
    val platformFingerprint: Map<String, String> = linkedMapOf(
        "ports" to ports.javaClass.name,
        "failureSurface" to failureSurface.javaClass.name,
        "graphStore" to graphStore.javaClass.name,
        "embeddingProvider" to embeddingProvider.javaClass.name,
        "memoryStore" to memoryStore.javaClass.name,
        "backend" to backend.javaClass.name,
        "capabilityRegistry" to capabilityRegistry.javaClass.name
    )

    companion object {

        /** The local model endpoint configured by the Android app today. */
        const val OLLAMA_HOST: String = "127.0.0.1:8080"

        /** The resident model configured by the Android app today. */
        const val RESIDENT_MODEL: String = "friday-resident:latest"

        /**
         * Build the whole turn path for [ports].
         *
         * There is exactly ONE ModelManager, ONE ResourceGovernor and ONE
         * LatencyPipeline per Friday. The Android app obtains all three from
         * this root; test fixtures may assemble it without becoming product hosts.
         */
        fun assemble(ports: PlatformPorts): TurnPathAssembly {
            val stores = ports.stores()

            // ── Memory substrate: real store, real scorer, real retrieval ──────
            val graphStore = stores.graphStore()
            val embeddingProvider = ai.friday.assistant.memory.MutableEmbeddingProvider(
                stores.embeddingProvider()
            )
            val retriever = BlendedMemoryRetriever(
                graphStore,
                embeddingProvider,
                MemoryImportanceScorer(embeddingProvider = embeddingProvider, nowMs = { ports.nowMs() }),
                nowMs = { ports.nowMs() }
            )
            val signalScorer = SignalSplitScorer(embeddingProvider)
            val capabilityMemoryIndex = CapabilityMemoryIndex(graphStore)

            // ── The shared claim store: one instance, handed to every organ ────
            val workspace = FileIdentityEvidenceWorkspace(
                delegate = InMemoryWorkspace(),
                file = ports.storageDir.resolve("identity/evidence_claims.jsonl")
            )

            // ── Continuity gate is created before identity writers ────────────
            // Durable identity-adjacent mutations must receive the same gate
            // instance that owns the append-only change log and replay checks.
            val changeLog = FileChangeLog(ports.storageDir.resolve("identity/change_log.jsonl"))
            val continuityLaw = ContinuityLaw(
                workspace = workspace,
                changeLog = changeLog,
                now = { ports.nowMs() }
            )

            // ── Friday's model-independent seed ─────────────────────────────────
            // This local experience substrate belongs to the app, not to any
            // model backend. It remains available when all optional models are
            // absent and persists under app-private storage across restarts.
            val individual = FridayIndividual(
                directory = ports.storageDir.resolve("friday"),
                nowMs = { ports.nowMs() },
                adaptiveLearningEnabled = ports.adaptiveLearningEnabled()
            )
            val modelFreeMind = individual.expression

            // ── Identity: self, user, world, persona ──────────────────────────
            val worldModel = WorldModelService(graphStore, retriever, nowMs = { ports.nowMs() })
            val userProfile = UserProfile(worldModel)
            val personaTuner = PersonaTuner(worldModel, continuityLaw = continuityLaw, nowMs = { ports.nowMs() })
            val stageHistory = PrdStageHistorySource(
                listOf(ports.storageDir.resolve("ralph/prd.json").absolutePath)
            )
            // The SelfModel reads live goals from the ONE CognitiveEngine once
            // the engine is assembled. The reference avoids a second goal store.
            val cognitiveEngineReference = AtomicReference<CognitiveEngine?>()
            val selfModel = SelfModel(
                identitySource = object : ai.friday.assistant.identity.IdentitySource {
                    override fun persistentId(): String = individual.identity.id
                    override fun name(): String = individual.identity.name
                    override fun version(): Int = 1
                    override fun pronouns(): String = "she/her"
                },
                capabilityRegistry = stores.capabilityRegistry(),
                stageHistory = stageHistory,
                goalSource = ai.friday.assistant.identity.GoalSource {
                    val state = cognitiveEngineReference.get()?.cognitiveState?.value
                    buildList {
                        state?.currentGoal?.let { goal ->
                            if (goal.status !in setOf(
                                    ai.friday.assistant.cognitive.GoalStatus.COMPLETED,
                                    ai.friday.assistant.cognitive.GoalStatus.FAILED,
                                    ai.friday.assistant.cognitive.GoalStatus.SKIPPED,
                                    ai.friday.assistant.cognitive.GoalStatus.CANCELLED,
                                    ai.friday.assistant.cognitive.GoalStatus.ABANDONED
                                )
                            ) add(goal.description)
                        }
                        state?.activeSubgoals
                            ?.filter { it.status !in setOf(
                                ai.friday.assistant.cognitive.SubgoalStatus.COMPLETED,
                                ai.friday.assistant.cognitive.SubgoalStatus.FAILED,
                                ai.friday.assistant.cognitive.SubgoalStatus.SKIPPED,
                                ai.friday.assistant.cognitive.SubgoalStatus.CANCELLED
                            ) }
                            ?.forEach { add(it.description) }
                    }
                },
                experienceStats = {
                    val recent = individual.experience.recentExperiences(1).lastOrNull()
                    ai.friday.assistant.identity.ExperienceContinuityStats(
                        experienceCount = individual.experience.experienceCount(),
                        associationCount = individual.experience.associationCount(),
                        latestExperienceAtMs = recent?.timestampMs
                    )
                }
            )

            // ── Emotion: the Tier-1 reader feeds the ONE estimator seam ────────
            // One estimator and one hypothesis per turn in the Android runtime. The emotion
            // reading rides the existing identity path instead of opening a
            // second one.
            val emotionFusion = FusionLayerTier1()
            val mentalStateEstimator = UserMentalStateEstimator(
                hypothesisProvider = { text ->
                    MentalStateHypothesis.fromEmotion(emotionFusion.estimate(text))
                },
                workspace = workspace
            )

            // ── Social: per-person relationship, then the confidentiality firewall ──
            val personRelationshipModel = PersonRelationshipModel(graphStore, worldModel, continuityLaw = continuityLaw, nowMs = { ports.nowMs() })
            val confidentialityFirewall = ConfidentialityFirewall(graphStore, worldModel)
            val identityContext = IdentityContext(
                worldModel = worldModel,
                userProfile = userProfile,
                mentalStateEstimator = mentalStateEstimator,
                selfModel = selfModel,
                personaTuner = personaTuner,
                characterLedger = individual.character,
                personRelationshipModel = personRelationshipModel,
                confidentialityFirewall = confidentialityFirewall,
                voiceProsodyProvider = ports::voiceProsodyEvidence
            )

            // ── Capability fabric, routing, and fuzzy command resolution ───────
            val failureSurface = ports.failureSurface()
            val capabilityFabric = CapabilityFabric(ImmuneSystem(surface = failureSurface))
            ports.registerCapabilities(capabilityFabric)
            val capabilityEvidenceLedger = ai.friday.assistant.cognitive.capability.CapabilityEvidenceLedger(
                ports.storageDir.resolve("friday"),
                nowMs = { ports.nowMs() }
            )
            val capabilityRouter = DeterministicCapabilityRouter(stores.capabilityRegistry())
            val fuzzyCommandResolver = FuzzyCommandResolver(
                retriever,
                capabilityRouter,
                stores.capabilityRegistry()
            )

            // Network and cloud are resources AROUND this Friday, never a
            // different Friday: an empty provider list is an honest "none
            // configured today", not a separate route to a cognitive outcome.
            val cloudProviders = ports.cloudProviders()
            // Only provider-declared metadata is trusted; unknown model skills stay unknown.
            cloudProviders.mapNotNull { it.operationalProfile }
                .forEach(ports::registerModelOperationalProfile)
            val cloudModelRouter = CloudModelRouter(
                providers = cloudProviders,
                preferredProviderId = cloudProviders.firstOrNull()?.id,
                onOperationObserved = ports::recordModelOperation,
                nowMs = { ports.nowMs() }
            )
            // CloudModelRouter remains available to machine-side engineering and research.
            // It is deliberately not adapted into the human conversation ModelManager.
            // Builder receives a separate, cost-constrained pool. It never
            // inherits paid API-key providers from the general reasoning pool.
            val builderCloudProviders = ports.builderCloudProviders()
            val builderCloudModelRouter = CloudModelRouter(
                providers = builderCloudProviders,
                preferredProviderId = builderCloudProviders.firstOrNull()?.id,
                onOperationObserved = ports::recordModelOperation,
                nowMs = { ports.nowMs() }
            )

            // ── The single model loading authority ────────────────────────────
            // The admission decision reads the host's LIVE resource reading on
            // every wake; nothing here can report a device as healthy by
            // default, because there is no default — the host answers.
            val backend = stores.modelBackend()
            val resourceGovernor = ResourceGovernor(snapshotProvider = { ports.resourceSnapshot() })
            // ModelManager receives no Android Context. Imported-model vault
            // access and selected-model persistence are supplied by the platform
            // port below; all inference still funnels through this one backend.
            val modelManager = ModelManager(
                context = null,
                scope = ports.modelScope(),
                backend = backend,
                modelSelectionStore = ports.modelSelectionStore(),
                resourceGovernor = resourceGovernor,
                adapterLoadGate = stores.adapterManifest(),
                // The tier cooldown is a HALF-LIFE, so it reads the host's clock —
                // one injected time source, never a second wall clock reached
                // around the back of the composition root.
                clock = { ports.nowMs() },
                // LAUNCH-OLLAMA-DOWN: an absent model server is a typed gap that
                // is announced once per down-episode on the ONE failure surface,
                // and the recovery is recorded when the server answers again.
                failureSurface = failureSurface,
                workloadOutcomeRecorder = { organ, succeeded, latencyMs, peakMemoryMb ->
                    ports.recordWorkloadOutcome(organ, succeeded, latencyMs, peakMemoryMb)
                },
                // No cloud adapter is supplied: human turns cannot route to remote inference.
            )
            // Use the already-loaded local model's POINT hidden states for memory
            // vectors. The provider never loads a second model and falls back
            // immediately to lexical retrieval when no model is warm.
            embeddingProvider.replace(
                ai.friday.assistant.memory.ActiveModelPointEmbeddingProvider { modelManager }
            )
            val cognitiveAdmissionPolicy = CognitiveAdmissionPolicy()
            val anchorEngine = AnchorEngine(modelManager, cognitiveAdmissionPolicy)

            // ── Continuity replay: compare only against real recorded turns ────
            // Null, not an empty fixture: a build that packaged no recorded turns
            // has nothing to replay, and a check that passes because it compared
            // nothing is worse than no check at all.
            val replayCheck = RecordedTurns.fromClasspath()?.let { fixture ->
                val identity = selfModel.identity()
                ReplayCheck(
                    workspace = workspace,
                    changeLog = changeLog,
                    coreIdentity = CoreIdentity(
                        name = identity.name,
                        version = identity.version,
                        userNodeName = WorldModelService.USER_NODE_NAME,
                        persistentId = identity.persistentId
                    ),
                    fixture = fixture
                )
            }

            // ── The generation seam's typed continuity registry ────────────────
            val dialectDetector = EgyptianArabicDialectDetector()
            val continuityGate = ContinuityGate(
                dialectDetector = dialectDetector,
                personRelationshipModel = personRelationshipModel,
                confidentialityFirewall = confidentialityFirewall,
                blendedRetriever = retriever,
                mentalStateEstimator = mentalStateEstimator,
                nowMs = { ports.nowMs() }
            )

            // ── Predictive state: compact JEPA-inspired successor learning ───────
            val expectationEngine = ExpectationStateEngine(
                JsonFileExpectationStore(ports.storageDir.resolve("cognition/expectation_state.json")),
                clock = { ports.nowMs() }
            )

            // ── The cognitive engine: the one route a turn takes ───────────────
            val memoryStore = stores.memoryStore()
            val engine = CognitiveEngine(
                scope = ports.modelScope(),
                memoryStore = memoryStore,
                modelManager = modelManager,
                decompositionComplete = { prompt ->
                    val wake = modelManager.wake(
                        ai.friday.assistant.model.OrganRole.REASONING,
                        task = "local-capability-plan"
                    )
                    try {
                        modelManager.sendWithContextAsync(prompt, emptyList(), wake.handle)
                    } finally {
                        if (wake.servedTier == ai.friday.assistant.model.ModelTier.ON_DEMAND_REASONING) {
                            modelManager.release(ai.friday.assistant.model.OrganRole.REASONING)
                        }
                    }
                },
                cognitiveAdmissionPolicy = cognitiveAdmissionPolicy,
                blendedRetriever = retriever,
                graphStore = graphStore,
                identityContext = identityContext,
                continuityGate = continuityGate,
                capabilityFabric = capabilityFabric,
                capabilityEvidenceLedger = capabilityEvidenceLedger,
                verifiedCapabilityOutcomeObserver = { evidence ->
                    individual.recordVerifiedCapabilityOutcome(evidence)
                    capabilityEvidenceLedger.knowledge()
                        .firstOrNull { it.capabilityId == evidence.capabilityId && it.operation == evidence.operation }
                        ?.let(individual::recordVerifiedCapabilityLearning)
                    Unit
                },
                dialectDetector = dialectDetector,
                turnTraceStore = stores.turnTraceStore(),
                threadTracker = stores.threadTracker(),
                provenanceLedger = stores.provenanceLedger(),
                memoryForgetter = ports.memoryForgetter(),
                signalScorer = signalScorer,
                workspace = workspace,
                expectationEngine = expectationEngine,
                nowMs = { ports.nowMs() }
            )
            cognitiveEngineReference.set(engine)

            // Restore Friday's active intent against her stable individual ID.
            // Plans are deliberately rebuilt after restart against live capabilities.
            val goalContinuityStore = ai.friday.assistant.cognitive.seed.IndividualGoalContinuityStore(
                ports.storageDir.resolve("friday"),
                nowMs = { ports.nowMs() }
            )
            val goalContinuityLoad = goalContinuityStore.load(individual.identity.id)
            var persistGoalContinuity = true
            when (goalContinuityLoad) {
                ai.friday.assistant.cognitive.seed.GoalContinuityLoad.Empty -> Unit
                is ai.friday.assistant.cognitive.seed.GoalContinuityLoad.Restored -> {
                    val restored = goalContinuityLoad.continuity
                    engine.restoreGoalContinuity(restored.goal, restored.subgoals)
                }
                ai.friday.assistant.cognitive.seed.GoalContinuityLoad.IdentityMismatch -> {
                    persistGoalContinuity = false
                    android.util.Log.w(
                        "FridayContinuity",
                        "Preserving goal history because it belongs to a different individual identity."
                    )
                }
                is ai.friday.assistant.cognitive.seed.GoalContinuityLoad.Corrupt -> {
                    persistGoalContinuity = false
                    android.util.Log.e(
                        "FridayContinuity",
                        "Preserving unreadable goal history: ${goalContinuityLoad.reason}"
                    )
                }
            }
            if (persistGoalContinuity) {
                // Persist synchronously before a goal transition becomes visible
                // to the rest of Friday. A background StateFlow collector could
                // lose the final update if Android kills the process immediately
                // after the in-memory state change.
                engine.installGoalContinuityWriter { currentGoal, currentSubgoals ->
                    goalContinuityStore.save(
                        individual.identity.id,
                        currentGoal,
                        currentSubgoals
                    )
                }
            }

            // ── Unified Process Algorithm ──────────────────────────────────────
            // One adaptive event/organ fabric coordinates experience, cognition,
            // local expression and outcome learning for the same Friday individual.
            val processAlgorithm = UnifiedProcessAlgorithm(
                cognitiveReply = { request ->
                    engine.process(
                        userText = request.text,
                        sessionContext = request.sessionContext,
                        sendBlock = request.sendBlock,
                        interlocutor = request.interlocutor,
                        allowModelWake = request.allowLocalModelWake,
                        traceCorrelationId = request.traceCorrelationId
                    ).responseText
                },
                experienceObserver = modelFreeMind::observe,
                localExpression = modelFreeMind::respond,
                outcomeObserver = modelFreeMind::observeOutcome,
                nowNs = System::nanoTime,
                resourceSnapshotProvider = ports::resourceSnapshot,
                workloadOutcomeRecorder = { organ, succeeded, latencyMs ->
                    ports.recordWorkloadOutcome("upa:$organ", succeeded, latencyMs, 0L)
                },
                transitionObserver = { transition ->
                    // The live human-side process fabric reports organ failures
                    // to the same canonical surface observed by Friday's immune
                    // and recovery systems. Keep the report content-free: UPA's
                    // evidence contains only sanitized codes and stack coordinates.
                    if (!transition.success) {
                        failureSurface.report(
                            FailureReport(
                                subsystem = "PROCESS",
                                operation = "organ:${transition.organId}:${transition.event}",
                                severity = FailureSeverity.RECOVERABLE,
                                category = FailureCategory.INTERNAL,
                                message = "Process organ failed (${transition.evidence["failure_code"] ?: "UNKNOWN"})",
                                source = "UnifiedProcessAlgorithm",
                                recoverability = Recoverability.RECOVERABLE,
                                recoveryAction = RecoveryAction.FALLBACK,
                                relatedCapability = transition.event,
                                metadata = mapOf(
                                    "organId" to transition.organId.take(96),
                                    "processId" to transition.processId.toString()
                                )
                            )
                        )
                    }
                    ai.friday.assistant.diagnostics.FridayTurnDiagnostics.record(
                        exchangeId = transition.processId,
                        stage = ai.friday.assistant.diagnostics.TurnDiagnosticJournal.Stage.UPA_TRANSITION,
                        route = when (transition.organId) {
                            "cognition.integrator" -> ai.friday.assistant.diagnostics.TurnDiagnosticJournal.Route.MODEL
                            "cognition.resource_conservative", "expression.local" ->
                                ai.friday.assistant.diagnostics.TurnDiagnosticJournal.Route.MODEL_FREE
                            else -> ai.friday.assistant.diagnostics.TurnDiagnosticJournal.Route.UNKNOWN
                        },
                        outcome = if (transition.success) ai.friday.assistant.diagnostics.TurnDiagnosticJournal.Outcome.SUCCEEDED
                            else ai.friday.assistant.diagnostics.TurnDiagnosticJournal.Outcome.FAILED,
                        elapsedMs = transition.durationMs,
                        componentId = transition.organId,
                        failureCode = transition.evidence["failure_code"],
                        failureClass = transition.failureClass,
                        failureStack = transition.failureStack.take(4)
                    )
                }
            )

            // The predictive-state experiment is a real, optional organ on the
            // same production turn fabric. It sees only categorical situation
            // features and a pseudonymous person key; raw user text never enters
            // the expectation store. Predictions remain evidence-only.
            val expectationOrgan = ExpectationStateOrgan(
                    engine = expectationEngine,
                    isKnownPerson = { person ->
                        person == WorldModelService.USER_NODE_NAME ||
                            personRelationshipModel.isRegisteredPerson(person)
                    },
                    relationshipFeatures = { person ->
                        val relationship = personRelationshipModel.relationshipState(person)
                        mapOf(
                            "relationship_trust" to relationship.trustTier.name,
                            "relationship_stage" to relationship.trajectoryStage.name
                        )
                    },
                    defaultPerson = WorldModelService.USER_NODE_NAME
                )
            processAlgorithm.register(expectationOrgan)

            // ── The entry point ────────────────────────────────────────────────
            // Friday's single cognitive engine produces the reply. This layer
            // only schedules the turn, transports the input/output, and records
            // its trace; no legacy fixed-pass authority surrounds her reasoning.
            val pipeline = LatencyPipeline(
                dispatch = { block -> ports.runTurnWork(block) },
                scheduleDelayed = { ms, block -> ports.runLater(ms, block) },
                ackSpeak = { text -> ports.speakFastAck(text) },
                fullSpeak = { text ->
                    if (!ai.friday.assistant.latency.LatencyLayer.consumeStreamedReply(text)) {
                        ports.speakFullReply(text)
                    }
                },
                logTurn = { fromFriday, text -> ports.logTurn(fromFriday, text) },
                warmPrime = { ports.warmModel() },
                reactorSubmitted = { ports.onUserSubmitted() },
                reactorFastPathAck = { ports.onFastPathAck() },
                reactorFirstSegment = { ports.onFirstSegmentReady() },
                reactorUtteranceDone = { ports.onUtteranceCompleted() },
                bridgeSend = { text ->
                    try {
                        val listener = ai.friday.assistant.latency.LatencyLayer.modelGenerationListener()
                        if (listener != null) modelManager.send(text, listener) else modelManager.send(text)
                    } catch (t: Throwable) {
                        if (t is kotlinx.coroutines.CancellationException) throw t
                        ports.reportFailure(
                            FailureReport(
                                subsystem = "MODEL",
                                operation = "send",
                                severity = FailureSeverity.ERROR,
                                category = FailureCategory.MODEL,
                                message = "Model send threw while generating a reply",
                                source = "TurnPathAssembly",
                                cause = t.message,
                                recoverability = Recoverability.RETRYABLE,
                                recoveryAction = RecoveryAction.RETRY_WITH_BACKOFF
                            )
                        )
                    }
                },
                bridgeStatus = { modelManager.status.value },
                sessionContext = { ports.sessionContext() },
                nowMs = { ports.nowMs() },
                cognitiveEngine = engine,
                processAlgorithm = processAlgorithm,
                modelFreeReply = modelFreeMind::respond,
                modelAvailable = { ports.hasLanguageModel(modelManager) },
                experienceObserver = modelFreeMind::observe,
                outcomeObserver = modelFreeMind::observeOutcome,
                modelIdProvider = {
                    modelManager.lastNeuralModelId.value.takeIf {
                        modelManager.status.value.startsWith("ok (offline)")
                    }
                },
                traceCompletionObserver = { correlationId, outputText, modelId, durationMs, status ->
                    stores.turnTraceStore()?.complete(
                        correlationId = correlationId,
                        outputText = outputText,
                        modelId = modelId,
                        durationMs = durationMs,
                        status = status
                    )
                }
            )

            return TurnPathAssembly(
                workspace = workspace,
                failureSurface = failureSurface,
                graphStore = graphStore,
                embeddingProvider = embeddingProvider,
                retriever = retriever,
                signalScorer = signalScorer,
                worldModel = worldModel,
                userProfile = userProfile,
                mentalStateEstimator = mentalStateEstimator,
                emotionFusion = emotionFusion,
                selfModel = selfModel,
                personaTuner = personaTuner,
                identityContext = identityContext,
                personRelationshipModel = personRelationshipModel,
                confidentialityFirewall = confidentialityFirewall,
                capabilityRegistry = stores.capabilityRegistry(),
                capabilityFabric = capabilityFabric,
                capabilityEvidenceLedger = capabilityEvidenceLedger,
                capabilityRouter = capabilityRouter,
                fuzzyCommandResolver = fuzzyCommandResolver,
                capabilityMemoryIndex = capabilityMemoryIndex,
                cloudModelRouter = cloudModelRouter,
                builderCloudModelRouter = builderCloudModelRouter,
                dialectDetector = dialectDetector,
                continuityGate = continuityGate,
                changeLog = changeLog,
                continuityLaw = continuityLaw,
                replayCheck = replayCheck,
                memoryStore = memoryStore,
                backend = backend,
                resourceGovernor = resourceGovernor,
                modelManager = modelManager,
                cognitiveAdmissionPolicy = cognitiveAdmissionPolicy,
                anchorEngine = anchorEngine,
                engine = engine,
                individual = individual,
                processAlgorithm = processAlgorithm,
                expectationEngine = expectationEngine,
                expectationOrgan = expectationOrgan,
                pipeline = pipeline,
                ports = ports
            )
        }

        /**
         * Legacy local-model adapter retained for explicit tests/tools. The
         * Android production path uses ProcessIsolatedModelBackend instead.
         */
        fun localModelBackend(
            host: String = OLLAMA_HOST,
            model: String = RESIDENT_MODEL
        ): ModelBackend {
            val adapter = OllamaAdapter(null).apply {
                configure(ModelSource.Local(host), ProviderConfig(modelId = model))
            }
            return OllamaModelBackend(adapter)
        }
    }
}
