# Product Requirements Document

**Product:** Weaving Factory Operations Platform
**Status:** Draft. Discovery-dependent. Not a signed business policy.
**Source:** `doc/AGENTS.md`. Where an earlier Spec Kit note narrowed a role, a screen, or a workflow, this document and `docs/fsd.md` win.
**Confidence:** **CONFIRMED** means the earlier BRD/TDD summary supports it. **PROPOSED** means a product decision for this build. **TBD** means the owner or supervisor must decide it. No rate, wastage tolerance, conversion, GSM limit, or approval threshold is universal.

## 1. Product

The factory receives a customer purchase order, makes the cloth, and sends the finished product back with the bill. Along the way it buys or receives yarn, prepares it, weaves it, inspects it, and pays the people who made it.

The product exists to replace the split between order books, worker notebooks, challans, and weekly settlement sheets with one trace:

enquiry and sample approval → yarn receipt → preparation and outside processing → loom and worker allocation → daily weaving → inspection and finishing → partial or full dispatch → yarn and quantity reconciliation → worker settlement and closure.

This is a mobile-first micro ERP. The first clients are Android and iOS. Data lives on the device for the pilot. A shared PostgreSQL store and a web client are later stages, not a reason to drop the domain.

## 2. What was missing

`doc/AGENTS.md` is the discovery brief. It is not a PRD, a functional specification, or a technical design.

The Spec Kit feature `specs/001-order-to-settlement/` is the engineering slice. On 2026-12-03 it was refreshed to this document. Owner and Master remain the first shells to build. They do not absorb the other roles. Preparation, quality, challans, and closure stay in the pilot. One device is a pilot constraint. Currency is configuration. Offline sync stays **TBD**. The running app is still a sign-in placeholder until the shells in `docs/interface-design.md` are built.

## 3. Users

People work on a phone, often standing, often with a number to enter and a unit to get right. Labels are short. The unit is always visible. The status of the order is always visible.

**PROPOSED first shells:** Owner / Director, and Weaving master / Executive. These two get the first polished navigation. Every other role below is in the product. Their permissions and screens are specified in `docs/fsd.md` and use the same interface system. They are not deleted, and their work is not silently reassigned.

| Role | Creates / operates | Approves / controls | Access |
| --- | --- | --- | --- |
| Owner / management | Policies, factories, business reports | Exceptional rates, adjustments, policy changes | All authorized factories |
| Customer / order coordinator | Customers, orders, specs, sample feedback | Order confirmation; customer approval evidence | Assigned orders and factories |
| Sample / design coordinator | Sample versions and submissions | Cannot self-declare customer approval without evidence | Assigned orders |
| Procurement | Yarn purchase orders and supplier terms | Purchasing within configured limits | Assigned factories |
| Storekeeper | Receipts, lots, issues, returns | Cannot approve their own stock adjustments | Assigned stores |
| External processing coordinator | Dyeing and preparation send and return | Vendor quantity reconciliation | Assigned jobs |
| Production supervisor | The weaving master's floor work and the quality inspector's production collection | Either role when that person is absent | Assigned factory |
| Weaving master / supervisor | Jobs, loom allocation, worker assignment, production review | Daily output confirmation and corrections | Assigned factory |
| Artisan / worker | View work; report or confirm output if enabled | Cannot approve their own disputed earnings | Own assignments |
| Quality inspector | Inspection, defects, rework requests | Hold or release as policy permits | Assigned factory |
| Finishing / packing operator | Finishing, tagging, packing, external handoffs | Stage completion | Assigned jobs |
| Dispatch clerk | Shipments, challans, transport references | Cannot ship held stock | Assigned factory |
| Accounts / payroll | Earnings, advances, settlements, payments | Separate approval of payouts | Financial scope |
| Factory admin | Local workers, machines, shifts | Local configuration only | Own factory |
| System admin | Identity, permissions, backups | Privileged technical operations | Explicitly granted |

**Setup before an order.** A requesting party is the customer who places a manufacturing order. A loom is one machine, identified by the number on it. A worker is a person who can be assigned to a loom. The factory admin and the owner register all three from a setup tile menu. The weaving master does not create those records. The master creates a weaving job only after an active party has a ready order, the loom is available, and the worker is active. A worker record does not create a sign-in. Rates are not entered on any of these three records. The steps are WF-00 in `docs/fsd.md`.

