# AGENTS.md — Weaving Factory Operations Platform

> **Purpose:** Executable product and engineering instructions for an AI coding agent building a weaving factory operations application. **Status:** Draft / discovery-dependent. Based on the previously developed BRD/TDD interpretation of a Hindi weaving-supervisor interview. The original transcript is not accessible in this workspace at generation time. Do **not** represent inferred details as interview-confirmed facts. **Primary objective:** Trace an order from enquiry and sample approval through yarn receipt, preparation, weaving, inspection, finishing, dispatch, material reconciliation and worker settlement.

## 0\. Agent operating contract

1. Read this file before editing code. Inspect the existing repository and follow its established conventions; do not replace an existing stack without approval.  
2. Before implementation, create `docs/decisions.md`, `docs/assumptions.md`, and `docs/progress.md`. Record all unresolved business choices, implementation decisions and progress.  
3. Treat **CONFIRMED** as information supported by the earlier BRD/TDD summary, **PROPOSED** as a software design recommendation, and **TBD** as requiring supervisor/owner validation. No numeric rate, wastage tolerance, pricing formula, machine capacity, GSM limit or approval threshold is universally fixed.  
4. Build in vertical slices. For each slice deliver database migration, server validation, API, permission checks, UI, automated tests, seed fixtures and documentation.  
5. Never silently invent business rules. For TBD choices, implement configurable values with explicit placeholders or block affected operations pending configuration.  
6. Prefer a modular monolith, transactional relational database and responsive mobile-first UI. Use existing repo framework; if empty, propose stack and obtain approval before irreversible setup. Suggested default: TypeScript, React/Next.js, PostgreSQL, Prisma/Drizzle, Zod, and Playwright/Vitest; this is **PROPOSED**, not a business requirement.  
7. No mocked success responses in production paths. No hard-coded financial figures. No destructive edits to posted stock, approved production, or paid settlements; use reversal/correction entries.  
8. At the end of each task: run tests/lint/typecheck, report files changed, working flows, outstanding blockers and next smallest step. Do not claim tests passed unless executed.  
9. Keep API contracts, DB schema and UI synchronized. Add test cases for rejected transitions and cross-factory access.  
10. Do not implement IoT machine control, automated fabric image inspection, statutory accounting or AI scheduling in MVP without explicit approval.

## 1\. Product boundaries and source confidence

**Business process described in prior BRD/TDD:** customer order → sample iterations/approval where applicable → yarn purchase/customer-supplied receipt → optional dyeing/external processing → warping/beam and pre-weaving preparation → loom and artisan allocation → daily weaving production → quality/rework → optional finishing/stitching/packing → partial/full dispatch → yarn/order reconciliation → worker payment and closure.

**Variations:** factories may use different loom types and outsource different operations; packing may happen outside the weaving factory. Support configurable routes and external transfers. Interview references worker notebooks, weekly settlement and a 5% wastage *example*; none is a universal policy. Technical terms (taan/warping, beam, reed/denting, hank/cone) require validation.

**Explicitly TBD:** exact factory routing, units/conversions, product specs, GSM/size tolerances, customer-supplied yarn ownership, dyeing losses, pricing and overhead formulas, worker rates and rounding, advance/deduction policy, dispute/approval matrix, invoice/accounting integration, language/offline requirements and order-closure exceptions.

## 2\. Roles and responsibility matrix

| Role | Creates / operates | Approves / controls | Access scope |
| :---- | :---- | :---- | :---- |
| Owner / management | Policies, factories, business reports | Exceptional rates, adjustments, policy changes | All authorized factories |
| Customer/order coordinator | Customers, orders, specs, sample feedback | Order confirmation; capture customer approval evidence | Assigned orders/factories |
| Sample/design coordinator | Sample versions and submissions | Cannot self-declare customer approval without evidence | Assigned orders |
| Procurement | Yarn POs and supplier terms | Purchasing within configured limits | Assigned factories |
| Storekeeper | Receipts, lots, issues, returns | Cannot approve own stock adjustments | Assigned stores |
| External processing coordinator | Dyeing/preparation send and return | Vendor quantity reconciliation | Assigned jobs |
| Production supervisor | The weaving master's floor work and the quality inspector's production collection | Either role when that person is absent | Assigned factory |
| Weaving master/supervisor | Jobs, loom allocation, worker assignment, production review | Daily output confirmation/corrections | Assigned factory |
| Artisan/worker | View work; report/confirm output if enabled | No approval of own disputed earnings | Own assignments |
| Quality inspector | Inspection, defects, rework requests | Hold/release as policy permits | Assigned factory |
| Finishing/packing operator | Finishing, tagging, packing, external handoffs | Stage completion | Assigned jobs |
| Dispatch clerk | Shipments, challans, transport refs | Cannot ship held stock | Assigned factory |
| Accounts/payroll | Earnings, advances, settlements, payments | Separate approval of payouts | Financial scope |
| Factory admin | Local workers, machines, shifts | Local configuration only | Own factory |
| System admin | Identity, permissions, backups | Privileged technical operations | Explicitly granted |

