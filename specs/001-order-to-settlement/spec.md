# Feature Specification: Order to Settlement

**Feature Branch**: `001-order-to-settlement`

**Created**: 2026-12-02

**Status**: Draft

**Input**: User description: "Mobile-first micro ERP for a weaving factory. Collect a customer purchase order, manufacture against it, handle supplier and customer bills, dispatch the product with those bills, and settle worker pay. First interfaces are Owner / Director and Master / Executive. On-device data now; shared database and a web screen later."

## User Scenarios & Testing *(mandatory)*

The operating loop is one customer purchase order. The owner records it. The factory buys or receives yarn, prepares it, and weaves it. The master confirms daily output. Accepted cloth is finished, packed, and sent back with a bill. Worker pay is calculated from approved output. Closing the order requires the quantities and the yarn to reconcile.

```text
Customer PO → sample approval (when required) → yarn in
    → preparation / outside processing → loom and worker
    → daily weaving → inspection → finishing and packing
    → dispatch + customer bill → yarn and quantity reconciliation
    → worker settlement → order closed
```

Owner / Director and Master / Executive are the people who use the first release. The owner also covers buying, stores, dispatch, billing, and payroll until those roles have their own screens. The master covers loom planning, daily output, and inspection entry.

### User Story 1 - Record a customer purchase order (Priority: P1)

The owner records a customer, a due date, and one or more lines. Each line has a product, quantity, unit, rate basis, and the factory that will make it. A product the factory has made before can reuse an approved specification. A new product goes through sample versions. The owner keeps every revision, feedback note, and the evidence of customer approval. Production cannot start on a sample-required line until that approval exists, or until the owner records a named exception.

**Why this priority**: Nothing else in the factory has a source document until the customer order exists. The master cannot plan looms against a blank book.

**Independent Test**: Create a new-product order, submit a sample, revise it twice, and confirm that planning stays blocked. Approve the latest version and confirm the line becomes ready to plan. Separately, create a repeat order that reuses an approved specification and confirm it can be planned without a new sample.

**Acceptance Scenarios**:

1. **Given** a new product with no approved specification, **When** the owner tries to release it for weaving, **Then** the system refuses and shows that sample approval or an authorized exception is missing.
2. **Given** a sample that the customer rejected with comments, **When** the owner submits a new version, **Then** the previous version, the comments, and the new version all remain visible.
3. **Given** an approved specification, **When** someone edits it, **Then** the approved version stays unchanged and the edit is stored as a new version.
4. **Given** a repeat product whose policy allows the existing approved specification, **When** the owner confirms the order, **Then** the line can move to planning without a new sample cycle.
5. **Given** an order still in draft, **When** the owner has not confirmed it, **Then** it cannot be scheduled on a loom.

---

### User Story 2 - Plan looms and record daily weaving (Priority: P1)

The master sees orders that are ready for weaving. The master assigns a loom and a worker, with the rate card that applies on that date. Each day the master records good, rejected, and rework quantities against the assignment, the shift, and the unit. The master confirms the output. A later correction keeps the original entry and adds an auditable adjustment. Two assignments cannot occupy the same loom at the same time unless the owner records an override and a reason.

**Why this priority**: Daily weaving is the work the master is hired to run. Together with the customer order, it is the smallest loop the factory can try on the floor.

**Independent Test**: Confirm one ready order, assign two looms, record output for two workers, and reject a second booking that overlaps the first loom. Correct one entry with a reason and show that the original quantities are still on record. The owner can see that day's output by order and by worker.

**Acceptance Scenarios**:

1. **Given** a loom already assigned for a shift, **When** the master assigns the same loom to another job for an overlapping time, **Then** the system rejects the assignment unless an authorized override with a reason is recorded.
2. **Given** a worker's reported output, **When** the master corrects the good quantity, **Then** the original entry remains and the correction stores actor, reason, and time.
3. **Given** confirmed output for a shift, **When** the owner opens the day, **Then** they see output and loom use by order and by worker.
4. **Given** an order that is not ready for production, **When** the master tries to assign a loom, **Then** the assignment is refused.

---

### User Story 3 - Buy yarn, receive it, and file the supplier bill (Priority: P2)