**Segregation of duties.** The person who creates a stock adjustment is not the person who approves it. The person who calculates a payment is not the person who approves it, when both roles exist. A worker cannot authorize their own disputed output. Every override stores a reason, an actor, and a time.

## 4. Scope

### P0, in this order

Authentication and factory-scoped permissions. Register requesting parties, looms, and workers. Then the rest of master data. Orders, specifications, and samples. Purchase orders and the stock ledger. Processing and preparation. Jobs and machine-worker assignments. Daily production. Quality. Dispatch and the documents that go with it. Worker settlement. Audit trail. Order and material views.

### P1

Estimated versus actual cost. Richer reports. Alerts. Attachments and exports. Add one of these earlier only when a P0 flow needs it, such as sample-approval evidence.

### P2

Accounting integrations. External messaging. Offline synchronization across devices. Barcode or QR hardware. Advanced scheduling.

### Not in this product unless the owner asks

IoT loom control. Automated fabric-image inspection. Statutory accounting and tax returns. AI scheduling. A web client in the pilot. A shared server in the pilot.

### Pilot shape (PROPOSED)

One weaving factory. Android and iOS from one codebase. On-device relational store. Repository boundary so PostgreSQL can become the shared store later. English labels first. Hindi and bilingual labels are **TBD**. The screen structure must not make translation a rewrite.

## 5. The operating loop

Variations are normal. Factories use different looms and outsource different steps. Packing may happen outside the weaving factory. Routes are configurable. A step that is not on the route is skipped. A step that is on the route cannot be skipped by typing a later status.

### WF-01 Customer order and sample

An order has a customer, dates, lines, product, quantity and unit, an approved specification version, an optional design attachment, delivery requirements, a rate basis, and a factory. The unit is meters, feet, or piece. A length can be rated per unit or per square, and a piece is rated per piece. The order is either job work, where the party supplies the yarn, or a purchase order, where the factory buys the yarn. Job work records an allowed variance: the percentage by which the yarn received and the delivered weight, both in kilograms, may differ. Every yarn receipt records a yarn rate. The value of that receipt is the rate times the quantity, with no conversion. A purchase-order bill includes that value. A job-work bill does not. When a job-work order is completed, the invoice compares the yarn received with the delivered weight, both in kilograms. The allowed variance is that percentage of the yarn received. Only the yarn beyond it is valued at the yarn rate, with no conversion, and that amount is subtracted from the delivery amount. A delivery to the party is the manufactured product, or excess yarn returned to the party. Returned yarn is listed in the invoice yarn section and is removed from the yarn compared with the delivered weight. A missing weight or yarn rate leaves the delivery amount unchanged. A repeat product may reuse an approved specification when policy allows. A new product may need sample versions, feedback, and a recorded customer approval.

A received order is open. The owner assigns a master, a loom, a worker, and a rate, and the order becomes scheduled. Yarn preparation, which is warping and wefting, follows the schedule. Loom setup and getting follows yarn preparation. Production follows loom setup. Yarn can be received and the product can be delivered while the order is still open. The order is completed when the delivered quantity reaches the ordered quantity. A smaller delivery leaves the order in its current stage. A sample-required line cannot be scheduled without an approved version or a separately authorized exception. Editing an approved specification creates a new version. A revised sample keeps the full history.

### WF-02 Procurement and stock receipt

A yarn purchase order records supplier, count, colour, form, quantities and units, price, expected date, and source or ownership. Receipts can be partial. Each receipt has lots, supplier documents, and a variance against the order. Customer-supplied yarn is stock with a different owner.

Each receipt posts one stock movement. Repeating it does not add stock twice. Two receipts against one purchase order reconcile exactly.

### WF-03 Processing and preparation

An outside dyeing or preparation job tracks the vendor, lots sent, expected return, actual return, loss, and charge. Warping consumes allocated yarn and produces a traceable beam or prepared lot. Later steps on the route are configurable.

