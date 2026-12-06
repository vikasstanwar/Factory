<!--
Sync Impact Report
- Version change: 1.0.0 → 1.0.1 (2026-12-03). Principle III no longer
  assigns other roles' work to the owner or the master.
- Modified principles: initial ratification (no prior titles)
- Added sections: Core Principles I–VII, Product and technology constraints, Delivery workflow, Governance
- Removed sections: none (placeholders replaced)
- Follow-up TODOs: none
- Stack note: doc/AGENTS.md suggests TypeScript and Next.js as a proposal.
  This constitution replaces that proposal with Kotlin Multiplatform for Android
  and iOS. Business rules in doc/AGENTS.md remain in force.
-->

# Factory Operations Constitution

## Core Principles

### I. Trace the order

Every feature MUST keep a customer purchase order traceable from enquiry and
sample approval through yarn receipt, preparation, weaving, inspection,
finishing, dispatch, material reconciliation, and worker settlement. A screen
or record that cannot name its source order, lot, or worker assignment is
incomplete. Order status is derived from line and stage facts. It MUST NOT be
overwritten by hand to skip a stage.

### II. Posted records are append-only

Inventory, approved production, issued bills, and paid settlements are ledgers.
The system MUST NOT edit or delete a posted quantity, a posted money amount, or
an approved output in place. Corrections are reversal or adjustment entries with
actor, reason, and timestamp. Receipts, dispatches, bill issues, and payments
MUST be idempotent: repeating the same request MUST NOT double stock, double
ship, or double pay. Quantities and money MUST use decimal values, never
floating point. Each movement has one physical meaning, an origin, a
destination, and a source document.

### III. Factory-scoped authority

A user acts only inside factories explicitly assigned to them. Cross-factory
reads and writes MUST fail. Stock-adjustment creator and approver MUST be
different people when both roles exist. The person who calculates a payout and
the person who approves it MUST be separable. A worker MUST NOT authorize their
own disputed output. Every override records reason, actor, and timestamp.
The first shells to build are Owner / Director and Weaving master / Executive.
Every other role in `docs/prd.md` keeps its own permissions and screens. The
owner MUST NOT absorb procurement, stores, dispatch, billing, or payroll. The
master MUST NOT absorb inspection unless the product route assigns that step.
Screens follow `docs/interface-design.md`.

### IV. No invented commercial rules

Rates, wastage tolerances, unit conversions, GSM limits, pricing formulas,
rounding, advance policy, and approval thresholds are configuration. The system
MUST NOT hard-code an interview example, including the illustrative 5% wastage
figure. Where a rule is still undecided, the operation that depends on it MUST
stay blocked or MUST read an explicit placeholder the owner has saved. Approved
specifications are versioned. Editing an approved spec creates a new version.
A sample-required line MUST NOT release production without an approved version
or a separately authorized exception.

### V. One shared mobile product

The product is a mobile-first application built once with Kotlin Multiplatform
and shipped to Android and iOS. Owner and master use the same application, with
navigation and actions limited by role. Layout, labels, units, and numeric entry
MUST be usable on a phone. A later web client MAY reuse the shared domain. It is
not part of the first release. Hindi labels and offline sync across devices are
undecided and MUST NOT be built as if they were confirmed. The on-device store
MUST work without a network.

### VI. Tested vertical slices

Each slice delivers schema, domain rules, permission checks, the mobile
interface for the roles that use it, automated tests, seed fixtures, and a
progress note. Tests MUST cover rejected transitions, idempotent retries,
decimal and unit mismatches, and cross-factory access. A slice is not done
while a critical write succeeds only in the interface and not in shared rules.
Agents MUST NOT claim tests passed unless they were executed.

### VII. Storage stays behind a boundary

The first release persists in an on-device relational database. PostgreSQL is
the intended later shared store and MUST NOT be required to run the first
release. User interface code MUST NOT issue database statements. Use cases
depend on repositories so the on-device store can be replaced or joined by a
server store without rewriting screens. The server API sketched in
`doc/AGENTS.md` is the later contract shape, not a first-release service.

## Product and technology constraints

- Kotlin Multiplatform, Compose Multiplatform, and SQLDelight on SQLite.
- Shared module for domain and persistence. Compose module for interface.
  Thin Android and iOS hosts.
- Modular monolith inside the app. No microservices, no IoT machine control,
  no automated fabric-image inspection, no statutory accounting, and no AI
  scheduling unless the owner explicitly expands scope.
- Operational bills (supplier bills and customer bills) are in scope. Full
  accounting ledgers, tax returns, and external accounting integrations are not.
- Secrets MUST NOT be committed. Dev, staging, and production configuration stay
  separate once a server exists. The first release has no server secrets.
- Sensitive worker data is limited to what payroll and assignment require.
  Exports of personal data require an authorized actor and an audit event.
- Common phone screens SHOULD complete a routine action in a few seconds on
  ordinary factory hardware. Measure that after a slice exists. Do not treat
  an unmeasured target as a pass.

## Delivery workflow

- Read `doc/AGENTS.md` and this constitution before editing application code.
- Spec Kit artifacts under `specs/` are the feature contract. When they
  disagree with an inferred detail in `doc/AGENTS.md`, the spec and this
  constitution win. Confirmed business invariants in `doc/AGENTS.md` still win
  over invention.
- Build in the order: foundation, customer order, production, material and
  supplier bills, quality, dispatch and customer bills, worker settlement,
  preparation and external processing, reconciliation.
- Keep `docs/decisions.md`, `docs/assumptions.md`, and `docs/progress.md`
  current once implementation starts. Record undecided business choices in
  `docs/open-questions.md`. Do not silently close them.
- After each slice, report files changed, flows that work, blockers, and the
  next smallest step.

## Governance

This constitution supersedes conflicting tool and stack suggestions, including
the TypeScript and Next.js proposal in `doc/AGENTS.md`. It does not supersede
confirmed business invariants in that document. Amendments change this file,
bump the version, and note the reason in the sync report before the change is
committed. MAJOR means a principle was removed or redefined. MINOR means a
principle or section was added. PATCH means wording only. Reviews of a slice
MUST check factory scope, append-only posted records, decimal money and
quantity, and the absence of hard-coded commercial rates. Complexity beyond the
shared module plus Compose client MUST be justified in the feature plan.

**Version**: 1.0.1 | **Ratified**: 2026-12-02 | **Last Amended**: 2026-12-03