The owner raises a yarn purchase order: supplier, count, colour, form, quantity, unit, price, and expected date. The owner can also record yarn the customer supplied, with ownership stored on the lot. Receipts may arrive in parts. Each receipt names the lot, the quantity, the unit, and the supplier document. A supplier bill can be attached to the purchase or the receipt, with its reference, date, and amount. Stock is a running ledger. Receiving the same receipt again does not increase stock twice. The purchase order shows received, billed, and still outstanding quantities.

**Why this priority**: Weaving needs yarn, and the owner asked to handle invoices, but the master can record output against an order before this buying screen exists if opening stock is seeded.

**Independent Test**: Create one yarn purchase, receive it in two lots, attach a supplier bill to the second receipt, and retry the second receipt. On-hand quantity equals the sum of the two lots once. The outstanding purchase quantity equals ordered minus received.

**Acceptance Scenarios**:

1. **Given** a purchase order for 100 kg, **When** the owner posts receipts of 40 kg and 60 kg, **Then** the ledger shows 100 kg received and zero outstanding.
2. **Given** a receipt that was already posted, **When** the same receipt is submitted again, **Then** stock does not increase.
3. **Given** customer-supplied yarn, **When** it is received, **Then** the lot is owned by the customer and is not treated as factory-purchased stock.
4. **Given** a posted receipt, **When** the owner needs to correct the quantity, **Then** the original receipt stays and a reversal or adjustment is posted with a reason.
5. **Given** a supplier bill recorded against a receipt, **When** the owner opens the purchase, **Then** the bill reference, amount, and linked receipt are visible. The bill is not a statutory tax invoice.

---

### User Story 4 - Inspect, finish, and release cloth (Priority: P2)

The master records an inspection against produced cloth: quantity checked, accepted, held, rejected, and sent to rework, plus defects the checklist asks for. Only released quantity can be packed or dispatched. Rework that later passes inspection adds to released quantity and does not create a second copy of the original output. Finishing, leveling, stitching, tagging, and packing can be required steps. They may happen inside the factory or be handed outside. Held cloth cannot leave.

**Why this priority**: Dispatch without this gate would ship held or rejected cloth. The master can still run weaving before this screen exists.

**Independent Test**: Fail an inspection, attempt a dispatch, complete rework, reinspect, and dispatch only the released quantity. Totals of accepted, held, rejected, reworked, and released do not overlap.

**Acceptance Scenarios**:

1. **Given** cloth on hold, **When** someone tries to pack or dispatch it, **Then** the system refuses.
2. **Given** a failed inspection that is reworked and then accepted, **When** released quantity is counted, **Then** the original failed quantity is not added again.
3. **Given** a checklist that requires size and quantity, **When** those fields are empty, **Then** the inspection cannot be completed.
4. **Given** a finishing step marked external, **When** the handoff is recorded, **Then** the quantity out and the quantity returned are both visible.

---

### User Story 5 - Dispatch the cloth and issue the customer bill (Priority: P2)

The owner ships released cloth in one or more deliveries. Each delivery records packages or lots, quantity, transporter, a challan reference, and a customer bill. The bill states the quantity, the rate basis, and the amount for that shipment. A later shipment sees the remaining released quantity. Shipping more than the released balance is refused. Order progress shows ordered, woven, inspected, accepted, packed, dispatched, and still open as separate numbers.

**Why this priority**: This is the "send the product back with the bills" step. It depends on released cloth, so it follows inspection.

**Independent Test**: Release 80 metres, ship 30, ship 50, and reject a further ship of 1. The customer bill for each shipment matches that shipment's quantity and rate basis. Outstanding quantity is zero after the second shipment.

**Acceptance Scenarios**:

1. **Given** 80 released units and a shipment of 30, **When** a second shipment of 50 is confirmed, **Then** available released quantity is zero and both bills exist.
2. **Given** available released quantity of zero, **When** another shipment is confirmed, **Then** the system rejects the overship.
3. **Given** a confirmed shipment, **When** the same confirmation is submitted again, **Then** stock and billed quantity do not change.
4. **Given** held quantity and released quantity on the same order, **When** the owner picks cloth to ship, **Then** only the released quantity is offered.

---

### User Story 6 - Settle worker pay (Priority: P2)

