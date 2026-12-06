# Tasks: Order to Settlement

**Input**: Design documents from `/specs/001-order-to-settlement/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Tests**: Included. `doc/AGENTS.md` and spec FR-020 require repeatable acceptance checks for rejected transitions, retries, unit mismatches, and cross-factory access. Write the listed test so it fails, then implement until it passes. Do not mock a successful post.

**Organization**: Tasks are grouped by user story so each story can be implemented and tested on its own.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1–US9). US9 is the setup story and comes before US1 in the build order.
- Include exact file paths in descriptions

## Path Conventions

- Shared domain and SQLDelight: `shared/src/commonMain/`
- Shared tests: `shared/src/commonTest/kotlin/factory/ops/`
- Phone UI: `composeApp/src/commonMain/kotlin/factory/ops/ui/`
- Android host: `composeApp/src/androidMain/`
- iOS host: `iosApp/`

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Gradle project for one Android and iOS app

- [X] T001 Create the Gradle settings, root build, and version catalog pinning Kotlin 2.4.20, Compose Multiplatform 1.13.0, and SQLDelight 2.4.1 in `settings.gradle.kts`, `build.gradle.kts`, and `gradle/libs.versions.toml`
- [X] T002 Create the shared Kotlin Multiplatform module for Android (minSdk 26) and iOS (16+) in `shared/build.gradle.kts`
- [X] T003 Create the Compose Multiplatform application module and Android host in `composeApp/build.gradle.kts` and `composeApp/src/androidMain/`
- [X] T004 Create the iOS host that launches the shared Compose entry in `iosApp/`
- [X] T005 [P] Add ktlint to the root build in `build.gradle.kts`
- [X] T006 [P] Record the stack decision, the assumptions in `specs/001-order-to-settlement/spec.md`, and the undecided rates, wastage, conversions, rounding, Hindi labels, and phone-to-phone sync in `docs/decisions.md`, `docs/assumptions.md`, `docs/open-questions.md`, and `docs/progress.md`
- [X] T007 [P] Point `README.md` at `specs/001-order-to-settlement/spec.md`, the plan, and the Android and iOS run commands

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Identity, decimal quantities, audit, and the two shells. No story work starts before this phase.

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [ ] T008 Implement canonical decimal money that rejects floating point and requires `currency_code` of exactly 3 letters in `shared/src/commonMain/kotlin/factory/ops/domain/money/DecimalAmount.kt`
- [ ] T009 Implement `Quantity` with required amount and required `uom_code`, and reject any conversion that is not `SIGNED_OFF`, in `shared/src/commonMain/kotlin/factory/ops/domain/uom/Quantity.kt`
- [ ] T010 Define the stable errors `UNAUTHENTICATED`, `FORBIDDEN_FACTORY`, `SAMPLE_REQUIRED`, `LOOM_CONFLICT`, `UNIT_REJECTED`, `OVERSHIP`, `HELD`, `IDEMPOTENT_REPLAY`, `RECONCILIATION_OPEN`, `RULE_UNCONFIGURED`, `VERSION_CONFLICT`, and `IMMUTABLE` in `shared/src/commonMain/kotlin/factory/ops/domain/common/DomainError.kt`
- [ ] T011 Create factory, user, role, permission, and user-factory access tables (`login_name` unique, access unique on user + factory + role, factory `code` unique, status `ACTIVE` or `INACTIVE`) in `shared/src/commonMain/sqldelight/factory/ops/db/Identity.sq`
- [ ] T012 Create append-only `audit_event` (entity, action, before, after, reason, actor, time) in `shared/src/commonMain/sqldelight/factory/ops/db/Audit.sq`
- [ ] T013 Create catalog tables for parties, products, specification versions, routes, units, signed-off conversions, rate cards, and inspection templates in `shared/src/commonMain/sqldelight/factory/ops/db/Catalog.sq`. Specification `version_number` is unique per product. Approved specification rows are not updated. Rate card `basis` is `PER_PIECE` or `AREA`.
- [ ] T014 [P] Write the failing cross-factory test in `shared/src/commonTest/kotlin/factory/ops/identity/FactoryScopeTest.kt`: a user of factory A cannot read or write factory B
- [ ] T015 [P] Write the failing decimal and unit test in `shared/src/commonTest/kotlin/factory/ops/uom/QuantityTest.kt`: missing unit rejected, unsigned kg-to-piece conversion rejected, float money rejected
- [ ] T016 Implement hashed local sign-in in `shared/src/commonMain/kotlin/factory/ops/data/auth/LocalAuth.kt`
- [ ] T017 Implement factory-scoped access checks in `shared/src/commonMain/kotlin/factory/ops/domain/identity/FactoryGuard.kt` so `FactoryScopeTest` passes
- [ ] T018 Implement insert-only audit writes in `shared/src/commonMain/kotlin/factory/ops/data/audit/AuditWriter.kt`
- [ ] T019 Add Android and iOS SQLDelight drivers in `shared/src/androidMain/kotlin/factory/ops/data/DriverFactory.kt` and `shared/src/iosMain/kotlin/factory/ops/data/DriverFactory.kt`
- [ ] T020 Wire repositories and guards in `shared/src/commonMain/kotlin/factory/ops/data/AppGraph.kt`
- [ ] T021 Seed one factory and one user for each role in `docs/prd.md`, plus one customer, one worker, and one loom, with no rate, no currency default, and no wastage percent, in `shared/src/commonMain/kotlin/factory/ops/data/seed/PilotSeed.kt`
- [ ] T022 Build sign-in plus the owner and master shells from `docs/interface-design.md` in `composeApp/src/commonMain/kotlin/factory/ops/ui/AppRoot.kt` and `composeApp/src/commonMain/kotlin/factory/ops/ui/shell/RoleShell.kt`. Other role shells use the same scaffold when their story starts.
- [ ] T023 Put English copy in `composeApp/src/commonMain/composeResources/values/strings.xml`
- [ ] T024 [P] Build the remaining catalog screens for products, units, and rate cards in `composeApp/src/commonMain/kotlin/factory/ops/ui/admin/MastersScreen.kt`. Requesting parties, looms, and workers are US9, not this screen.

**Checkpoint**: Owner and master can sign in on a phone. Cross-factory access fails the test. Story work can start.

---

## Phase 2b: User Story 9 - Register requesting parties, looms, and workers (Priority: P1)

**Goal**: The factory admin and the owner can add a requesting party, a loom, and a worker from a setup tile menu. The order coordinator cannot. The master can only assign records that already exist. No rate and no sign-in are created.

**Independent Test**: The nine acceptance scenarios in spec User Story 9.

### Tests for User Story 9

- [X] T074 [P] [US9] Write the failing setup tests in `shared/src/commonTest/kotlin/factory/ops/catalog/RegisterFloorTest.kt` for duplicate party name, inactive party refused on a new order, duplicate loom number, retire refused while an allocation is open, down or retired loom refused, inactive worker refused, no rate and no user row on a worker, and order coordinator refused for a party, a loom, or a worker

### Implementation for User Story 9

- [X] T075 [US9] Implement `RegisterRequestingParty` and `DeactivateRequestingParty` in `shared/src/commonMain/kotlin/factory/ops/domain/catalog/PartyService.kt`
- [X] T076 [US9] Implement `RegisterLoom` and `SetLoomStatus` in `shared/src/commonMain/kotlin/factory/ops/domain/production/LoomService.kt`. `RETIRED` fails while an allocation on that loom is open
- [X] T077 [US9] Implement `RegisterWorker` and `DeactivateWorker` in `shared/src/commonMain/kotlin/factory/ops/domain/catalog/PartyService.kt`. Do not insert a user or a PIN. Do not store a rate
- [X] T078 [P] [US9] Build the requesting-party list and add screen for the factory admin and the owner in `composeApp/src/commonMain/kotlin/factory/ops/ui/orders/PartiesScreen.kt`
- [X] T079 [P] [US9] Build the loom register and the worker register for the factory admin and the owner in `composeApp/src/commonMain/kotlin/factory/ops/ui/admin/LoomsScreen.kt` and `composeApp/src/commonMain/kotlin/factory/ops/ui/admin/WorkersScreen.kt`
- [X] T080 [US9] Limit the master loom board pickers to registered `AVAILABLE` looms and `ACTIVE` workers in `composeApp/src/commonMain/kotlin/factory/ops/ui/master/LoomBoardScreen.kt`. No free-text name or loom number

**Checkpoint**: A party, a loom, and a worker can be added by the roles in WF-00, and the master cannot invent one while assigning a job.

---

## Phase 3: User Story 1 - Record a customer purchase order (Priority: P1) 🎯 MVP

**Goal**: The order coordinator records a customer order for an active requesting party, keeps sample revisions, and cannot plan a sample-required line until it is approved or an exception is recorded. The party comes from User Story 9.

**Independent Test**: Revise a sample twice and confirm planning stays blocked. Approve the latest version and confirm planning opens. A repeat product with an approved specification can be planned without a new sample. A draft order cannot be scheduled.

### Tests for User Story 1

- [ ] T025 [P] [US1] Write the failing order and sample tests in `shared/src/commonTest/kotlin/factory/ops/orders/CustomerOrderTest.kt` for the five acceptance scenarios in spec User Story 1

### Implementation for User Story 1

- [ ] T026 [P] [US1] Create customer-order, line, and sample tables (`status` values from `data-model.md`, sample revision history retained) in `shared/src/commonMain/sqldelight/factory/ops/db/Orders.sq`
- [ ] T027 [P] [US1] Add order and sample domain types in `shared/src/commonMain/kotlin/factory/ops/domain/orders/CustomerOrder.kt`
- [ ] T028 [US1] Implement `CreateCustomerOrder`, `AddOrderLine`, `ConfirmOrder`, and `ReleaseForPlanning` in `shared/src/commonMain/kotlin/factory/ops/domain/orders/CustomerOrderService.kt`. `ReleaseForPlanning` returns `SAMPLE_REQUIRED` when `sample_required` is true and there is no approval or exception.
- [ ] T029 [US1] Implement `SubmitSample`, `RecordSampleFeedback`, `ApproveSample`, `AuthorizeSampleException`, and `ReviseSpecification` in `shared/src/commonMain/kotlin/factory/ops/domain/orders/SampleService.kt`. Approving inserts evidence. Revising an approved spec inserts a new version and does not update the approved row.
- [ ] T030 [US1] Implement the SQLDelight order repository in `shared/src/commonMain/kotlin/factory/ops/data/orders/OrderRepository.kt`
- [ ] T031 [US1] Build the order coordinator list, line editor, and sample history in `composeApp/src/commonMain/kotlin/factory/ops/ui/orders/OrdersScreen.kt`

**Checkpoint**: User Story 1 is demonstrable for the order coordinator without weaving, stock, or pay.

---

## Phase 4: User Story 2 - Plan looms and record daily weaving (Priority: P1)

**Goal**: The master assigns a loom and a worker and confirms daily good, rejected, and rework quantities. Overlaps are refused. Corrections keep the original.

**Independent Test**: Assign two looms, reject an overlapping booking, correct one confirmed entry with a reason, and show the owner the day's output by order and by worker.

### Tests for User Story 2

- [ ] T032 [P] [US2] Write the failing weaving tests in `shared/src/commonTest/kotlin/factory/ops/production/DailyWeavingTest.kt` for overlap rejection, audited correction, and refusal when the order is not ready

### Implementation for User Story 2

- [ ] T033 [P] [US2] Create machine, allocation, assignment, production-entry, and adjustment tables in `shared/src/commonMain/sqldelight/factory/ops/db/Production.sq`. Overlap is rejected unless `override_reason` and `override_by` are both set. Entry status is `SUBMITTED`, `CONFIRMED`, or `DISPUTED`.
- [ ] T034 [US2] Implement `AllocateLoom`, `AssignWorker`, `RecordOutput`, `ConfirmOutput`, `CorrectOutput`, and `DisputeOutput` in `shared/src/commonMain/kotlin/factory/ops/domain/production/ProductionService.kt`
- [ ] T035 [US2] Implement the SQLDelight production repository in `shared/src/commonMain/kotlin/factory/ops/data/production/ProductionRepository.kt`
- [ ] T036 [US2] Build the master loom board and daily entry screens in `composeApp/src/commonMain/kotlin/factory/ops/ui/master/LoomBoardScreen.kt` and `composeApp/src/commonMain/kotlin/factory/ops/ui/master/OutputScreen.kt`
- [ ] T037 [US2] Show the owner that day's output by order and by worker in `composeApp/src/commonMain/kotlin/factory/ops/ui/owner/DailyOutputScreen.kt`

**Checkpoint**: Owner order plus master daily weaving work on one device.

---

## Phase 5: User Story 3 - Buy yarn, receive it, and file the supplier bill (Priority: P2)

**Goal**: Partial receipts post a ledger. A repeated receipt does not double stock. A supplier bill links to the receipt. Corrections reverse. They do not edit the posted row.

**Independent Test**: Receive 40 kg and 60 kg against a 100 kg purchase, retry the second receipt, and see 100 kg on hand once, with the supplier bill visible.

### Tests for User Story 3

- [ ] T038 [P] [US3] Write the failing receipt tests in `shared/src/commonTest/kotlin/factory/ops/inventory/YarnReceiptTest.kt` for two lots, idempotent retry, customer-owned yarn, and reversal that keeps the original movement

### Implementation for User Story 3

- [ ] T039 [P] [US3] Create purchase, receipt, lot, stock-movement, and supplier-bill tables in `shared/src/commonMain/sqldelight/factory/ops/db/Inventory.sq`. `idempotency_key` is unique. Movement `kind` is one of `RECEIPT`, `ISSUE`, `TRANSFER`, `PROCESSING_SEND`, `PROCESSING_RETURN`, `CONSUMPTION`, `WASTE`, `RETURN`, `ADJUSTMENT`. On-hand is the sum of `quantity_signed`. Bill status is `DRAFT`, `ISSUED`, or `VOIDED`.
- [ ] T040 [US3] Implement `CreateYarnPurchase`, `ReceiveYarn`, `ReceiveCustomerYarn`, and `ReverseMovement` in `shared/src/commonMain/kotlin/factory/ops/domain/inventory/InventoryService.kt`. A repeated idempotency key returns `IDEMPOTENT_REPLAY` and does not insert a second movement. The user who creates an adjustment cannot approve it.
- [ ] T041 [US3] Implement `IssueSupplierBill` and `VoidBill` in `shared/src/commonMain/kotlin/factory/ops/domain/inventory/SupplierBillService.kt`. Void keeps the row and requires a reason.
- [ ] T042 [US3] Implement the SQLDelight inventory repository in `shared/src/commonMain/kotlin/factory/ops/data/inventory/InventoryRepository.kt`
- [ ] T043 [US3] Build the procurement purchase screen and the storekeeper receipt, lot ledger, and supplier-bill screens in `composeApp/src/commonMain/kotlin/factory/ops/ui/procurement/YarnScreen.kt` and `composeApp/src/commonMain/kotlin/factory/ops/ui/stores/ReceiptScreen.kt`

**Checkpoint**: Yarn in and supplier bills work without dispatch or payroll.

---

## Phase 6: User Story 4 - Inspect, finish, and release cloth (Priority: P2)

**Goal**: Held cloth cannot be packed. Rework that later passes does not double-count the original output.

**Independent Test**: Fail an inspection, refuse packing, rework, reinspect, and pack only the released quantity.

### Tests for User Story 4

- [ ] T044 [P] [US4] Write the failing inspection tests in `shared/src/commonTest/kotlin/factory/ops/quality/InspectionReleaseTest.kt` for hold blocking pack, rework without double-count, and empty required checklist fields

### Implementation for User Story 4

- [ ] T045 [P] [US4] Create inspection, defect, rework, and packing tables in `shared/src/commonMain/sqldelight/factory/ops/db/Quality.sq`. Accepted, held, rejected, rework, and released quantities are disjoint and their sum cannot exceed `inspected_quantity`.
- [ ] T046 [US4] Implement `RecordInspection`, `ReleaseAfterRework`, and `PackReleased` in `shared/src/commonMain/kotlin/factory/ops/domain/quality/InspectionService.kt`. Packing held quantity returns `HELD`.
- [ ] T047 [US4] Implement the SQLDelight quality repository in `shared/src/commonMain/kotlin/factory/ops/data/quality/QualityRepository.kt`
- [ ] T048 [US4] Build the inspector inspection screen and the finishing packing screen in `composeApp/src/commonMain/kotlin/factory/ops/ui/quality/InspectionScreen.kt` and `composeApp/src/commonMain/kotlin/factory/ops/ui/finishing/PackingScreen.kt`

**Checkpoint**: Released quantity is the only quantity later stories may ship.

---

## Phase 7: User Story 5 - Dispatch the cloth and issue the customer bill (Priority: P2)

**Goal**: Two partial shipments reduce the released balance. Overship is refused. Each shipment has a customer bill. Repeating a confirmation does not ship twice.

**Independent Test**: Release 80, ship 30 and 50 with bills, reject another unit, and retry the second confirmation with the same idempotency key.

### Tests for User Story 5

- [ ] T049 [P] [US5] Write the failing dispatch tests in `shared/src/commonTest/kotlin/factory/ops/dispatch/DispatchBillTest.kt` for two shipments, overship, idempotent confirm, and exclusion of held cloth

### Implementation for User Story 5

- [ ] T050 [P] [US5] Create dispatch, dispatch-line, and customer-bill tables in `shared/src/commonMain/sqldelight/factory/ops/db/Dispatch.sq`. Dispatch `idempotency_key` is unique. Bill links to `dispatch_id`. Status is `DRAFT` or `CONFIRMED` for the dispatch and `DRAFT`, `ISSUED`, or `VOIDED` for the bill.
- [ ] T051 [US5] Implement `ConfirmDispatch` and `OrderProgress` in `shared/src/commonMain/kotlin/factory/ops/domain/dispatch/DispatchService.kt`. Quantity above remaining released quantity returns `OVERSHIP`.
- [ ] T052 [US5] Implement `IssueCustomerBill` in `shared/src/commonMain/kotlin/factory/ops/domain/dispatch/CustomerBillService.kt`
- [ ] T053 [US5] Implement the SQLDelight dispatch repository in `shared/src/commonMain/kotlin/factory/ops/data/dispatch/DispatchRepository.kt`
- [ ] T054 [US5] Build the dispatch clerk released-cloth picker, shipment, challan, and customer bill screens in `composeApp/src/commonMain/kotlin/factory/ops/ui/dispatch/DispatchScreen.kt`

**Checkpoint**: The owner can send cloth back with a bill.

---

## Phase 8: User Story 6 - Settle worker pay (Priority: P2)

**Goal**: Gross uses approved output and the rate effective on the work date. Advances reduce net and do not change gross. Disputed output is excluded. A second calculation or payment does not duplicate pay. A paid settlement is immutable.

**Independent Test**: Confirm 10 pieces, dispute 2, apply one advance, calculate twice, approve, pay twice. Gross, net, and paid total stay stable.

### Tests for User Story 6

- [ ] T055 [P] [US6] Write the failing settlement tests in `shared/src/commonTest/kotlin/factory/ops/payroll/SettlementTest.kt` for exclusion of disputed output, advance against net only, idempotent calculation and payment, immutability after `PAID`, and a worker being unable to clear their own dispute

### Implementation for User Story 6

- [ ] T056 [P] [US6] Create advance, earning-line, settlement, and payment tables in `shared/src/commonMain/sqldelight/factory/ops/db/Payroll.sq`. One settlement per factory, period, and worker. Payment `idempotency_key` is unique. Settlement status is `OPEN`, `CALCULATED`, `REVIEWED`, `APPROVED`, or `PAID`.
- [ ] T057 [US6] Implement effective-dated rate lookup that returns `RULE_UNCONFIGURED` when no card covers the work date or when rounding is required but unconfigured, in `shared/src/commonMain/kotlin/factory/ops/domain/payroll/RateLookup.kt`
- [ ] T058 [US6] Implement `RecordAdvance`, `CalculateSettlement`, `ApproveSettlement`, and `PaySettlement` in `shared/src/commonMain/kotlin/factory/ops/domain/payroll/SettlementService.kt`. Net = gross + approved adjustments − advances − deductions. A `PAID` settlement rejects line edits with `IMMUTABLE`. When calculator and approver are different roles, the calculator cannot approve.
- [ ] T059 [US6] Implement the SQLDelight payroll repository in `shared/src/commonMain/kotlin/factory/ops/data/payroll/PayrollRepository.kt`
- [ ] T060 [US6] Build advances, disputes, calculation, approval, and payment screens in `composeApp/src/commonMain/kotlin/factory/ops/ui/accounts/PayScreen.kt`. Do not show these actions on the master shell. Approval is a separate permission from calculation.

**Checkpoint**: Worker pay matches confirmed weaving and does not double-pay.

---

## Phase 9: User Story 7 - Prepare yarn and track outside processing (Priority: P2)

**Goal**: Yarn sent to a vendor stays visible until it returns or a loss with a disposition is recorded. A beam links back to its input lots.

**Independent Test**: Send 50 kg, receive 35 kg, record 5 kg loss with a disposition, and see 10 kg still outstanding. A repeated send does not increase the vendor balance.

### Tests for User Story 7

- [ ] T061 [P] [US7] Write the failing processing tests in `shared/src/commonTest/kotlin/factory/ops/processing/ProcessingJobTest.kt` for partial return, loss without disposition, beam linkage, and idempotent send

### Implementation for User Story 7

- [ ] T062 [P] [US7] Create processing-job, preparation-job, and beam tables in `shared/src/commonMain/sqldelight/factory/ops/db/Processing.sq`. Job status is `OPEN`, `PARTIALLY_RETURNED`, `RECONCILED`, or `CANCELLED`. Loss disposition is required before `RECONCILED`.
- [ ] T063 [US7] Implement `SendToVendor`, `ReceiveFromVendor`, `RecordProcessLoss`, and `CompletePreparation` in `shared/src/commonMain/kotlin/factory/ops/domain/processing/ProcessingService.kt` using stock movements, not a second balance column
- [ ] T064 [US7] Implement the SQLDelight processing repository in `shared/src/commonMain/kotlin/factory/ops/data/processing/ProcessingRepository.kt`
- [ ] T065 [US7] Build the processing coordinator vendor screens and the preparation supervisor beam screens in `composeApp/src/commonMain/kotlin/factory/ops/ui/processing/ProcessingScreen.kt` and `composeApp/src/commonMain/kotlin/factory/ops/ui/preparation/PreparationScreen.kt`

**Checkpoint**: Outside processing and warping reconcile without losing quantity.

---

## Phase 10: User Story 8 - Reconcile and close the order (Priority: P2)

**Goal**: The owner sees separate ordered, woven, inspected, accepted, packed, dispatched, and yarn figures. Close is refused while they do not reconcile, unless an authorized exception with a reason is stored.

**Independent Test**: Close fails on open yarn. An exception with a reason closes the order and stays in the audit history. Factory B stays invisible.

### Tests for User Story 8

- [ ] T066 [P] [US8] Write the failing closure tests in `shared/src/commonTest/kotlin/factory/ops/orders/OrderClosureTest.kt` for refusal without reconciliation, exception close, and audit presence on a posted receipt and a payment

### Implementation for User Story 8

- [ ] T067 [US8] Implement `CloseOrder` and the home summary counts in `shared/src/commonMain/kotlin/factory/ops/domain/orders/ReconciliationService.kt`. Missing reconciliation returns `RECONCILIATION_OPEN`.
- [ ] T068 [US8] Build the owner home and close screen in `composeApp/src/commonMain/kotlin/factory/ops/ui/owner/HomeScreen.kt` and `composeApp/src/commonMain/kotlin/factory/ops/ui/owner/CloseOrderScreen.kt`
- [ ] T069 [US8] Build the master home of ready orders, the loom board, and output to confirm in `composeApp/src/commonMain/kotlin/factory/ops/ui/master/HomeScreen.kt`. Do not add an inspection queue unless the route assigns inspection to the master.

**Checkpoint**: The full loop from customer order to close is visible to the owner, and the master's day is visible on the master home.

---

## Phase 11: Polish & Cross-Cutting Concerns

**Purpose**: Finish the slice so a floor trial can run the quickstart

- [ ] T070 [P] Update `docs/progress.md` with the stories implemented, tests run, and remaining open questions
- [ ] T071 [P] Move remaining hard-coded labels into `composeApp/src/commonMain/composeResources/values/strings.xml`
- [ ] T072 Run `./gradlew :shared:allTests` and `./gradlew :composeApp:assembleDebug`, then record the results against `specs/001-order-to-settlement/quickstart.md`
- [ ] T073 Run ktlint and fix violations in `shared/` and `composeApp/`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies.
- **Foundational (Phase 2)**: Depends on Setup. Blocks every story.
- **User Stories (Phases 3–10)**: Depend on Foundational. US2 depends on a plannable order from US1. US4 consumes output from US2. US5 consumes released quantity from US4. US6 consumes confirmed output from US2. US3, US7, and US8 can start after Foundational, and they integrate with earlier stories when those exist.
- **Polish**: After the stories you intend to trial.

### User Story Dependencies

- **US1 (P1)**: After Foundational. No dependency on other stories.
- **US2 (P1)**: After US1, because a loom assignment needs a plannable line.
- **US3 (P2)**: After Foundational. Independently testable with a purchase and no weaving.
- **US4 (P2)**: After US2, because inspection is against produced cloth.
- **US5 (P2)**: After US4, because dispatch consumes released quantity.
- **US6 (P2)**: After US2, because pay uses confirmed output. Does not need dispatch.
- **US7 (P2)**: After US3, because sends move stock lots.
- **US8 (P2)**: After the stories whose figures it reconciles. The refusal path can be tested as soon as US1 and US3 exist.

### Within Each User Story

- The failing test is written before the service.
- Tables and domain types before the service.
- Service before the screen.
- The story is checked on its own before the next priority.

### Parallel Opportunities

- T005, T006, and T007 can run together after T001.
- T014 and T015 can run together after the schemas they assert against exist.
- T026 and T027 can run together. The same pattern holds for each story's schema and domain type tasks.
- After US2, US3 (yarn) and US6 (pay) can proceed in parallel.

---

## Parallel Example: User Story 1

```bash
# Schema and domain types touch different files:
Task: "T026 Orders.sq"
Task: "T027 CustomerOrder.kt"

