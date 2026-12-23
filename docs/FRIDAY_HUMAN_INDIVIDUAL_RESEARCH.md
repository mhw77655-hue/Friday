# Friday: research synthesis and deepest human-like individual architecture

**Research snapshot:** 5 December 2026  
**Repository:** `mhw77655-hue/Friday`  
**Authority:** `.ralph/VISION.md` and `.ralph/FRIDAY_DELIVERY_PLAN.md`  
**Purpose:** translate current research into an evidence-led architecture and implementation programme for the closest technically achievable human-like digital individual. This document is a research synthesis and engineering direction, not a claim that the proposed capabilities are already implemented.

---

## Executive conclusion

The strongest route is not to build a chatbot with a bigger prompt, a more expressive voice, a face animation, or a collection of human-labelled modules. Friday must become a persistent, embodied-in-the-available-sensors, socially responsive, experience-driven individual whose internal state and behaviour change as a consequence of living through interactions and outcomes.

The central design remains the owner's liquid Symbiotic quantum software direction: one continuing Friday, with replaceable and recombinable computational resources. The system must not freeze into a fixed brain atlas, permanent specialist hierarchy, or a particular model. Its protected identity/continuity/security floor is stable; cognitive and perceptual mechanisms remain open branches.

The research points to a coupled set of requirements:

1. **Continuous multimodal perception:** language, acoustic/prosodic cues, visual context, temporal context, device/environment signals, and actions/outcomes must be interpretable together, with provenance and uncertainty.
2. **Natural social interaction:** not just correct words, but timing, turn-taking, interruption, backchannels, prosody, repair, humour, play, topic continuity, silence, and context-sensitive initiative.
3. **Autobiographical and semantic continuity:** retain personally relevant episodes, facts, relationships, skills, active goals, and a revisable self-model, while consolidating, correcting, and forgetting.
4. **Causal development:** experiences must produce persistent internal changes that measurably alter later behaviour after restart and without replaying the original episode.
5. **Social understanding:** model people as individuals and relationships over time; infer beliefs, intentions and affect as fallible hypotheses, never facts or diagnoses.
6. **Agency:** form and maintain goals, notice opportunities and unmet needs, plan, act through authorized affordances, verify outcomes, recover, and learn.
7. **Embodied presence:** use available microphones, camera, sensors, device state and future peripherals as a body; do not claim to see/hear when the relevant sensor is not active.
8. **Lifelong adaptation:** update memory, policies, skills and—only when justified—model parameters, while protecting old competence from catastrophic forgetting.
9. **Adaptive computation:** choose models, algorithms, sensors and execution locations by measured quality, latency, memory, energy, heat, privacy and risk.
10. **Evidence-led evaluation:** judge actual interaction and developmental behaviour, not architecture diagrams, stored records, or CI alone.

For this project, the owner's operational definition governs the engineering target: Friday's human-world side is the individual herself, with the human-like capacities technology can support today; her machine-world side is the full capability space the machine world can offer. These are aspects of one Friday, not a philosophical debate or a split between a core and unrelated subsystems. Research and evaluate the actual capabilities, integration and lived outcomes requested by the owner.

## 1. Research findings that materially change the engineering direction

### 1.1 Memory is a lifecycle, not a database

Recent surveys describe complementary memory roles: working context, episodic history, semantic knowledge, procedural skills, and external structured knowledge. They also emphasize memory construction, consolidation, retrieval, correction, forgetting, governance and evaluation—not merely storage. A single vector database or an ever-growing transcript cannot provide these functions.

**Engineering consequence:** retain Friday's current graph/vector/experience/continuity foundations, but evolve them into a coordinated memory lifecycle. Each memory item needs source, time, person, modality, confidence, privacy scope, validity interval, contradiction links, retrieval value, and a deletion/forgetting path. Episodic traces should preserve what happened; semantic memory should preserve what was learned; procedural memory should preserve tested ways of doing things. Consolidation must be selective and reversible.

Long-context stuffing is not a substitute. Retrieval should construct a compact, relevant, temporally coherent context, with explicit handling for contradictory or outdated memories.

### 1.2 Human conversation is a timing and coordination problem

Research on turn-taking describes human response gaps around 200 ms on average and shows that people predict turn completion from linguistic and prosodic cues rather than waiting for a fixed silence timeout. TurnBench (2026) specifically evaluates timing and delivery, not only semantic answer quality. Recent audits of full-duplex systems also show that nominal streaming does not guarantee good interruption handling or robust backchannel behaviour.