The owner calculates a pay period from approved output and the rate card that was effective on the day the work was done. Earnings may be per piece or on a configured area basis. The gross amount is the sum of approved payable quantity times the effective rate. Advances and deductions reduce the net and do not change the gross. Disputed output stays out of the payable total until the dispute is resolved. The master confirms output. The owner reviews and approves the settlement, then records the payment. A paid settlement cannot be edited. A later change is a separate adjustment. Running the calculation again does not create a second payout.

**Why this priority**: Workers are paid from the same production the master confirms. Pay can start once daily output exists, and it does not require dispatch to be finished.

**Independent Test**: Approve 10 pieces at a configured rate, leave 2 pieces disputed, record an advance, calculate, calculate again, approve, and pay. Gross uses the 10 pieces. Net subtracts the advance once. The second calculation and a repeated payment do not change the paid total.

**Acceptance Scenarios**:

1. **Given** approved output and disputed output in the same period, **When** the owner calculates pay, **Then** only approved output is included.
2. **Given** an advance already recorded, **When** net pay is shown, **Then** the advance reduces net pay and the gross earnings stay the same.
3. **Given** a settlement already paid, **When** someone tries to change its lines, **Then** the system refuses and requires a new adjustment.
4. **Given** the same calculation run twice, **When** the owner opens the period, **Then** there is one calculated result, not two.
5. **Given** a worker's disputed output, **When** that same worker is the only actor available, **Then** the dispute cannot be cleared by the worker. The owner records the resolution.

---

### User Story 7 - Prepare yarn and track outside processing (Priority: P3)

The owner sends yarn to a dyeing or processing vendor and records what comes back, what is still at the vendor, the loss, and the vendor's charge. Loss needs a disposition. Warping and beam preparation consume allocated yarn and produce a traceable beam or prepared lot. Nothing disappears in transit: every send and return has an origin, a destination, and a source document.

**Why this priority**: Some orders are woven from yarn already in the store. Outside processing and warping matter for the full trace, and the first floor trial can use stock that is already prepared.

**Independent Test**: Send 50 kg to a dyer, receive 35 kg back, and show 15 kg still to account for. Record 5 kg as loss with a reason and show 10 kg still outstanding. The preparation job shows which lots went in and which beam came out.

**Acceptance Scenarios**:

1. **Given** yarn sent to a vendor, **When** only part of it returns, **Then** the outstanding vendor-held quantity is visible.
2. **Given** a processing loss, **When** it is posted without a disposition, **Then** the system refuses to treat the job as reconciled.
3. **Given** a warping job, **When** it completes, **Then** the output beam links back to the input lots and the order.
4. **Given** a send that was already posted, **When** it is submitted again, **Then** the vendor balance does not increase twice.

---

### User Story 8 - Reconcile and close the order (Priority: P3)

The owner sees one order control view: ordered, produced, inspected, accepted, packed, dispatched, and outstanding, plus yarn received, issued, wasted, and still on hand for that order. Closing is refused while a required reconciliation is open. The owner may close with an exception only by recording permission and a reason. The same view shows settlement exceptions, quality holds, and material shortages.

**Why this priority**: Closure is the last gate. Earlier stories are usable while this view is still a simple list.

**Independent Test**: Try to close an order that was dispatched in full but still has unallocated yarn. The close fails. Record an authorized exception with a reason, close the order, and show the exception on the audit history.

**Acceptance Scenarios**:

1. **Given** dispatched quantity below the ordered quantity and no exception, **When** the owner closes the order, **Then** the system refuses and shows the open quantity.
2. **Given** an authorized exception with a reason, **When** the owner closes the order, **Then** the order closes and the exception stays on the record.
3. **Given** a user assigned only to factory A, **When** they request an order, lot, or settlement of factory B, **Then** the system shows nothing and writes nothing.
4. **Given** any posted receipt, approval, bill, dispatch, or payment, **When** the owner opens history, **Then** the actor, time, and before/after values are present.

---

### Edge Cases