**Segregation of duties:** Stock adjustment creator ≠ approver; payment calculator ≠ payment approver when roles permit; a worker cannot authorize their own disputed output. Every override requires reason, actor and timestamp.

## 3\. Required workflow and acceptance rules

### WF-01 Customer order and sample

- Order contains customer, dates, order lines, product, quantity+UOM, approved spec version, optional design attachment, delivery requirements, rate basis and factory.  
- Recurring product may use existing approved specification if policy permits. New product may require iterative sample versions, feedback and final customer approval.  
- **Invariant:** Sample-required line cannot release production without approved version or separately authorized exception. Editing approved spec creates a new version.  
- **Acceptance:** A revised sample keeps full history; unapproved order is blocked.

### WF-02 Procurement and stock receipt

- PO records supplier, yarn specification/count/colour/form, quantities+UOM, price, expected date and source/ownership.  
- Support partial receipts, lots, supplier documents, receipt variance and customer-supplied stock where applicable.  
- **Invariant:** Each receipt generates an idempotent posted stock movement; quantity and UOM must be explicit.  
- **Acceptance:** Two receipts against one PO reconcile exactly; duplicate retry does not double stock.

### WF-03 Processing and preparation

- Create external dyeing or preparation jobs; track vendor, lots sent, expected return, actual return, loss and charge.  
- Warping/beam preparation consumes/allocates yarn and produces a traceable prepared lot/beam; configurable subsequent tasks.  
- **Invariant:** No stock disappears during outsourced transfer; every movement has origin/destination and source document.  
- **Acceptance:** Partial vendor return and outstanding balance are visible; losses require disposition.

### WF-04 Loom planning and production

- Model factory, machine/loom, type, status, availability, job, worker assignment and effective rate card.  
- Production entry records job, worker, machine, shift/date, good/rejected/rework quantities and UOM; supervisor confirms output.  
- **Invariant:** No overlapping machine reservation unless explicit override. Approved output corrections create auditable adjustments.  
- **Acceptance:** Supervisor sees daily output and machine utilization by order and worker.

### WF-05 Quality, finishing and packing

- Configurable inspection checklist: size/quantity, optional weight/GSM/colour and defect classification as product requires.  
- Track inspected, accepted, held, rejected, rework and released quantities without double-counting.  
- Required downstream operations may include finishing, leveling, stitching, tagging and packing, internally or externally.  
- **Invariant:** Only released quantity may be packed/dispatched; rework completion does not create duplicate original output.  
- **Acceptance:** Held fabric cannot dispatch; reinspection can release accepted quantity.

### WF-06 Dispatch and closure

- Support multiple shipments, challan/invoice references, lot/package detail, transporter, shipping charges and handover proof.  
- Reconcile ordered, produced, inspected, accepted, packed, dispatched and outstanding quantities.  
- **Invariant:** Dispatched \<= released and available; closure requires required reconciliations or recorded approval exception.  
- **Acceptance:** Two partial shipments reduce available balance accurately.

### WF-07 Worker settlement

- Calculate earnings from approved output and effective-dated worker/job rate; support per-piece and configured area-based basis.  
- Include pay period, advances, deductions, disputes, adjustments, gross/net and payment reference.  
- **Invariant:** Unapproved/disputed output cannot silently become payable; paid settlements are immutable and adjusted by separate transactions.  
- **Acceptance:** Repeat calculation is idempotent; advances affect net but do not change gross earnings.