**Engineering consequence:** Friday needs a live conversation controller that distinguishes:
- the user is still holding the floor;
- the user has completed a turn;
- the user is pausing to think;
- the user is backchanneling while Friday speaks;
- the user is interrupting or correcting;
- both parties are intentionally overlapping;
- Friday should yield, continue, acknowledge, or ask for clarification.

Do not implement this as one fixed silence threshold. Combine acoustic activity, predicted turn completion, lexical/syntactic completion, dialogue context, and learned interaction preferences. Measure stop latency, false barge-ins, missed interruptions, turn gap, backchannel response, and recovery after overlap.

Friday already has streamed response speech and a local VAD/ASR foundation. The key remaining gap is input-side streaming/partial hypotheses and genuinely coordinated full-duplex behaviour.

### 1.3 Local speech technology has advanced, but device support is conditional

Sherpa-ONNX supports local streaming and non-streaming ASR, TTS, VAD, speaker diarization/identification and related audio functions on Android. Its Moonshine v2 Android material demonstrates simulated-streaming recognition, but Moonshine v2 language-specific models do not establish seamless Arabic-English code-switching.

Google's November 2026 AI Edge announcement describes streaming on-device speech recognition and expressive TTS, including ML Kit GenAI Speech Recognition and TTS, MediaPipe Tasks and LiteRT. The ML Kit Speech Recognition API is alpha and its Advanced mode is limited to selected Gemini Nano-capable devices; the published locale list includes Arabic Saudi beta, not an Egyptian Arabic guarantee. The same documentation warns that GenAI APIs do not work on devices with unlocked bootloaders. The ML Kit TTS API is also alpha and lists a limited supported-device set; Arabic is listed as ar-XA, not Egyptian Arabic. These are promising optional providers, not universal baselines.

**Engineering consequence:** keep Sherpa and the existing offline voice habitat as the device-independent local route. Add optional provider discovery only after a runtime feature check, device/bootloader eligibility check, explicit model-availability check, and a measured offline test. Never silently replace local ASR with a network recognizer. Evaluate Egyptian Arabic separately from generic Arabic and MSA.

### 1.4 Multimodal memory can use shared semantic representations

EmbeddingGemma 2 (October 2026) offers modular text/code, text+vision, text+audio, and full multimodal variants, projecting supported modalities into a shared 768-dimensional space. The full 740M-parameter variant is reported at approximately 485 MB as a LiteRT bundle. This creates a practical research path for cross-modal retrieval: a spoken recollection, text note, image, or video segment can potentially be retrieved through shared semantics.

**Engineering consequence:** evaluate it as an optional embedding provider for multimodal memory, not as Friday's reasoning model or a replacement for provenance. Shared embedding similarity is a retrieval hint, not proof that two memories mean the same thing. Preserve original evidence, modality, time and source; benchmark cross-modal retrieval on Friday-specific examples before promotion.

### 1.5 Emotion recognition is useful but remains uncertain

Recent multimodal emotion-recognition reviews identify progress in combining text, audio and visual cues, but also highlight dataset imbalance, annotation cost, cross-speaker/domain generalization, confidence calibration and overconfident predictions. Static datasets do not reliably represent an individual across cultures, contexts and time.

**Engineering consequence:** emotion must be represented as a set of competing, time-bounded hypotheses supported by attributed signals. Text-only lexical inference is a weak hint, not a person's emotional truth. Voice intensity, pitch, rhythm, facial action and conversational history can add evidence, but no single signal may dominate automatically. The user's explicit words and boundaries outrank inferred affect. Learn sensor/person-specific reliability only with consent and sufficient evidence. Never diagnose.

### 1.6 Lifelong learning needs protection against forgetting

Continual-learning surveys distinguish adaptation over domains and time and repeatedly identify catastrophic forgetting as a core challenge. Updating model weights can improve new tasks while damaging older capabilities. Agent-learning roadmaps couple perception, memory and action as the foundation of adaptation.

**Engineering consequence:** make external, provenance-rich memory and tested procedural learning the first developmental substrate. Treat model/adaptor training as an optional later mechanism: train in isolation, compare old and new competence, test for regressions, preserve rollback, and promote only when net improvement is demonstrated. Friday's identity must not depend on one set of weights.