# Service tasks follow those, in order:
Task: "T028 CustomerOrderService.kt"
Task: "T029 SampleService.kt"
```

---

## Implementation Strategy

### MVP First (User Stories 9, 1, and 2)

1. Complete Phase 1 and Phase 2.
2. Complete US9 and stop. Requesting parties, looms, and workers can be registered by the roles in WF-00.
3. Complete US1 and stop. The order coordinator can record an order for an active party, and the sample gate holds.
4. Complete US2 and stop. The master can run a weaving day against that order using registered looms and workers.
5. Demo that pair before yarn bills, dispatch, or payroll.

### Incremental Delivery

1. Add US3 yarn and supplier bills.
2. Add US4 inspection and US5 dispatch with customer bills.
3. Add US6 worker pay.
4. Add US7 outside processing and US8 close.
5. Each stop is a phone build that still passes the earlier tests.

### Parallel Team Strategy

1. Everyone finishes Setup and Foundational.
2. One person takes US1 then US2.
3. After US2, one person takes yarn (US3) and another takes pay (US6).
4. Inspection and dispatch stay in sequence after weaving.

---

## Notes

- Do not hard-code a wastage percent, a rate, a currency, or a rounding rule. Missing configuration returns `RULE_UNCONFIGURED`.
- Do not add a server, PostgreSQL, or a web client in this task list.
- Give each role the screen named in `contracts/screens.md`. Do not move that work onto the owner or master shell.
- Posted stock, issued bills, confirmed output, and paid settlements are corrected by new rows.
- The stock-adjustment creator and the pay calculator cannot approve their own action when a separate approver role exists.
- Commit after each task or each story checkpoint.
