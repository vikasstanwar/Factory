# Decisions

## 2026-12-02 — Initial mobile architecture

**Status:** APPROVED FOR PILOT — confirmed 2026-12-02; validate before production rollout.

The pilot application is a Kotlin Multiplatform mobile app, with Compose Multiplatform UI and an on-device SQLDelight/SQLite database. Android targets API 26+ and iOS targets iOS 16+.

The first release is offline-first for one pilot factory on one device. There is no server, web client, or phone-to-phone sync in this release. Repository interfaces keep storage replaceable by a later server-backed implementation.

Domain commands enforce factory scope, append-only corrections, decimal amounts and quantities, idempotency for posted operations, and configurable business rules.

## 2026-12-02 — Android build compatibility

Compose Multiplatform 1.13.0 requires Android Gradle Plugin 9.1.0 and Android API 37. Until the Android Kotlin Multiplatform plugin replaces the established KMP configuration, `android.builtInKotlin=false` and `android.newDsl=false` retain compatibility with the Kotlin Multiplatform plugin.

## 2026-12-03 — Setup records before an order

**Status:** ACCEPTED.

Requesting parties, looms, and workers are registered before a manufacturing order or a weaving job. The factory admin and the owner register all three from a setup tile menu. The order coordinator does not. The weaving master assigns existing records and does not create them. A worker row is not a sign-in, and none of the three rows stores a rate. A weaving job is created on the loom board only when the party, the loom, and the worker already qualify. The steps are WF-00 in `docs/fsd.md`.

## 2026-12-03 — Product documents

**Status:** ACCEPTED.

`docs/prd.md`, `docs/fsd.md`, `docs/technical-design.md`, and `docs/interface-design.md` are the product contract derived from `doc/AGENTS.md`. They replace the earlier narrowing that gave every operational job to the owner and the master. The phone UI follows the interface document and the `factory-interface` skill, not the teal placeholder in `App.kt`.

## 2026-12-02 — Source confidence

The process descriptions in `doc/AGENTS.md` and `specs/001-order-to-settlement/` are a design baseline, not evidence that every factory uses those exact terms or rules. Unresolved business rules remain configurable or blocked until signed off.