- A receipt, dispatch, bill issue, or payment is submitted twice. The second attempt does not change balances.
- Quantity is entered with the wrong unit, or a conversion between kg and pieces, or metres and square feet, is attempted without a signed-off product conversion. The entry is rejected.
- A partial vendor return leaves yarn both in the factory and at the vendor. Both balances stay visible.
- An approved sample is edited. The approved version used by existing jobs does not change.
- A loom assignment overlaps another. It is rejected unless an owner override with a reason exists.
- Held and released quantities exist on the same order. Only released quantity can be packed or shipped.
- Disputed output and an advance fall in the same pay period. Gross ignores the dispute. Net subtracts the advance once.
- A paid settlement or a posted stock movement needs correction. The original stays. A reversal is added.
- Two factories exist. A user of one cannot see the other.
- The rate card changes mid-period. Each output day uses the rate effective on that day.
- Wastage has no configured tolerance. The system does not invent one and does not auto-approve the loss.
- A required commercial rule (rounding, wastage, conversion) is still unconfigured. The operation that needs it is blocked and the screen says what is missing.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The system MUST let an owner create and confirm a customer order with customer, dates, factory, and lines. Each line has product, quantity, unit, rate basis, delivery need, and a specification version.
- **FR-002**: The system MUST keep sample history: draft, submitted, feedback, resubmitted, approved, and rejected. A sample-required line MUST NOT be released for production without approval or a recorded exception.
- **FR-003**: Editing an approved specification MUST create a new version and MUST leave the approved version intact.
- **FR-004**: The system MUST let a master assign a loom and a worker to a ready order, record daily good, rejected, and rework quantities, and confirm output. Overlapping loom use MUST be rejected unless an authorized override with a reason is stored.
- **FR-005**: Output corrections MUST preserve the original entry and store actor, reason, and time.
- **FR-006**: The system MUST let the owner create a yarn purchase, post partial receipts as lots, and record customer-supplied yarn with its owner. Each receipt MUST post one stock movement. Repeating it MUST NOT add stock again.
- **FR-007**: On-hand quantity MUST be derived from movements: opening plus inbound minus outbound. Users MUST NOT edit an on-hand total directly.
- **FR-008**: The system MUST let the owner record a supplier bill against a purchase or receipt, and a customer bill against a dispatch. A bill stores reference, date, party, quantity, rate basis, and amount. Issued bills are corrected by reversal, not by silent edits. These bills are operational documents, not statutory accounts.
- **FR-009**: The system MUST record inspection results as inspected, accepted, held, rejected, rework, and released quantities without double-counting. Only released quantity MUST be packable or dispatchable.
- **FR-010**: The system MUST support partial dispatches with challan, transporter, package or lot detail, and a customer bill. Dispatched quantity MUST NOT exceed released available quantity. Repeating a confirmation MUST NOT ship twice.
- **FR-011**: The system MUST show ordered, woven, inspected, accepted, reworked, rejected, packed, and dispatched quantities as separate figures.
- **FR-012**: The system MUST calculate worker gross pay from approved payable quantity and the rate effective on the work date, for per-piece and configured area bases. Net pay MUST equal gross plus approved adjustments minus advances minus deductions. Disputed output MUST be excluded until resolved. Repeating calculation or payment MUST NOT duplicate pay. Paid settlements MUST be immutable.
- **FR-013**: The system MUST track outside processing and preparation: quantity sent, returned, lost, charged, and still outstanding, with origin, destination, and source document on every movement. A loss MUST have a disposition before the job is reconciled.
- **FR-014**: The system MUST refuse to close an order while required quantity or material reconciliation is open, unless an authorized exception with a reason is recorded.
- **FR-015**: Users MUST authenticate, and every read and write MUST be limited to assigned factories. The first screens MUST be Owner / Director and Master / Executive. Other roles MUST be representable as permissions without their own screens in this release.
- **FR-016**: Critical writes MUST be audited: entity, action, before, after, reason, actor, and time.
- **FR-017**: Quantities and money MUST be decimal. The system MUST reject missing units and any conversion that the product does not explicitly allow. No default wastage percent, rate, or rounding rule MAY be invented. Missing configuration MUST block the operation that depends on it.
- **FR-018**: The owner MUST be able to maintain factories, locations, machines, workers, customers, suppliers, products, units, routes, rate cards, and inspection checklists.
- **FR-019**: The owner MUST see a phone-usable home view of overdue orders, material shortages, quality holds, loom assignments, and settlement exceptions.
- **FR-020**: Each workflow slice MUST have repeatable acceptance checks for the scenarios in this specification, including rejected transitions, repeated submissions, unit mismatches, and cross-factory access.
- **FR-021**: The first release MUST store and operate on one device without a network. A later shared store and a later web screen MUST NOT be required to complete these stories.