## 4\. MVP scope and priority

**P0 (must build in order):** authentication \+ factory-scoped RBAC; master data; orders/spec/sample; PO and stock ledger; processing/preparation; jobs/machine-worker assignments; daily production; quality; dispatch; worker settlement; audit trail; order and material dashboards.

**P1:** costing (estimated vs actual), richer reporting, alerts, attachments and exports; add earlier only where a P0 flow requires them (e.g., sample approval evidence).

**P2:** accounting integrations, external messaging, offline synchronization, barcode/QR hardware and advanced optimization.

## 5\. Domain entities and relationships

Use UUID or equivalent stable identifiers; unique human-readable reference numbers per factory/business; created\_at/by, updated\_at/by, version, status; use `numeric/decimal`, not float, for quantities and money.

| Aggregate | Key fields / relationships |
| :---- | :---- |
| Factory, Location | factory code, warehouse/workstation; access boundary |
| User, Role, Permission, UserFactoryAccess | RBAC and factory assignment |
| Customer, Supplier, Worker | identity, status, contacts (restrict sensitive worker data) |
| Product, ProductSpecVersion, OperationRoute | dimensions, construction, colour, UOM, checklist, versioned ordered steps |
| CustomerOrder, OrderLine | customer, due date, quantity, UOM, rate, approved spec and route |
| Sample, SampleVersion, SampleApproval | order line, revision, feedback, approval evidence |
| PurchaseOrder, POLine, GoodsReceipt, ReceiptLine | supplier, yarn specs, partial receipt, lot references |
| MaterialLot, StockMovement | yarn spec, owner, location, signed movements, source reference |
| ProcessingJob, ProcessingDispatch, ProcessingReceipt | vendor, send/return lots, loss, charges |
| PreparationJob, Beam/PreparedLot | input lot allocations, output and process losses |
| Machine, MachineAllocation, WorkerAssignment | type, availability, job, worker, effective rate |
| ProductionJob, ProductionEntry | order line, route step, shift/date, output, approval status |
| Inspection, InspectionMeasurement, Defect, ReworkJob | inspected/released/held/rejected quantities |
| OperationExecution, PackingUnit | downstream step and completion/pack quantities |
| Dispatch, DispatchLine | released lot, quantity, shipping references |
| RateCard, WorkerEarningLine, Advance, Settlement, Payment | effective rate, approved output, period, deductions, payout |
| CostEntry, Attachment, AuditEvent, ApprovalEvent | expense categories, evidence, immutable history |

**Relationships:** Order 1:N lines; line 1:N samples and jobs; PO line 1:N receipts; lot 1:N movements; job 1:N production entries; production/lot 1:N inspections; worker 1:N earning lines; settlement 1:N earning lines; dispatch 1:N lines. Include foreign keys, indexes for order/status/factory/date, unique idempotency keys and referential checks.

## 6\. Accounting and quantity invariants

- Inventory is ledger-driven; never edit an on-hand total directly. A movement represents exactly one physical action. Transfers are balanced and correlated; never double-count an issue and a processing dispatch.  
- Balance by material lot, location, ownership and UOM: `opening + inbound - outbound = closing`. Classify receipt, issue, transfer, processing send/return, consumption, waste, return and adjustment.  
- No generic kg ↔ piece, metres ↔ square-feet conversion. Define product-specific conversion tables only after sign-off.  
- Track ordered, woven, inspected, accepted, reworked, rejected, packed and dispatched separately; do not assume these equal one another.  
- Worker gross earnings \= sum(approved payable quantity × effective rate) using rate-basis-specific conversion/rounding rules; net \= gross \+ approved adjustments − advances − deductions. The rounding rule is TBD.  
- Cost categories: yarn, dyeing, preparation, weaving labour, finishing, packing, transport, electricity/overhead and other. Margin formula and overhead allocation TBD; do not hard-code interview examples.  
- Wastage tolerance configurable per product/process/customer/factory; **5% is only an illustrative figure** and must not be used as a default.  
- All approvals/posted transactions are server-enforced, not UI-only.

## 7\. Suggested API contract (REST, versioned)

