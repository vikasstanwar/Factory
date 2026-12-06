# Implementation Plan: Order to Settlement

**Branch**: `main` (feature directory `specs/001-order-to-settlement`; no git extension created a feature branch) | **Date**: 2026-12-02 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/001-order-to-settlement/spec.md`

**Note**: This template is filled in by the `/speckit-plan` command; its definition describes the execution workflow.

## Summary

Each role in `docs/fsd.md` performs its own step of the order-to-settlement loop. Owner and weaving master are the first shells; procurement, stores, processing, preparation, inspection, finishing, dispatch, and accounts keep their own screens. The pilot is one Kotlin Multiplatform app for Android and iOS, with Compose Multiplatform screens styled by `docs/interface-design.md`, and an on-device SQLDelight database. Domain use cases enforce factory scope, segregation of duties, decimal quantities, idempotent posting, and append-only corrections. PostgreSQL and a web client stay behind the repository boundary for a later release.

## Technical Context

**Language/Version**: Kotlin 2.4.20

**Primary Dependencies**: Compose Multiplatform 1.13.0, SQLDelight 2.4.1, kotlinx-coroutines and kotlinx-serialization at versions compatible with Kotlin 2.4.20, JetBrains Navigation-Compose for multiplatform

**Storage**: SQLDelight on SQLite, on device. Repository interfaces so PostgreSQL can be added later. No server in this release.

**Testing**: kotlin.test plus the SQLDelight in-memory driver in `shared` common tests. Android Compose UI tests for the owner and master shells.

**Target Platform**: Android phones (minSdk 26) and iOS phones (iOS 16+)

**Project Type**: Mobile app (Kotlin Multiplatform)

**Performance Goals**: Owner confirms a one-line order in under 3 minutes. Master records one output in under 60 seconds. Routine screens complete a local read or write in well under 3 seconds on a current mid-range phone.

**Constraints**: No network required. No float for money or quantity. No hard-coded rates or wastage. Posted rows are append-only. Factory scope on every command. English strings in resources.

**Scale/Scope**: One pilot factory on one device. Owner and master shells first, then the other role shells in `docs/interface-design.md`. About 20 phone screens. WF-00 registers requesting parties, looms, and workers before orders and weaving jobs. No phone-to-phone sync in this release. Offline capture remains undecided. Currency is configuration, not a hard-coded code.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Gate | Result |
| --- | --- | --- |
| I. Trace the order | Stories run from customer order to close | Pass |
| II. Posted records are append-only | Movements, bills, output, and pay insert corrections; idempotency keys on receipt, dispatch, and payment | Pass |
| III. Factory-scoped authority | `actor_id` and `factory_id` on every command; each role keeps its own commands and shell | Pass |
| IV. No invented commercial rules | Missing rate, conversion, or rounding returns `RULE_UNCONFIGURED` | Pass |
| V. One shared mobile product | Compose Multiplatform, Android and iOS hosts, no web app in this release | Pass |
| VI. Tested vertical slices | Shared tests per story, including rejected transitions | Pass |
| VII. Storage behind a boundary | SQLDelight only inside `shared` data implementations | Pass |

Post-design re-check: use cases, screen contract, and data model keep the same gates. No violation to justify.

## Project Structure

### Documentation (this feature)

```text
specs/001-order-to-settlement/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── use-cases.md
│   └── screens.md
└── tasks.md
```

### Source Code (repository root)

```text
gradle/libs.versions.toml
settings.gradle.kts
build.gradle.kts

shared/
├── src/commonMain/kotlin/factory/ops/domain/
├── src/commonMain/kotlin/factory/ops/data/
├── src/commonMain/sqldelight/factory/ops/db/
├── src/commonTest/kotlin/factory/ops/
├── src/androidMain/
└── src/iosMain/

composeApp/
├── src/commonMain/kotlin/factory/ops/ui/
├── src/androidMain/
├── src/iosMain/
└── src/androidInstrumentedTest/

iosApp/

docs/
├── decisions.md
├── assumptions.md
├── open-questions.md
└── progress.md
```

**Structure Decision**: `shared` holds domain types, use cases, and SQLDelight. `composeApp` holds phone UI and the Android host. `iosApp` is the Xcode host. UI depends on use cases. Use cases depend on repository interfaces. Only `factory/ops/data` implements those interfaces with SQLDelight.

## Complexity Tracking

No constitution violations.
