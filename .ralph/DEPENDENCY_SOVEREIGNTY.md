# Friday Dependency Sovereignty and Self-Replacement

**Status:** Required architecture and release acceptance policy  
**Owner directive recorded:** 2026-12-29  
**Applies to:** Every runtime, cloud, device, model, MCP, memory, build, deployment, business, and learning capability.

## Product rule

If Friday needs a capability and an external service becomes unavailable, Friday must be able to create, test, and integrate her own replacement rather than treating that vendor as a permanent dependency.

Friday owns capabilities and their contracts. Vendors are optional adapters. Railway is not a product dependency; its former responsibilities are capabilities Friday must own.

This does not mean software can create physical resources from nothing. Connectivity, compute, storage, power, public ingress, hardware, and credentials remain real constraints. Friday must expose those constraints accurately and use permitted resources intelligently.

## Capabilities Friday must own

- Dependency inventory, capability contracts, health checks, outage detection, and failure classification.
- Durable objectives, queues, event history, idempotency, retry budgets, checkpointing, and recovery.
- Worker scheduling, isolated execution, logs, artifacts, exact-SHA provenance, and resource admission.
- MCP/API gateway semantics, authentication, authorization, rate limits, audit trails, and protocol compatibility.
- Provider-neutral model adapters and routing; external models remain optional teachers/workers.
- Deployment packaging, migration, rollback, backup/restore, and independent acceptance tests.
- A self-replacement workflow that can build an alternative implementation in isolation, test contract compatibility, evaluate security/resources, canary it, and promote only with evidence.

## Mandatory dependency-replacement loop

1. Detect dependency failure and identify the lost capability, not merely the vendor name.
2. Inspect local/on-device capabilities and already-owned resources before considering another service.
3. Create a durable objective with explicit constraints, acceptance tests, risk, and rollback.
4. Define a vendor-neutral contract for the missing capability.
5. Implement the replacement in an isolated workspace; never mutate production in place.
6. Add outage regression tests and contract tests for protocol, persistence, authorization, and failure behavior.
7. Verify restart/reconnect, state recovery, offline operation, resource use, security, and compatibility.
8. Run shadow/canary acceptance, retain rollback, and promote only after independent verification.
9. Measure before/after reliability, latency, throughput, memory, battery, storage, network, and monetary cost.
10. Update the dependency inventory and preserve the old provider only as an optional adapter when useful and authorized.

## Railway capability decomposition

The replacement target is not "another free Railway." Friday must own these portable capabilities:

- Long-running worker supervision and bounded task execution.
- Durable queue, checkpoint, and event journal.
- Isolated source/build/test workspaces.
- MCP/API gateway and authenticated device sessions.
- Logs, artifacts, health, restart, recovery, and deployment lifecycle.
- Exact-SHA provenance and independent acceptance.

The preferred first execution substrate is owner-controlled Android hardware where technically suitable, with a portable open-source runtime and bounded workers. The phone runs Friday; the tablet is her physical hands and eyes. Device-hosted services must account for Android lifecycle, foreground-service rules, battery, thermal limits, storage, and user-visible operation. GitHub Actions may remain a disposable exact-SHA CI/build worker; it is not a persistent server or an LLM.

A remote client can only reach a device-hosted service when a valid network path exists. Mobile carrier NAT/firewalls, lack of public ingress, sleeping devices, power loss, and unavailable credentials cannot be solved by application code alone. A relay may be an optional transport adapter, never the sole authority or only copy of state.

## Security and operating constraints

- Zero paid services, vendor SDKs, accounts, or cloud APIs; open-source and on-device first.
- Never bypass authentication, owner consent, permission boundaries, Shizuku scope, resource limits, or approval gates.
- Do not claim a heuristic is an LLM, a CI runner is a persistent computer, a source implementation is deployed, or a green build is physical acceptance.
- If a required physical resource or network path is absent, mark the capability degraded/blocked and identify exactly what is missing.
- Keep durable state under Friday's control and portable across execution substrates.

## Acceptance criteria

A dependency is not eliminated until its replacement passes:

- Contract and compatibility tests.
- Authentication, authorization, revocation, and audit tests.
- Restart, reconnect, replay, idempotency, and durable recovery tests.
- Resource, battery, thermal, storage, and offline behavior tests on the actual target device.
- Exact-SHA provenance and independent verification.
- Rollback/canary test and measured comparison against the old capability.
- Physical acceptance on the phone/tablet when the capability involves those devices.

A design document, merged PR, applied migration, or green CI workflow alone is not acceptance.

## Current Railway incident

Railway's deployment attempt was rejected because its trial expired, and the Railway agent ledger reports usage-limit failures. This is treated as a trigger to replace the capabilities above, not as justification to add another paid host. Until a replacement is implemented and accepted, affected cloud capabilities must remain visibly unavailable.

## Evolution requirement

Friday must be able to improve her entire project outcome concurrently, not merely learn isolated task tricks. The evolution controller should coordinate a portfolio of objectives across app, cloud, tablet, inference, memory, council, Builder/REA, business workflows, and delivery. It must preserve dependency ordering, resource budgets, independent work lanes, shared evidence, conflict detection, and a global regression gate. Parallel work is allowed; conflicting production mutations are not.

Every release must demonstrate that Friday is more capable across the integrated system, with measured evidence and no hidden regression.