- `POST /api/v1/orders`, `GET /api/v1/orders`, `GET /api/v1/orders/:id`, `PATCH /api/v1/orders/:id`  
- `POST /api/v1/orders/:id/samples`, `POST /api/v1/samples/:id/versions`, `POST /api/v1/sample-versions/:id/approve`  
- `POST /api/v1/purchase-orders`, `POST /api/v1/purchase-orders/:id/receipts`  
- `GET /api/v1/material-lots/:id/ledger`, `POST /api/v1/stock-movements` (permission-gated)  
- `POST /api/v1/processing-jobs`, `POST /api/v1/processing-jobs/:id/send`, `POST /api/v1/processing-jobs/:id/receive`  
- `POST /api/v1/preparation-jobs`, `POST /api/v1/production-jobs`, `POST /api/v1/production-jobs/:id/assignments`  
- `POST /api/v1/production-entries`, `POST /api/v1/production-entries/:id/approve`  
- `POST /api/v1/inspections`, `POST /api/v1/inspections/:id/disposition`  
- `POST /api/v1/dispatches`, `POST /api/v1/dispatches/:id/confirm`  
- `POST /api/v1/pay-periods/:id/calculate`, `POST /api/v1/settlements/:id/approve`, `POST /api/v1/settlements/:id/pay`  
- `GET /api/v1/reports/orders`, `/reports/material-reconciliation`, `/reports/production`, `/reports/worker-earnings`

Every write endpoint: authenticated actor, factory-scope authorization, validated payload, concurrency/version guard where relevant, database transaction, audit event and stable error format. Receipt/dispatch/payment POSTs use idempotency keys. Pagination/filtering on lists; no unrestricted PII export.

## 8\. UI screens / navigation

1. Dashboard: active/overdue orders, blockers, material shortage, quality holds, machine assignments, settlement exceptions.  
2. Masters: factories, locations, machines, workers, customers, suppliers, products, rate cards, UOM, routes and quality templates.  
3. Orders: list/detail, line specifications, sample history and approvals, progress timeline, cost/quantity summary.  
4. Procurement and Stores: POs, receipts, lot ledger, issues/returns, vendor sends and reconciliations.  
5. Preparation: warping/beam jobs, vendor processing and material availability.  
6. Production: machine calendar/board, worker assignment, quick daily entry, approval queue.  
7. Quality and Finishing: inspection forms, holds, rework, released lots and packing.  
8. Dispatch: released inventory picker, partial dispatch, challan and transport details.  
9. Worker Payments: earning ledger, advances, disputes, period settlements, approvals.  
10. Reports and Admin: order control tower, yarn reconciliation, output by machine/worker, rejects, costs, users/roles, audit logs.

**UX:** Mobile-first, simple labels, date/shift defaults, rapid numeric entry, prominent units, searchable dropdowns, visible statuses. Hindi/bilingual labels and offline mode are TBD; design for future localization.

## 9\. Workflow state machines

- Order: `DRAFT → CONFIRMED → [SAMPLE_PENDING] → READY → IN_PRODUCTION → QUALITY_FINISHING → PARTIALLY_DISPATCHED → DISPATCHED → RECONCILIATION_PENDING → CLOSED` plus `ON_HOLD/CANCELLED` with controlled transitions.  
- Sample: `DRAFT → SUBMITTED → FEEDBACK/REVISION_REQUIRED → RESUBMITTED → APPROVED/REJECTED`.  
- Job: `PLANNED → MATERIAL_READY → SCHEDULED → IN_PROGRESS → AWAITING_INSPECTION → [REWORK] → ACCEPTED → COMPLETED`.  
- Inspection: `PENDING → ACCEPTED/HELD/REWORK_REQUIRED/REJECTED/EXCEPTION_APPROVED`.  
- Settlement: `OPEN → CALCULATED → REVIEWED → APPROVED → PAID`; disputed lines separately flagged.

Model optional states/routes explicitly. Server decides allowed transitions; UI displays available actions. An order status may be derived from its lines, not blindly manually overwritten.

## 10\. Security, operations and NFRs