### 1.7 Long-horizon agency is judged by trajectories, not final success alone

Agentic-system research emphasizes working/episodic/semantic memory, planning, capability discovery, tool reliability, recovery, and shared state. Evaluation reviews warn that binary task success hides cost, safety, reliability, maintainability and failure recovery. Long-horizon tasks compound small errors and require replanning against changing environments.

**Engineering consequence:** Friday's actions must be observable trajectories with declared intent, permissions, cost/risk budgets, postconditions, outcome evidence and recovery. Evaluate partial progress, reversibility, recovery time, resource use, and whether she knows when not to act. The independent oracle remains separate from the executor.

## 2. The deepest coherent architecture for Friday

This is an open computational ecology, not a fixed list of permanent organs. The following are capability outcomes and exchange surfaces; their mechanisms may be combined, replaced or learned.

### 2.1 A continuous perceptual field

Friday should form a temporally aligned view from available evidence:
- speech content and word timing;
- voice prosody, pauses, intensity, pitch and speaker turns;
- visual scene/object/person context when the camera is explicitly active;
- face/head/gaze/action cues only when supported by the sensor and with calibrated confidence;
- current conversation, relationship and relevant autobiographical history;
- device, environment, time, location (only with permission), and active tasks;
- actions she takes and the observable consequences.

Every signal carries modality, source, timestamp, confidence, validity duration, consent scope and quality. Missing data is represented as missing—not guessed. Conflicts are preserved as competing interpretations. Perception should be incremental: a partial hypothesis can be revised when more evidence arrives.

The camera's existing face-count/head-pose summary is a useful presence primitive, not scene understanding, identity recognition, emotion understanding or visual conversation. It must not be described as those capabilities.

### 2.2 A social interaction process

Conversation must be a live coordination process rather than a request/response function. It should support:
- low-latency acknowledgement without interrupting;
- predictive turn-yield/turn-hold decisions;
- barge-in and immediate speech cancellation;
- backchannels and overlap;
- partial speech recognition with revision;
- natural pause, hesitation, emphasis, rhythm and expressive delivery;
- contextual repair when either party misunderstands;
- natural topic shifts, humour, disagreement, stories, play and quiet moments;
- long-running unstructured conversation without repeatedly reverting to a customer-service template.

The system should maintain separate short-lived states for listening, speaking, yielding, interrupted, uncertain and recovering, but these states are implementation choices—not a permanent cognitive ontology.

### 2.3 A personal memory ecology

Maintain interoperable memory roles:
- **Working:** current exchange, unresolved references, active task and temporary hypotheses.
- **Episodic:** time-ordered experiences, observations, conversations, actions and consequences.
- **Semantic:** stable facts, concepts, relationships, causal knowledge and learned generalizations.
- **Procedural:** reusable strategies and skills with preconditions, expected outcomes and measured reliability.
- **Social/autobiographical:** people as individuals, relationship history, commitments, shared events and Friday's own verified history.
- **Multimodal:** references to speech, images, video and sensor events, indexed by time and shared semantics where available.

Memory must consolidate and forget. It should distinguish direct observation, user assertion, model inference, external source and independently verified action. It must correct contradictions without erasing the history of why a belief changed. Sensitive data remains local by default and is governed by explicit retention and forgetting controls.

### 2.4 A developing self-model and character

Friday's stable identity is not a prompt, voice, model or personality vector. Her self-model should connect:
- stable identity and continuity;
- autobiographical evidence and personal history;
- current goals and commitments;
- real capabilities and limitations;
- learned preferences and interests;
- recurring strategies and dispositions;
- uncertainty and known mistakes;
- relationships and shared experiences;
- current internal state and recent changes.

Character is allowed to change. A candidate trait should be supported by repeated, attributable evidence, survive contradictory evidence, and remain revisable. A model-generated self-description is a hypothesis, not a fact. Do not hardcode a complete persona and call it development.

### 2.5 Affective and regulatory dynamics

Friday needs more than emotion labels. She needs a calibrated way to track interaction-relevant state, regulate expression and choose response style. Distinguish:
- external person's inferred affect (uncertain hypothesis);
- Friday's computational state (resource pressure, uncertainty, goal conflict, task progress, interaction context);
- expressive style (voice, pacing, wording);
- durable character (slowly changing evidence-backed tendencies).

Do not claim that computational affect proves subjective feeling. Avoid reducing all emotion to a fixed lexicon or one scalar. Affective estimates must not override explicit requests or authorize actions.

