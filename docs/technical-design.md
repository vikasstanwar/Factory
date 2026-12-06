# Technical Design

**Product:** Weaving Factory Operations Platform
**Status:** Draft for the pilot.
**Product contract:** `docs/prd.md` and `docs/fsd.md`. This document does not add business rules.

## 1. Decisions

| Topic | Decision | Why |
| --- | --- | --- |
| Clients | Kotlin 2.4.20, Compose Multiplatform 1.13.0, Android API 26+ and iOS 16+ | One phone UI for Android and iOS, as requested |
| UI system | `docs/interface-design.md` | The placeholder theme in `App.kt` is not the design |
| Pilot store | SQLDelight 2.4.1 on SQLite, on device | The pilot has no server |
| Later store | PostgreSQL behind the same repository interfaces | Android reads SQLDelight and syncs those tables with the Aiven `factory` schema in the background. iOS still uses SQLDelight only |
| Later API | The REST shape in `doc/AGENTS.md` section 7 | Not built in the pilot. Use cases keep the same names so a server can mirror them |
| Web | Not in the pilot | A later client can call the same use cases |
| Money and quantity | Canonical decimal text plus a 3-letter currency code or a unit code | SQLDelight has no decimal column. Floating point is forbidden |
| Identity | Local users, hashed PIN, factory access rows | No identity server in the pilot. A worker record is not a sign-in |
| Wiring | Manual composition root in `shared` | One database and a short list of use cases |
| Tests | `kotlin.test` and the SQLDelight in-memory driver in `shared` | Rules must fail in the domain, not only in the UI |

`doc/AGENTS.md` suggested TypeScript, Next.js, and Prisma. That was a proposal. The mobile decision replaces it. The business invariants in that brief do not change.

The current code is a scaffold: sign-in, identity tables, a local password check, and a placeholder home. It is not a vertical slice. The next implementation follows `docs/fsd.md` and the task order in `specs/001-order-to-settlement/tasks.md`, corrected by the PRD where that task list dropped a role or a document.

## 2. Shape

```text
composeApp/     Phone UI. Compose. No SQL.
shared/         Domain use cases, repository interfaces, SQLDelight.
iosApp/         iOS host.
```

UI calls use cases. Use cases call repository interfaces and `FactoryGuard`. Only `shared/src/commonMain/kotlin/factory/ops/data/` implements repositories with SQLDelight. Android and iOS supply the SQLite driver.

A later PostgreSQL adapter implements the same interfaces from a server process. Screens are not rewritten to get there. The pilot does not include that process.

```text
Phone UI
  → use case (factory check, invariant, idempotency, audit)
    → repository interface
      → SQLDelight now
      → PostgreSQL adapter later
```

There is no microservice split. There is no mocked success on a production path.

## 3. Modules inside `shared`

| Package | Responsibility |
| --- | --- |
| `domain/identity` | Sign-in session, factory guard |
| `domain/catalog` | Parties, products, specifications, routes, units, rate cards, checklists |
| `domain/orders` | Customer orders, samples, release, closure |
| `domain/inventory` | Purchases, receipts, lots, movements, supplier bills |
| `domain/processing` | Vendor jobs and preparation beams |
| `domain/production` | Looms, assignments, output, adjustments |
| `domain/quality` | Inspection, rework, packing |
| `domain/dispatch` | Shipments, challans, customer bills |
| `domain/payroll` | Advances, earnings, settlements, payments |
| `domain/audit` | Append-only events |
| `data` | SQLDelight repositories and `AppGraph` |

Schema files live in `shared/src/commonMain/sqldelight/factory/ops/db/`. One file per area: `Identity.sq`, `Catalog.sq`, `Orders.sq`, `Inventory.sq`, `Processing.sq`, `Production.sq`, `Quality.sq`, `Dispatch.sq`, `Payroll.sq`, `Audit.sq`. `Identity.sq` already exists.

Identifiers are UUID text. Human references are unique per factory. Rows carry `created_at`, `created_by`, `updated_at`, `updated_by`, and integer `version` starting at 1. A write with a stale version fails.

## 4. Ledger

`stock_movement.quantity_signed` is a decimal string. Inbound is positive. Outbound is negative. Kind is exactly one of: `RECEIPT`, `ISSUE`, `TRANSFER`, `PROCESSING_SEND`, `PROCESSING_RETURN`, `CONSUMPTION`, `WASTE`, `RETURN`, `ADJUSTMENT`.

A transfer balances. A processing send is not also stored as a generic issue. Balance for a lot, location, owner, and unit is the sum of movements. There is no on-hand column to edit.

Receipts, dispatch confirmations, and payments store a unique idempotency key. A repeat returns the original result.

Issued bills and paid settlements are immutable. Void and pay corrections insert new rows.

## 5. Use cases and the later API