- Secure authentication; RBAC with per-factory scoping; least privilege. Privileged MFA where supported.  
- TLS, encrypted backups, restricted document access, signed URLs if using object storage, audit of exports.  
- Immutable audit trail for sensitive changes: entity, action, before/after, reason, actor, timestamp.  
- Backups and tested restores; RPO/RTO, retention and hosting region TBD.  
- Server-side validation, DB constraints, transactional writes, safe retries, optimistic concurrency.  
- Target responsive common screens (illustrative \<3s under normal load; validate after sizing).  
- Never assume constant factory connectivity. Evaluate offline capture before committing to architecture.  
- Separate dev/staging/prod; migrations and seeds reproducible; secrets never committed.

## 11\. Delivery plan — agent execution order

### Phase 0 — Discover and design

- Inspect repository and create architecture decision record.  
- Build `docs/open-questions.md` with unresolved terminology, units, rate policies, factory routing, wastage, quality, approvals, integrations, connectivity and devices.  
- Draw domain ERD and workflow diagram; propose user stories and screen map.  
- **Gate:** Do not hard-code TBD business rules.

### Phase 1 — Foundation

- Scaffold only if repository empty and stack approved.  
- Auth, RBAC, factory access, DB migrations, masters, audit and basic dashboard shell.  
- **Gate:** Unauthorized cross-factory reads/writes fail tests.

### Phase 2 — Order to material

- Orders, versioned specs, sample approvals, POs, receipts, stock ledger and processing transfers.  
- **Gate:** Test sample block, partial receipt, duplicate request and stock balance.

### Phase 3 — Production to dispatch

- Preparation, jobs, machine/worker assignment, production, quality, rework, finishing, packing and partial dispatch.  
- **Gate:** No double-booked machine, no dispatch of held stock, accurate partial dispatch.

### Phase 4 — Settlement and control

- Effective rates, worker earnings, advances, disputes, settlement approvals; order and yarn reconciliation dashboards.  
- **Gate:** Exact expected test totals, no double payment, complete audit history.

### Phase 5 — Pilot readiness

- Seed representative factory, user roles, machines, order scenarios; UAT scripts; export/import, backup/restore and operational runbook.  
- Parallel-run against actual paper records for agreed cycles; document variances and business sign-off.

## 12\. Automated acceptance scenarios (minimum)

Use named integration/E2E tests:

1. New product: submit sample, revise twice, block production, approve final version, release job.  
2. Recurring product: existing approved spec allows permitted direct planning.  
3. PO partial receipt in two lots; stock ledger balances; idempotent duplicate POST.  
4. Dyeing vendor send/partial return; outstanding vendor-held quantity and loss recorded.  
5. Two machine assignments overlap; reject conflict unless authorized exception.  
6. Worker submits output; supervisor corrects with reason; original history preserved.  
7. Failed inspection blocks dispatch; rework and reinspection release quantity without double-count.  
8. Two dispatches against one order; remaining released stock correct; overship rejected.  
9. Settlement computes approved earnings, excludes disputes, applies advance and requires approval; repeat calculation/payment cannot duplicate.  
10. Closure blocked on unresolved stock/quantity reconciliation; exception requires permission and reason.  
11. Cross-factory access forbidden; all critical writes audited.  
12. Numeric precision and UOM mismatch tests; invalid unit conversions rejected.

## 13\. Expected repository artifacts

```
AGENTS.md
README.md
docs/
  architecture.md
  domain-model.md
  workflow.md
  roles-permissions.md
  api-contract.md
  decisions.md
  assumptions.md
  open-questions.md
  progress.md
  uat-scenarios.md
  deployment-runbook.md
src/  (or existing framework's conventions)
tests/
db/migrations/  (or framework-specific migration directory)
```

For every completed feature, update `docs/progress.md` with status, implemented endpoints/screens, tests run, known limitations and next step.

## 14\. Definition of done

A feature is done only if its schema and migration, permission model, validation, API, usable UI, unit/integration tests, audit behavior and docs are complete. A release is done only after representative end-to-end scenarios pass, opening inventory reconciles, backups are restorable, UAT is signed off by each pilot role and unresolved TBD decisions are documented.

## 15\. First instruction for a coding agent

> Read `AGENTS.md`, inspect the current repository, and produce a concise implementation plan with a proposed stack (only if no stack exists), entity model, prioritized vertical slices and an explicit list of business decisions needing confirmation. Then implement **Phase 1 foundation** only. Do not assume the interview established exact wastage, rates, conversions or approval thresholds. Show tests and changed files after each slice.