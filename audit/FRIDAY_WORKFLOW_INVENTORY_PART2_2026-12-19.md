# Workflow inventory, part 2/2
Snapshot main 35e6cd8a079a2996505c9b3f8fe5bf12d2541542

## .github/workflows/friday-identity-migration.yml
Name: One-time Friday identity migration
Lines: 142; characters: 5829
Jobs: migrate-and-verify
Top-level trigger/permission indicators: on:   push:     branches: [ main ]     paths:   group: friday-identity-migration   cancel-in-progress: false   migrate-and-verify:     runs-on: ubuntu-latest     timeout-minutes: 120     permissions:     env:     steps:
Permissions: permissions: {}

## .github/workflows/friday-live-control-v2.yml
Name: Friday Live Control v2
Lines: 38; characters: 969
Jobs: test
Top-level trigger/permission indicators: on:   push:     branches: [ main ]     paths:   pull_request:     paths:   contents: read   test:     runs-on: ubuntu-latest     timeout-minutes: 10     defaults:     steps:
Permissions: permissions:   contents: read

## .github/workflows/inspect-uploaded-screenshots.yml
Name: Inspect uploaded app screenshots
Lines: 99; characters: 4398
Jobs: extract
Top-level trigger/permission indicators: on:   push:     branches: [main]     paths:   workflow_dispatch:   contents: read   actions: write   group: inspect-uploaded-screenshots   cancel-in-progress: false   extract:     runs-on: ubuntu-latest     timeout-minutes: 20     steps:
Permissions: permissions:   contents: read   actions: write

## .github/workflows/opencode-builder.yml
Name: Friday OpenCode Builder
Lines: 557; characters: 27130
Jobs: agent, publish
Top-level trigger/permission indicators: on:   push:     branches: [main]     paths:   workflow_dispatch:     inputs:   group: friday-opencode-builder-global   cancel-in-progress: false   agent:     name: Isolated OpenCode coding agent     runs-on: ubuntu-latest     timeout-minutes: 45     permissions:     outputs:     steps:
Permissions: permissions: {}

## .github/workflows/rea-assimilation-contract.yml
Name: Friday REA assimilation contract
Lines: 33; characters: 878
Jobs: contract
Top-level trigger/permission indicators: on:   push:     branches: [main]     paths:   contents: read   group: friday-rea-assimilation   cancel-in-progress: true   contract:     runs-on: ubuntu-latest     steps:
Permissions: permissions:   contents: read

## .github/workflows/rea-investigation.yml
Name: Friday REA Android investigation
Lines: 155; characters: 6809
Jobs: rea-android-static-investigation
Top-level trigger/permission indicators: on:   push:     branches: [ main ]     paths:   workflow_dispatch:     inputs:   contents: read   group: friday-rea-android-${{ github.workflow }}-${{ github.event.pull_request.number || github.ref }}   cancel-in-progress: true   rea-android-static-investigation:     name: REA MCP static APK investigation     runs-on: ubuntu-latest     timeout-minutes: 45     steps:
Permissions: permissions:   contents: read

## .github/workflows/rea-neomas-investigation.yml
Name: Friday REA Neomas website investigation
Lines: 82; characters: 2625
Jobs: inspect-neomas
Top-level trigger/permission indicators: on:   push:     branches: [main]     paths:   workflow_dispatch:     inputs:   contents: read   group: friday-rea-neomas   cancel-in-progress: true   inspect-neomas:     name: Passively reverse-engineer the public Neomas website with REA     runs-on: ubuntu-latest     timeout-minutes: 30     steps:
Permissions: permissions:   contents: read

## .github/workflows/release.yml
Name: Friday signed release
Lines: 488; characters: 26378
Jobs: signed-release
Top-level trigger/permission indicators: on:   workflow_run:     workflows: ["build"]     types: [completed]     branches: [main]   workflow_dispatch:     inputs:   group: friday-signed-release-main   cancel-in-progress: false   signed-release:     if: >-     runs-on: ubuntu-latest     timeout-minutes: 90     permissions:     env:     steps:
Permissions: permissions: {}