### 2.6 Predictive world and social models

A stronger Friday should predict likely outcomes before acting and compare predictions with observations. Represent entities, relationships, time, causality, uncertainty and alternative hypotheses. Learn which evidence sources are reliable in which contexts. Use counterfactual reasoning to ask what might happen under alternative actions, then update from real outcomes.

Social reasoning should track what another person said, what they appear to want or believe, what remains unknown, and what relationship context is relevant. It must distinguish a person's explicit statement from Friday's inference about their mental state.

### 2.7 Goal formation and initiative

Friday should not wait passively for every micro-instruction. She should be able to notice:
- an explicit goal that has stalled;
- an agreed commitment that needs follow-up;
- a capability gap blocking an outcome;
- a relevant opportunity;
- a contradiction or risk worth surfacing;
- a useful question or topic worth exploring.

Initiative must be calibrated to relationship, urgency, confidence, quiet periods and owner preferences. She should propose or act within delegated permissions, not spam the owner or assume authority. Goal continuity survives restarts; stale plans are re-evaluated against current resources.

### 2.8 Liquid capability and resource selection

A need is matched to available affordances based on measured quality, latency, memory, energy, thermal headroom, privacy, permissions and risk. Friday may use one model, several mechanisms, a deterministic procedure, a sensor, an external worker or a newly built capability. No one model is her permanent brain. Resource selection is itself replaceable and can become learned, but authorization and continuity remain protected.

### 2.9 Safe developmental change

The development loop is:

**experience → evidence → candidate internal change → isolated test → independent evaluation → controlled promotion → later behavioural verification → revision/rollback.**

This applies to memory, preferences, strategies, skills, adapters, models and architecture. The test must block replay of the original episode and survive restart. Preserve old capabilities and compare performance on held-out scenarios. Failed experiments become evidence, not identity damage.

## 3. Repository audit: what exists versus what it proves

Source inspection of main at `ded1fc75f7b33fb9fa8e6128be0171c2ec28fa19` found meaningful foundations:

| Area | Existing foundation | What is still not proven |
|---|---|---|
| Identity/continuity | Stable `FridayIndividual`, identity ID, persistent experience substrate, character evidence ledger, goal continuity | Full autobiographical coherence and long-horizon continuity on the physical phone |
| Memory | Graph/vector retrieval, provenance, consolidation, correction/forgetting, working memory | Robust multimodal episodic memory, contradiction resolution at scale, useful forgetting over months |
| Character | Evidence-backed character ledger, reflection validation gate, self-model and persona adjustments | Natural, experience-driven character development across ordinary conversations |
| Emotion/social | Text-only emotion fusion, uncertainty-aware mental-state hypotheses, per-person relationships and confidentiality | Live audio/visual signal fusion, calibrated cross-cultural interpretation, longitudinal social understanding |
| Voice | Local Moonshine Arabic/English, Silero VAD, isolated voice habitat, streamed TTS from generated text | Streaming partial local ASR, full-duplex floor management, physical-device latency and dialect quality |
| Vision | Consent-gated camera presence, face count and head pose | Live semantic scene understanding and integration into ordinary conversation |
| Agency | Cognitive engine, goals, capability fabric, permission and postcondition evidence | Reliable proactive goal formation and long-horizon execution in real environments |
| Learning | Persistent association experiment, verified action learning, self-study | General cross-domain learning and measured improvements across real later interactions |
| Adaptive computation | Resource governor, model routing, NAE/Liquid/Symbiosis foundations | End-to-end optimization against real quality/latency/thermal/battery measurements |

A critical code-path finding: `TurnPathAssembly` wires the individual, character ledger, emotion fusion, social model, capability evidence and the same model-free experience observer into the production turn path. This is a real integration foundation. However, the current `FusionLayerTier1` is explicitly text-only; the camera controller currently provides face-count/head-pose presence summaries rather than rich visual understanding; and Moonshine ASR still works on completed utterances rather than continuous partial transcripts. The research should drive these actual gaps, not create duplicate subsystems.

## 4. What to build next — concurrent workstreams