### Key Entities

- **Factory, Location, User, Role, Access**: The boundary for data. A user has one or more roles and access to specific factories.
- **Customer, Supplier, Worker**: Parties. Worker records hold only the contact and pay details the assignment and settlement need.
- **Product, Specification Version, Route**: What is made, the approved construction and colour, the unit, and the ordered steps. Specifications are versioned.
- **Customer Order, Order Line**: The customer purchase order. Lines carry quantity, unit, rate basis, due date, and the approved specification.
- **Sample Version, Sample Approval**: Revisions, feedback, and the evidence that the customer approved a version.
- **Purchase Order, Receipt, Material Lot, Stock Movement**: Yarn buying and the ledger. Lots carry specification, owner, location, and unit.
- **Supplier Bill, Customer Bill**: Operational bills linked to a receipt or a dispatch. They are not a general ledger.
- **Processing Job, Preparation Job, Beam**: Outside send and return, and warping or beam output, including loss and charges.
- **Machine, Allocation, Worker Assignment, Rate Card**: Loom, who works it, and the rate effective on a date.
- **Production Entry**: Daily good, rejected, and rework quantities, plus approval and later adjustments.
- **Inspection, Defect, Rework, Packing Unit**: Quality disposition and packing of released quantity.
- **Dispatch**: A shipment of released cloth with challan and transport references.
- **Advance, Earning, Settlement, Payment**: Pay period figures, disputes, approval, and payout.
- **Audit Event, Approval Event**: Immutable history of sensitive changes and exceptions.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: An owner can record and confirm a single-line customer purchase order in under 3 minutes.
- **SC-002**: A master can record one worker's daily output, including unit and good quantity, in under 60 seconds.
- **SC-003**: In a scripted floor trial of one order, two partial yarn receipts, one inspection hold, two shipments, and one pay period, every balance matches the hand-calculated expected total.
- **SC-004**: 100% of attempted overships, dispatches of held cloth, overlapping loom bookings, duplicate receipts, and duplicate payments are rejected.
- **SC-005**: A user assigned to one factory cannot view or change another factory's orders, stock, or pay. The trial includes at least one refused cross-factory attempt.
- **SC-006**: Closing an order with an open quantity or open yarn balance is refused unless an authorized exception with a reason is on the record.
- **SC-007**: The owner and the master can each finish their own primary task on a phone screen without a second device or a network connection.
- **SC-008**: Repeating a receipt, a shipment confirmation, a pay calculation, or a payment leaves balances unchanged.

## Assumptions

- "PO" in the request means the customer's purchase order, stored as a customer order. The factory's own yarn buying is a separate purchase order. Both are in this specification.
- "Invoices" and "bills" mean operational supplier bills and customer bills linked to receipts and dispatches. Statutory tax invoicing and external accounting are out of this release.
- The first people using the application are the Owner / Director and the Master / Executive. One shared application shows a different home and different actions to each. Storekeeper, artisan, inspector, dispatch clerk, and accountant logins can exist as restricted permissions, but their dedicated screens wait.
- In this release the owner performs buying, receiving, dispatch, billing, and payroll. The master performs loom assignment, daily output, and inspection entry.
- The factory is a weaving factory. Loom, beam, warping, and cloth inspection stay in the model. Routes are configurable because some orders skip dyeing, outside processing, or packing.
- Data lives on the device for the first release. There is no sync between the owner's phone and the master's phone until a later shared store exists. A web screen is a later release.
- Currency is recorded as money amounts with an explicit currency code. The starting configuration uses INR. The owner can change that code. No tax breakup is calculated.
- Labels are English in the first release. The wording is plain enough to translate later. Hindi and bilingual labels are not confirmed.
- Worker rates, wastage tolerances, unit conversions, rounding, and approval limits are empty until the owner configures them. The illustrative 5% wastage figure is not a default.
- One pilot factory is enough to prove the loop. The access model still isolates a second factory so the rule is tested.
- Sample approval evidence is a note and an attachment reference. The original interview file is not in the workspace. Details marked undecided in `doc/AGENTS.md` stay undecided here.
- No IoT loom control, no camera inspection, and no automated production scheduling are included.