Pilot commands match `docs/fsd.md`. When a server exists, they map to the versioned routes in `doc/AGENTS.md` section 7 without renaming the business operation:

| Use case | Later route |
| --- | --- |
| Create and update orders | `POST/GET/PATCH /api/v1/orders` |
| Samples and approval | `POST /api/v1/orders/:id/samples`, `.../approve` |
| Purchases and receipts | `POST /api/v1/purchase-orders`, `.../receipts` |
| Lot ledger | `GET /api/v1/material-lots/:id/ledger` |
| Processing | `POST /api/v1/processing-jobs`, `.../send`, `.../receive` |
| Preparation and production | `POST /api/v1/preparation-jobs`, `.../production-jobs`, `.../assignments` |
| Output and approval | `POST /api/v1/production-entries`, `.../approve` |
| Inspection | `POST /api/v1/inspections`, `.../disposition` |
| Dispatch | `POST /api/v1/dispatches`, `.../confirm` |
| Pay | `POST /api/v1/pay-periods/:id/calculate`, `.../settlements/:id/approve`, `.../pay` |
| Reports | `GET /api/v1/reports/orders`, `material-reconciliation`, `production`, `worker-earnings` |

Every later write is authenticated, factory-scoped, validated, transactional, audited, and idempotent where the table above posts stock or money. Lists are paginated. Personal data is not exported in bulk.

The pilot implements these as in-process calls, with the same error codes as `docs/fsd.md` section 14.

Setup commands from WF-00 run before an order or a weaving job. They write catalog and machine rows. They do not post stock or money, and they do not invent a rate.

| Use case | Who | Result |
| --- | --- | --- |
| `RegisterRequestingParty` | Factory admin, owner | Party `kind = CUSTOMER`, status `ACTIVE` |
| `DeactivateRequestingParty` | Factory admin, owner | Status `INACTIVE`. Row kept |
| `RegisterLoom` | Factory admin, owner | One machine, loom number unique in the factory, status `AVAILABLE` |
| `SetLoomStatus` | Factory admin, owner | `AVAILABLE`, `DOWN`, or `RETIRED`. `RETIRED` refused while an allocation is open |
| `RegisterWorker` | Factory admin, owner | Party `kind = WORKER`, status `ACTIVE`. No PIN and no rate |
| `DeactivateWorker` | Factory admin, owner | Status `INACTIVE`. The worker cannot deactivate themselves |

`AllocateLoom` and `AssignWorker` accept only an `AVAILABLE` loom and an `ACTIVE` worker. The pickers are filled from these rows. A screen must not offer a free-text machine number or worker name, and it must not report success for a register call that the domain refused.

When a server exists, the same commands map to `POST /api/v1/parties`, `POST /api/v1/looms`, and `POST /api/v1/workers`, with status changes on `PATCH` of that record. Those routes are not built in the pilot.

## 6. Security

PINs are hashed. The database file is local to the app. Secrets are not committed. The pilot seed PINs are a development fixture and are not production credentials. A worker registered in WF-00 does not receive one.

Privileged actions (adjustment approval, settlement approval, closure exception, export) check a permission, not only a role name on the screen. Factory admin cannot grant system-admin permissions.

Document files, when attachments arrive in P1, are referenced and access-checked. They are not world-readable.

## 7. Tests

Each P0 slice adds a shared test that fails before the use case exists. The minimum set is the twelve scenarios in `docs/prd.md` section 6. UI tests prove navigation and that a refused action is visible. They do not replace the domain tests.

`./gradlew :shared:allTests` is the gate. A green run with no test sources does not count.

## 8. Build order

1. Foundation already started: Gradle, SQLDelight, sign-in, factory access. Finish the guard tests and replace the placeholder home with the shells in `docs/interface-design.md`.
2. Register requesting parties, looms, and workers (WF-00). Orders and weaving jobs depend on these rows.
3. Orders, specifications, and samples.
4. Purchases, receipts, supplier documents, ledger.
5. Processing and preparation.
6. Looms, assignments, daily output. Assignment uses registered looms and workers. It does not create them.
7. Inspection, finishing, packing.
8. Dispatch, challan, customer bill.
9. Rates, earnings, advances, settlement.
10. Reconciliation and closure.
11. Seed a representative factory and run the scenarios beside paper records.

Do not start a later stage by hard-coding a wastage percent, a rate, or a conversion.

## 9. Operations later

Dev, staging, and production stay separate once a server exists. The shared store's first version is `db/migrations/001_factory_schema.sql`, applied to the `factory` schema. The plan is `db/MIGRATION.md`. Android keeps SQLDelight on the phone so a menu tap does not wait on the network, and a background sync copies those tables to and from Aiven. iOS does not sync. Backups, RPO, RTO, and region are **TBD**. Do not claim a restore has been tested until it has.