No stock disappears on the way to a vendor. Every movement has an origin, a destination, and a source document. A partial return leaves an outstanding balance. A loss needs a disposition.

### WF-04 Loom planning and production

A factory has looms with a type, a status, and availability. A job assigns a loom and a worker under the rate card effective that day. A production entry records job, worker, machine, shift and date, and good, rejected, and rework quantities with a unit. The weaving master confirms the output.

Two assignments cannot occupy one loom at the same time unless an authorized override records a reason. A correction of approved output is an auditable adjustment. The original entry stays. The master can see the day's output and loom use by order and by worker.

### WF-05 Quality, finishing, and packing

Inspection is a checklist configured for the product: size and quantity, and weight, GSM, or colour when the product needs them, plus defect classes. Inspected, accepted, held, rejected, rework, and released quantities are tracked separately and are not double-counted.

Finishing, leveling, stitching, tagging, and packing may be internal or external. Only released quantity can be packed or dispatched. Completing rework does not create a second copy of the original output. Held cloth cannot be dispatched. A later inspection can release the accepted quantity.

### WF-06 Dispatch and closure

An order can ship more than once. Each shipment has a challan, invoice or bill references, lot or package detail, a transporter, shipping charges, and handover proof. The order shows ordered, produced, inspected, accepted, packed, dispatched, and outstanding as separate numbers.

Dispatched quantity cannot exceed released available quantity. Two partial shipments reduce that balance. Closure requires the required reconciliations, or a recorded approval exception. An overship is rejected.

### WF-07 Worker settlement

Earnings come from approved output and the worker or job rate effective on the work date. The basis may be per piece or a configured area basis. A pay period includes advances, deductions, disputes, adjustments, gross, net, and a payment reference.

Unapproved or disputed output does not become payable. A paid settlement is not edited. A later change is a new transaction. Running the calculation again does not create a second result. An advance changes net pay and does not change gross earnings.

Weekly settlement and worker notebooks are examples from the interview, not a universal pay calendar. The pay period is configured.

## 6. Outcomes

The pilot is acceptable when a person can run one real order beside the paper book and the quantities match.

- A new product can be sampled, revised twice, blocked from production, approved, and then released.
- A repeat product with an approved specification can be planned without a new sample, when policy allows.
- A purchase received in two lots balances, and a duplicate receipt does not double stock.
- A vendor send with a partial return shows the outstanding quantity and any loss.
- An overlapping loom assignment is rejected unless an authorized exception exists.
- A supervisor can correct output with a reason, and the original remains.
- Failed inspection blocks dispatch. Rework and reinspection release quantity without double-counting.
- Two dispatches reduce the remaining released stock. An overship is rejected.
- Settlement uses approved earnings, excludes disputes, applies an advance once, and cannot be paid twice.
- Closure is blocked while yarn or quantity is open, unless an authorized exception records a reason.
- A user of one factory cannot read or write another factory. Critical writes are audited.
- A missing unit or an unsigned conversion is rejected. Money and quantity are never approximate binary fractions.

Routine phone tasks should be finishable without hunting: confirm a one-line order in a few minutes, enter one worker's daily output in about a minute. Measure this on a device. Do not treat an unmeasured target as passed.

## 7. Still undecided

Do not invent these. Block the operation, or read an explicit saved configuration.

Exact factory route. Units and conversions. Product specifications. GSM and size tolerances. Who owns customer-supplied yarn. Dyeing losses. Pricing and overhead formulas. Worker rates and rounding. Advance and deduction policy. Who may approve which exception. How far invoices integrate with accounting. Hindi or bilingual labels. Offline capture and sync across phones. Devices. Backup retention and hosting region. The interview's 5% wastage figure is an example, never a default.

## 8. Related documents

| Document | Job |
| --- | --- |
| `docs/fsd.md` | What each role can do, the states, and the acceptance rules |
| `docs/technical-design.md` | How the app is structured, stored, and tested |
| `docs/interface-design.md` | Visual system and screen structure |
| `doc/AGENTS.md` | Discovery brief and invariants |
| `specs/001-order-to-settlement/` | Engineering tasks. Follow this PRD where they disagree |
