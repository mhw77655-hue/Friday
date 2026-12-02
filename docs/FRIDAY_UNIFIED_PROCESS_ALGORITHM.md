# Friday Unified Process Algorithm

Status: first production-integrated implementation slice; not a claim that the entire end-of-year programme is complete.

## Purpose

The Unified Process Algorithm (UPA) is Friday's adaptive coordination mechanism. It is not a desktop shell, UI compositor, operating system, second agent, or fixed cognitive pipeline. It routes process events to replaceable organs using their declared compatibility, contextual suitability, priority, and measured execution evidence.

The UPA must preserve one continuing Friday while allowing the mechanisms that serve her to be composed, replaced, reconfigured, and improved.

## Runtime boundary

The UPA implementation is pure Kotlin/JVM and has no Android, network, cloud, provider, or remote-service dependency. Production composition supplies local capabilities. The human process must remain complete when networking is physically unavailable.

A request may enable a local neural model only when the production host confirms that the backend is local/offline. The UPA does not contain a cloud route and does not make a cloud provider reachable from human conversation. Machine-side engineering may use network resources separately.

## Algorithm

Each process has a shared context and a bounded event queue.

1. Accept an event and create a process context with a unique correlation ID.
2. Find the currently registered organs that declare they can handle that event.
3. Score compatible organs using declared priority, contextual suitability, measured success/failure history, and observed latency.
4. Execute the selected organ and collect its evidence.
5. Enqueue the events emitted by that organ; the next work is therefore selected from the live event graph rather than from a hard-coded list of cognitive stages.
6. Stop at a terminal event, an explicit failure, cancellation, an unhandled event, or the transition budget.
7. Return a trace of the organs actually selected and their observed outcomes.

Open event identifiers allow future organs to introduce new event types without modifying the coordinator. Organ registration and removal do not replace Friday's identity or the UPA instance.

## Current production integration

The first production slice registers four local organs:

- `experience.capture`: records the incoming experience.
- `cognition.integrator`: invokes Friday's existing CognitiveEngine with the same shared memory, identity, emotional/social context, capability fabric, continuity gates and planning state.
- `expression.local`: uses Friday's existing local expression mechanism only when no local neural model is available.
- `learning.outcome`: records a delivered response as an observed outcome.

Both offline-cognitive and offline-neural turn routes enter through the UPA. For the neural route, the sender supplied by the composition is the existing human-side ModelManager backend; it must remain offline-only. Later reply delivery is fed back through the same UPA outcome organ.

The UPA does not replace CognitiveEngine, memory, emotional appraisal, Nano, Venom or Fabricator. It coordinates their process boundary and provides a replaceable event/organ fabric through which more of those mechanisms can be integrated over subsequent slices.

## Deliberate limitations

- The currently registered production organs are the initial integration set, not the final complete cognitive architecture.
- Current organ selection has measured feedback but only a small number of candidate organs per event. It is not yet a globally optimized scheduler.
- The existing local model-free expression mechanism is not a fluent neural language model. UPA integration does not magically solve offline language generation.
- Parallel independent-organ execution, durable process checkpoint/replay, cross-process resumption, resource-aware scheduling through Nano, and end-to-end evidence dashboards remain future implementation work.
- The current transition trace is returned to the caller; durable trace persistence and learning-based policy promotion need separate verified integration.

## Required next steps

1. Expand the live organ registry to include perception, emotional appraisal, memory retrieval/write-back, goal/agency, prediction, social reasoning, Nano resource selection, Venom host adaptation, Fabricator capability construction, voice and visual state.
2. Add typed shared evidence and provenance instead of relying only on string attributes.
3. Add bounded parallel execution for independent organs, explicit dependency/conflict declarations, cancellation propagation, and durable checkpoints.
4. Feed Nano's live host/resource evidence into organ selection without allowing resource optimization to override identity, permissions or correctness.
5. Persist traces and compare candidate policies against replayed scenarios before promotion.
6. Validate the same integrated process with all network interfaces disabled.

## Acceptance

A UPA class existing in source is not acceptance. The production conversation and objective paths must emit inspectable traces proving dynamic organ selection, correct context, real execution, outcome verification and learning. Failure, cancellation, unhandled events, and transition-budget exhaustion must remain explicit rather than being converted into success.