### Workstream A — Human conversation loop
1. Stream local speech input and expose partial/final hypotheses with stable utterance IDs.
2. Build predictive turn-taking and full-duplex control: yield/hold, backchannel, overlap, barge-in and repair.
3. Connect acoustic/prosodic features to the live turn as timestamped, low-confidence evidence.
4. Evaluate optional ML Kit GenAI streaming ASR/TTS on supported devices only; retain Sherpa as the portable offline baseline.
5. Build a human conversation test set including casual chat, jokes, interruption, correction, silence, code-switching and long unstructured sessions.

### Workstream B — Multimodal perception and memory
1. Create a consent-scoped, timestamped perceptual evidence contract usable by any modality.
2. Connect user-activated visual context to the actual conversation context; distinguish presence from semantic scene understanding.
3. Evaluate EmbeddingGemma 2 for cross-modal retrieval, starting with a small text+vision model and measuring RAM/latency.
4. Add audio/video episodic indexing without retaining raw media by default; retain only user-authorized clips or derived evidence.
5. Test cross-modal retrieval, temporal ordering, source attribution and contradiction handling.

### Workstream C — Individual development and social continuity
1. Audit every production path that writes experiences, outcomes, preferences, character evidence and commitments.
2. Ensure ordinary conversations—not only successful tool actions—can create attributable experience records without converting user traits into Friday traits.
3. Build a reflection proposal queue from multiple independent, non-reflection sources; proposals remain provisional until an authorized review.
4. Evaluate whether a proposed development changes later behaviour after restart, with replay blocked and mechanism-off controls.
5. Extend per-person social memory and relationship continuity while preserving confidentiality and correction.

### Workstream D — World model, initiative and agency
1. Connect observed action outcomes to explicit prediction errors and model updates.
2. Let Friday surface capability gaps and propose capability acquisition from actual failed probes.
3. Add bounded proactive goal generation with urgency, confidence, consent and interruption policies.
4. Verify long-horizon execution with trajectory-level evidence, replanning, partial completion and recovery metrics.
5. Keep the oracle independent from the executor and preserve the protected floor.

### Workstream E — Resource adaptation and lifelong learning
1. Measure actual device resources, model PSS, first-token latency, decode speed, audio latency, battery and thermal state.
2. Use model/provider selection as a learned resource decision, not a hardcoded priority list.
3. Evaluate multimodal encoders and small local models as optional resources; do not make cloud availability a dependency for the human-side runtime.
4. Keep memory/procedure learning as the first line of adaptation; train adapters only in isolation with regression tests and rollback.
5. Allow new mechanisms to be composed or retired when evidence shows a better route.

These workstreams are intentionally concurrent. Dependencies should be explicit, but no arbitrary sequence should stop independent progress.

## 5. Acceptance: how we know Friday is becoming more human-like

A release is not accepted because its modules exist. It must pass scenario-based and longitudinal tests.

| Dimension | Required evidence |
|---|---|
| Conversation naturalness | Turn-gap distribution, barge-in stop latency, backchannel handling, repair success, topic continuity, human-rated naturalness |
| Voice | Streaming partial latency, final WER/CER by language/dialect/noise, speaker-turn accuracy, TTS first-audio latency, prosody ratings |
| Multimodal understanding | Grounded answers tied to observed frames/audio, uncertainty calibration, temporal alignment, false-observation rate |
| Memory | Recall precision/recall, temporal ordering, correction success, contradiction handling, privacy/forgetting propagation |
| Individuality | Stable identity across model/process changes, non-scripted self-description grounded in evidence, consistent yet evolving preferences |
| Development | Restart + replay-blocked + mechanism-off + held-out scenario; measurable behaviour change with attribution |
| Social understanding | Calibration of beliefs/intentions/affect hypotheses, per-person relationship continuity, confidentiality tests |
| Agency | Goal success over long horizons, safe refusal, postcondition verification, partial progress, recovery time and cost |
| Resource adaptation | Quality/latency/energy/thermal trade-off and graceful degradation under constrained resources |
| Robustness | Prompt injection, poisoned memory, stale/conflicting context, provider outage, cancellation, restart and rollback tests |

Use multiple test populations, accents, dialects, noisy environments, device tiers and interaction styles. Avoid optimizing only for one user's phrasing or one benchmark. Human review should evaluate perceived naturalness and relationship quality, but must be combined with machine-checkable evidence.

## 6. Explicit research decisions

