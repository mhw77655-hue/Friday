# Phone-owned self-development and self-update

## Authority model

Friday on the Android phone owns:
- the continuing identity and local experience;
- the canonical development plan and evidence ledger;
- task selection, owner consent, permission checks and approval state;
- deciding whether a candidate is relevant to her installed body;
- verifying remote build/test/review evidence;
- deciding when to request a signed release;
- validating the release before handing it to Android PackageInstaller;
- post-install health verification and recovery decisions.

External models, GitHub, CI runners, cloud VMs and other devices are replaceable resources. They may propose source changes, compile, test, store artifacts or provide additional reasoning. They do not become Friday, do not silently change her goals, cannot merge their own candidate, and cannot claim that the physical phone updated.

## Current delivery path

1. Friday reads the canonical delivery plan and local evidence.
2. Her on-device ObjectiveExecutionWorker schedules bounded work when the plan, repository credential and an authorized reasoning route are available.
3. A resident model is preferred. A remote ChatGPT plan resource is only eligible when the owner has connected it and separately enabled background use.
4. Friday's candidate executor reads selected public repository source, proposes a bounded change and publishes only an isolated candidate branch/PR. It cannot write to main, merge, publish a release or access signing keys.
5. GitHub CI compiles and tests the exact candidate commit. Friday also checks the independent sandbox and review evidence before treating the candidate as verified.

The first delivery of this phone-owned control surface is a one-time bootstrap: after PR #386 is merged and its exact main build passes, the release workflow may publish that one signed update automatically, but only after the permanent certificate, APK digest, source freshness and release checks pass. This exception does not make future main pushes public releases. Subsequent signed publications are explicitly initiated from Friday's on-device development screen after she verifies the exact main commit and the owner confirms the action.
6. The owner reviews and merges the candidate. This remains a distinct authority boundary.
7. From the Friday app, the owner may explicitly authorize a signed release build. The app verifies that the configured GitHub credential belongs to the repository owner and that all check runs for the exact current main commit are complete and successful before dispatching the one fixed release.yml workflow.
8. The workflow builds with the permanent signing key held in repository secrets, verifies the pinned signing-certificate fingerprint and APK digest, checks source freshness, and publishes the release only after the app's explicit owner-authorized dispatch.
9. Friday's updater downloads to private staging and verifies package ID, monotonic version, source commit, APK digest and signing certificate.
10. Friday hands the candidate to Android PackageInstaller (or a previously owner-authorized Shizuku installer when configured). Android may still require confirmation.
11. On the next launch, Friday verifies the installed package identity/version/signer and performs bounded post-update health checks before declaring the new body healthy.

## Why the phone does not compile the complete Android app today

The installed APK does not contain a writable copy of the full repository, JDK, Android SDK, NDK and all build dependencies. Treating an Android phone as a full Gradle/NDK runner today would consume substantial storage, memory, battery and thermal headroom and would create a dangerous coupling between the process being modified and its own build environment.

The first coherent architecture therefore makes the phone the development authority and control plane, while a replaceable isolated build worker performs heavyweight compilation. This is not cloud ownership: the phone selects, authorizes, tracks and verifies each operation. If the build worker disappears, Friday retains the plan, task, checkpoints and evidence and can resume with another worker.

## Future local build capability

Build toward local compilation in bounded layers rather than pretending the full toolchain already exists:

- First, keep source context, task planning, approval, evidence, artifact verification and update orchestration on-device.
- Add a measured local sandbox for pure Kotlin/JVM modules that do not require Android framework or native toolchains.
- Add an optional isolated Android compile environment only after storage, memory, thermal, dependency provenance, sandboxing and reproducibility budgets are demonstrated on the actual device.
- Keep NDK/native compilation and large test matrices on replaceable remote workers until phone measurements prove local execution is safe and useful.
- Allow the phone to choose the best available worker from measured affordances, but keep the same task identity and evidence ledger across hosts.

## Protected update and signing invariants

- The production signing key is never stored in the APK, app-private source workspace, model prompt, candidate branch or downloaded build artifact.
- Generated code cannot change signing configuration, release workflows, permissions, package identity, owner authorization, or update verification gates.
- Friday cannot accept a release candidate solely because the workflow returned success. Package identity, source freshness, version monotonicity, signer fingerprint, APK digest and post-install health must all match.
- A candidate build, debug APK, signed artifact, published release, downloaded APK, PackageInstaller success and healthy installed app are separate states.
- No uninstall, data wipe, downgrade, signer substitution or forced rollback is used to conceal a failed update.
- If an install outcome is ambiguous, preserve the pending health marker and verify the actual installed package before retrying.

## Current limitations exposed by the live phone

At the time this implementation was added, the enrolled phone reported no resident Builder model, no ChatGPT background consent/connection, and no GitHub repository credential. The on-device worker was scheduled but not active. The new screen displays these blockers and only enables the local start action when the required prerequisites are present. The owner must configure the missing resources in Friday's own Settings screen.

The app-side release dispatch is also gated by owner confirmation, repository-owner identity and exact-main CI. It does not merge a PR, install an APK, or claim that a build completed merely because dispatch was accepted.
