# Workflow inventory, part 1/2
Snapshot main 35e6cd8a079a2996505c9b3f8fe5bf12d2541542

## .github/workflows/analyze-device-logs.yml
Name: Analyze uploaded Friday and Shizuku device logs
Lines: 228; characters: 12734
Jobs: analyze
Top-level trigger/permission indicators: on:   push:     branches: [main]     paths:   workflow_dispatch:   contents: read   group: device-log-analysis-focused-pass   cancel-in-progress: false   analyze:     runs-on: ubuntu-latest     timeout-minutes: 5     steps:
Permissions: permissions:   contents: read

## .github/workflows/antigem-bridge-regression.yml
Name: AntiGem bridge regression
Lines: 70; characters: 2437
Jobs: focused-unit-test
Top-level trigger/permission indicators: on:   push:     branches: [main]     paths:   workflow_dispatch:   contents: read   group: antigem-bridge-regression   cancel-in-progress: false   focused-unit-test:     runs-on: ubuntu-latest     timeout-minutes: 30     steps:
Permissions: permissions:   contents: read

## .github/workflows/build.yml
Name: build
Lines: 1180; characters: 54424
Jobs: cancel-stale-runs, prepare-omniroute-android, debug-apk, jvm-unit-tests, jvm-test-results, android-emulator, full-source-audit, mainline-release-gate, report-failure, verified-debug-apk
Top-level trigger/permission indicators: on:   push:     branches: [ main ]     paths:   pull_request:   workflow_dispatch:     inputs:   group: friday-android-ci-${{ github.ref }}-${{ github.run_id }}   cancel-in-progress: false   cancel-stale-runs:     runs-on: ubuntu-latest
Permissions: permissions: {}

## .github/workflows/candidate-sandbox-contract.yml
Name: Friday build/lint-only candidate sandbox contract
Lines: 86; characters: 3557
Jobs: build-only-candidate-sandbox, verify-evidence
Top-level trigger/permission indicators: on:   push:     branches: [ main ]     paths:   contents: read   actions: read   group: friday-build-only-sandbox-contract-${{ github.sha }}   cancel-in-progress: true   build-only-candidate-sandbox:     name: Execute reusable exact-candidate build/lint sandbox     uses: ./.github/workflows/candidate-sandbox.yml     with:     permissions:   verify-evidence:     name: Verify uploaded build/lint sandbox provenance     needs: build-only-candidate-sandbox     runs-on: ubuntu-latest     permissions:     steps:
Permissions: permissions:   contents: read   actions: read

## .github/workflows/candidate-sandbox.yml
Name: Friday isolated candidate sandbox
Lines: 645; characters: 31555
Jobs: isolated-candidate-verification
Top-level trigger/permission indicators: on:   workflow_call:     inputs:   workflow_dispatch:     inputs:   contents: read   group: friday-candidate-sandbox-${{ inputs.task_id || github.run_id }}   cancel-in-progress: false   isolated-candidate-verification:     name: Build/lint-only Android candidate verification     runs-on: ubuntu-latest     timeout-minutes: 150     permissions:     steps:
Permissions: permissions:   contents: read

## .github/workflows/device-report.yml
Name: Friday device report archive
Lines: 106; characters: 4828
Jobs: archive-device-report
Top-level trigger/permission indicators: on:   issues:     types: [opened]   archive-device-report:     if: github.event.issue.user.login == 'mhw77655-hue' && startsWith(github.event.issue.title, '[Friday device report] ')     runs-on: ubuntu-latest     timeout-minutes: 5     permissions:     steps:
Permissions: permissions: {}

## .github/workflows/extract-1463-forensic-report.yml
Name: Extract Friday 1.0.1463 forensic report archive
Lines: 95; characters: 3724
Jobs: extract-and-validate
Top-level trigger/permission indicators: on:   push:     branches: [main]     paths:   contents: read   extract-and-validate:     runs-on: ubuntu-latest     timeout-minutes: 10     steps:
Permissions: permissions:   contents: read

## .github/workflows/formal.yml
Name: Friday formal contracts
Lines: 44; characters: 965
Jobs: lean-formal
Top-level trigger/permission indicators: on:   push:     branches: [ main ]     paths:   workflow_dispatch:   group: friday-formal-${{ github.ref }}   cancel-in-progress: true   lean-formal:     name: Lean 4 formal contract build     runs-on: ubuntu-latest     timeout-minutes: 30     permissions:     env:     steps:
Permissions: permissions: {}