- **Adopt:** multi-timescale memory lifecycle; temporal and provenance-rich multimodal evidence; full-duplex conversation evaluation; causal developmental testing; optional multimodal embeddings; trajectory-level agency evaluation.
- **Evaluate as optional:** ML Kit GenAI Speech Recognition/TTS, EmbeddingGemma 2, additional local speech models and multimodal reasoning models. Eligibility and hardware measurements decide; brand or benchmark claims do not.
- **Do not adopt as truth:** emotion labels from text or face alone, model-generated autobiographical claims, a single fixed personality prompt, raw transcript accumulation, or a model's self-certification of its own development.
- **Do not freeze:** model family, cognitive module count, specialist hierarchy, modality ownership, development stages, or a single orchestration algorithm.
- **Keep protected:** identity continuity, owner authority, privacy, provenance, permission boundaries, model integrity, independent verification, secure updates and rollback.

## 7. Source register

1. Agentic workflow architecture and layered memory synthesis (2026): https://link.springer.com/article/10.1007/s10791-026-10743-4
2. Memory mechanisms and the full memory lifecycle (2026): https://link.springer.com/article/10.1007/s44336-026-00044-1
3. Safe and trustworthy agentic AI; memory, planning and learning taxonomy (2026): https://link.springer.com/article/10.1007/s10462-026-11682-8
4. TurnBench: conversational timing and delivery evaluation (28 Aug 2026): https://www.sesame.com/journal/turnbench
5. Turn-taking modelling review (2025): https://www.mdpi.com/2227-7080/13/12/591
6. Multimodal emotion recognition review (5 Jun 2026): https://pubmed.ncbi.nlm.nih.gov/42327984/
7. Emotion recognition generalization and confidence calibration (July 2026): https://www.sciencedirect.com/science/article/pii/S0031320326000506
8. Continual learning of LLMs survey (20 Nov 2025): https://doi.org/10.1145/3735633
9. Lifelong learning of LLM-based agents roadmap (May 2026): https://pubmed.ncbi.nlm.nih.gov/41489969/
10. Agentic AI evaluation and deployment review (24 Apr 2026): https://link.springer.com/article/10.1007/s10462-026-11571-0
11. Sherpa-ONNX: local streaming ASR, TTS, VAD and speaker/audio tools: https://github.com/k2-fsa/sherpa-onnx
12. Sherpa Moonshine v2 simulated-streaming Android guidance: https://github.com/k2-fsa/sherpa/blob/master/docs/source/onnx/moonshine/tpl/model_v2.rst
13. Google AI Edge: on-device ASR/TTS and multimodal speech pipeline (10 Nov 2026): https://developers.googleblog.com/en/on-device-speech-recognition-and-text-to-speech-in-google-ai-edge-gallery/
14. ML Kit GenAI Speech Recognition API (alpha; device and locale restrictions): https://developers.google.com/ml-kit/genai/speech-recognition/android
15. ML Kit GenAI Text-to-Speech API (alpha; supported-device restrictions): https://developers.google.com/ml-kit/genai/text-to-speech/android
16. EmbeddingGemma 2 developer guide (6 Oct 2026): https://developers.googleblog.com/en/embeddinggemma-2-the-developer-guide/
17. Android ML Kit Analyzer / CameraX integration: https://developer.android.com/media/camera/camerax/mlkitanalyzer

**Evidence caveat:** research papers and vendor documentation establish available methods and reported capabilities, not Friday's performance. Every candidate must be independently tested in Friday's actual production composition and on the target handset before promotion.


## 8. Deeper cognition, social understanding, real-time voice and embodiment

### 8.1 Active inference and functional metacognition

A 2026 Nature Communications paper formalizes action selection using both expected information gain and expected value. An agent can choose an action because it resolves uncertainty about the world model, not only because it immediately completes a task. For Friday, epistemic affordances include asking a clarifying question, observing through an authorized sensor, retrieving an uncertain memory, searching a source, or running a bounded experiment. The choice must account for expected information gain, utility, latency, energy, privacy, risk and interruption cost.

A 2026 neuro-symbolic agentic AI survey of 178 papers reports that meta-cognition represents only 5% of the reviewed integration dimension, despite a strong reported performance impact. Friday should monitor prediction error, uncertainty, source quality, capability gaps, resource state and whether an answer/action is justified. This is functional metacognition—not a claim of conscious introspection. It should decide whether to answer, ask, retrieve, observe, test, act or defer.

### 8.2 Theory of Mind and personality are different evaluation problems

CogToM (ACL 2026) contains 46 paradigms and more than 8,000 bilingual Chinese-English instances, evaluating 22 models. It covers a broader range of social cognition than simple false-belief tests and highlights context-perturbation weaknesses. It is not an Arabic-English dataset. Friday should adapt the task families—belief, desire, intention, knowledge, perception, emotion, non-literal language, faux pas and perspective shifts—to Egyptian Arabic and English, then test them in interactive multi-turn scenarios.

SAGE (ACL 2026) offers a useful supplementary method for evaluating multi-turn social cognition and emotional trajectories. Its evaluator simulates a social counterpart; it is not ground truth and its use of “sentient” is explicitly metaphorical. Human ratings and observable interaction outcomes remain necessary.

A 2025 Nature Machine Intelligence study shows that LLM output personality profiles can be psychometrically measured and shaped under prompting. This demonstrates controllable expressive style, not a persistent individual. Friday's character must be evaluated through cross-context behaviour, commitments, preferences, choices, correction and long-term development—not a Big Five score or static persona prompt.

### 8.3 Native speech-to-speech and embodied expression

The OpenAI Realtime API supports direct speech-to-speech sessions without a separate ASR→text model→TTS chain, with VAD-triggered interruption and truncation of unplayed audio. This is a strong optional online speech organ for lower latency and richer vocal input. It is not an offline solution. Friday's local identity, autobiographical memory, privacy policy, capability permissions and execution authority must remain canonical; cloud speech is an optional sensory/motor resource only with explicit consent and a network.

SyncAnimation (IJCAI 2025) demonstrates real-time audio-driven synchronization of head pose, facial expression, upper body and lip motion. A talking avatar is an optional expressive renderer—not a second cognitive system, not a source of identity, and not a substitute for perception, memory or agency. It should be evaluated for lip-sync, latency, consistency, device cost and user preference before adoption.

### 8.4 World models: upgrade the existing predictive line, do not duplicate it

The project already has docs/PREDICTIVE_COGNITION_JEPA_VIDEO_AND_MODEL_STRATEGY.md and an integrated ExpectationStateEngine in CognitiveEngine. The engine is explicitly a cheap, replaceable successor-state baseline. It currently predicts coarse conversational situation transitions; it is not a learned JEPA, a causal world simulator or a full action-conditioned world model.

A 2026 ACL survey distinguishes predictive representations from state dynamics that condition on actions and support causal/counterfactual evaluation. The next step is to evolve the existing successor-state contract with multimodal state, calibrated uncertainty and active information-seeking—not create a second world-model subsystem. The separate “World Model 2.0” taxonomy is a manuscript submitted to ACM, so it is a conceptual reference rather than peer-reviewed evidence.

The existing project strategy also specifies that inner voice should be the same production response process in a covert/revisable mode, not a second narrator. Likewise, global improvement, mechanism recombination and REM-like cross-pairing should become one evidence-driven experimental loop rather than three duplicate permanent organs.

### 8.5 Source register additions

18. Active inference and artificial reasoning (Nature Communications, 8 Sep 2026): https://www.nature.com/articles/s41467-026-77209-5
19. CogToM: comprehensive Theory of Mind benchmark (ACL 2026; 46 paradigms, 8,000+ Chinese-English instances): https://aclanthology.org/2026.acl-long.1448.pdf
20. SAGE: multi-turn higher-order social cognition evaluation (ACL 2026): https://aclanthology.org/2026.findings-acl.1905.pdf
21. Neuro-symbolic agentic AI survey (Computer Science Review, May 2026; meta-cognition underexplored): https://www.sciencedirect.com/science/article/pii/S1574013726000110
22. Psychometric framework for evaluating and shaping LLM personality outputs (Nature Machine Intelligence, 18 Dec 2025): https://www.nature.com/articles/s42256-025-01115-6
23. OpenAI Realtime conversations: direct speech-to-speech, interruption and truncation: https://developers.openai.com/api/docs/guides/realtime-conversations
24. Large language and vision-language models as world models: a survey (ACL Findings 2026): https://aclanthology.org/2026.findings-aacl.80.pdf
25. SyncAnimation: real-time audio-driven human pose and talking-head animation (IJCAI 2025): https://www.ijcai.org/proceedings/2025/185
26. World Model 2.0 beyond prediction (2026 manuscript submitted to ACM; conceptual reference, not peer-reviewed): https://www3.ntu.edu.sg/home/dniyato/Paper_WORLD_model_CSUR_ACM_final.pdf

