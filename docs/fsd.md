# Functional Specification

**Product:** Weaving Factory Operations Platform
**Status:** Draft. Pairs with `docs/prd.md`.
**Rules:** Server-side, in this app the shared domain, decides what is allowed. The screen only offers those actions. Posted stock, approved production, issued documents, and paid settlements are not edited in place. A correction is a reversal or adjustment with actor, reason, and time. Quantities and money are decimal values with an explicit unit or currency. A missing commercial rule blocks the action that needs it.

Order status is derived from its lines and stages. A person must not type a later status to skip work.

## 1. Access

A user signs in and sees only factories assigned to them. A request for another factory returns nothing and writes nothing.

| Capability | Roles that may perform it | Roles that may not |
| --- | --- | --- |
| Confirm an order | Owner, customer/order coordinator | Sample coordinator, worker |
| Record sample approval | Owner or coordinator, and only with evidence | Sample coordinator declaring their own approval with no evidence |
| Release a sample-required line | Owner, after approval or a recorded exception | Master, by assigning a loom |
| Raise a yarn purchase | Procurement, owner | Storekeeper, worker |
| Post a receipt | Storekeeper, procurement, owner, weaving master, production supervisor | The same person approving their own stock adjustment |
| Approve a stock adjustment | A different authorized user from the creator | The creator |
| Send and receive vendor lots | External processing coordinator, owner | Worker |
| Assign a loom and move an order from open through yarn preparation and loom setup into production | Weaving master, and the production supervisor when the master is absent. The order rate and the worker rate stay hidden | Worker approving their own dispute |
| Report own output, if enabled | Artisan | Anyone else writing that worker's dispute resolution |
| Inspect and receive production | Quality inspector, and the production supervisor when the inspector is absent. The inspector home shows today's collection and the counts of orders in production, production collected today, and orders on hold. Production lists the orders in production and the collection, and report production uses the same form as the owner for those orders. Hold lists the orders on hold | Dispatch clerk |
| Finish and pack | Finishing/packing operator | Dispatch of held quantity |
| Create a shipment and challan | Dispatch clerk, owner | Shipment of held or unreleased quantity |
| Calculate pay | Accounts/payroll | The same person approving the payout when both roles exist |
| Approve and record pay | Accounts approver, owner | Worker, and the calculator when segregation is configured |
| Register a requesting party | Factory admin, owner | Order coordinator, weaving master, worker |
| Register a loom | Factory admin, owner | Order coordinator, weaving master |
| Register a worker | Factory admin, owner | The worker, the weaving master, the order coordinator |
| Change policy, rates, factories | Owner, factory admin for local configuration only | Master |
| Identity and backups | System admin | Everyone else |

Overrides always store reason, actor, and time.

## 2. Master data

Requesting parties, looms, and workers are registered before anyone places an order or creates a weaving job. The workflows are WF-00. A weaving job is not a fourth register. The weaving master creates it later, on the loom board, from an order, a loom, and a worker that already exist.

The factory admin and the owner register requesting parties, looms, and workers from a setup tile menu. The order coordinator does not. The weaving master assigns looms and workers and does not create those records. A worker record is not a sign-in account. Sign-in stays with the system admin.

The same people maintain the rest of the catalog they already own: the owner and the factory admin maintain locations, products, specification versions, units, routes, rate cards, and inspection checklists. Suppliers stay with procurement when a yarn purchase is raised. A rate is never stored on the worker, the loom, or the requesting party.

A specification version has construction, colour, unit, and the route of ordered steps. Each step is internal or external and required or optional. Approving a version leaves older approved versions readable and marks them superseded. An approved row is not edited.

A worker rate card has an amount and a basis of per meter or per piece. It has no currency. Pay for a work date uses the card in force that day. If none exists, calculation stops and names the missing card.

A conversion between units exists only for a product, and only after it is signed off. There is no general conversion between kilograms and pieces, or metres and square feet.

A worker record stores the name, optional phone, and optional address. Pay details live on the rate card, not on the worker. Export of worker contact data is an audited action by an authorized user.

## 3. WF-00 Register parties, looms, and workers

These three records are the floor the later workflows stand on. None of them stores a rate, a currency, or a wastage figure. None of them is deleted. A referenced record is set inactive, or a loom is retired. The row stays so old orders and old output still name it.

### Requesting parties

**Who adds one:** factory admin or owner, from the setup tile menu.

**What they are:** the party who places a manufacturing order. Kind is `CUSTOMER`. A supplier is not a requesting party.

**Fields:** factory, name, contact person, phone, email, address, city, state, postal code, GST number, and status `ACTIVE` or `INACTIVE`. The name is required. The other contact fields are optional. A GST number, when present, is 15 letters or digits. An email, when present, includes `@`. After trimming, the name is unique for that kind in that factory. The factory admin and the owner can change these fields on an existing party. They can also add more contacts. Each extra contact is a name and a phone. A blank extra row is ignored. A name without a phone is refused. The party is not deleted.

**Result:** the party appears on the factory admin and owner setup list. A new order can name only an `ACTIVE` party. An inactive party stays on orders already written and cannot be chosen again.

**Refused:** an empty name, a duplicate name, a GST number that is not 15 letters or digits, an email without `@`, a contact name without a phone, a party in a factory the actor cannot access, and any attempt by the order coordinator, the master, or a worker to add or edit one.

### Looms

**Who adds one:** factory admin or owner.

**What they are:** one row is one machine. The loom number is the number on that machine, unique in the factory. The factory's loom count is the number of rows whose status is not `RETIRED`. The type is chosen from the loom catalog: a main category, a subcategory, and a loom type. The machine stores the loom type name. The catalog descriptions are shown while choosing and on the machine. This record does not store speed, capacity, or a worker.

**Status:** `AVAILABLE`, `DOWN`, `RETIRED`. A new loom starts `AVAILABLE`.

**Result:** the loom appears on the factory admin Looms list, the owner's list in More, and, when `AVAILABLE`, on the master's loom board. Each card is tagged Assigned when a worker mapping covers today, and Unassigned otherwise.

**Assignment rule:** the master can assign only an `AVAILABLE` loom. `DOWN` keeps any allocation already open and refuses a new one. `RETIRED` is refused while an allocation on that loom is still open, and a retired loom cannot be assigned.

**Refused:** a missing or duplicate loom number, retiring a loom with an open allocation, and any attempt by the order coordinator or the master to add a machine.

### Workers

**Who adds one:** factory admin or owner.

**What they are:** a person who can be assigned to a loom. Kind is `WORKER`. The record stores factory, name, optional phone, optional address, city, state, and postal code, and status `ACTIVE` or `INACTIVE`. It does not store a rate, a GST number, or a PIN or a login. The factory admin and the owner can change these fields, and can add more contacts. Each extra contact is a name and a phone. A blank extra row is ignored. A name without a phone is refused. Pay still needs a rate card dated for the work day. If that card is missing, settlement stops later. It is not invented here.

**Result:** an `ACTIVE` worker can be mapped to one or more looms. Each mapping has a start date and an end date. The same worker may hold two or more looms at the same time. The same loom cannot be mapped to two people on overlapping dates. An `INACTIVE` worker cannot be newly assigned. A loom that is not `AVAILABLE` cannot be newly mapped. Output already confirmed for that person stays on the record. The owner, the factory admin, and the weaving master can record the mapping. A loom that is already assigned today is not offered for a new mapping. The worker list leads with Active or Inactive on the same line as the other tags. An active worker mapped to a loom today is also tagged Mapped. Assigned follows Mapped, and only when that worker is also named on an order today. The worker detail lists that mapping as work history, newest first, and lists paid settlements as payment history. A payment amount and currency come from the paid settlement. They are not stored on the worker and they are not invented when no settlement has been paid.

**Refused:** an empty name, a duplicate name for workers in that factory, a contact name without a phone, a worker registering, editing, or deactivating themselves, and the master or the order coordinator adding or editing a worker.

### What a job needs before it can be added

A weaving job is created only by the weaving master, from the loom board, and only when all of these are true:

- The order belongs to an active requesting party and is ready to weave.
- The loom is registered and `AVAILABLE` for the whole allocation.
- The worker is registered and `ACTIVE`.
- The same step records the worker rate: an amount and a basis of per meter or per piece. There is no currency. The rate takes effect on the job start date. It is not invented.
- An order can have more than one loom. Each assignment has its own loom, worker, dates, and rate. The same loom cannot overlap another assignment.

On the order, each mapping is a loom, a worker, a start date, and an end date. The start date opens on today. The loom list is looms that are available for those dates. The worker list is active workers. Another mapping can be added, and it starts on today as well. The rate entered underneath is stored on each mapping saved together. Overlap, output, and corrections stay in WF-04.

## 4. WF-01 Customer order and sample

**Actors:** customer/order coordinator, sample/design coordinator, owner.

**Create.** An active requesting party, chosen from a list that opens when tapped, order date and due date on one line, factory, and at least one line before confirmation. The orders list shows open orders and closed orders, grouped by party. Each party lists its orders with the product, the due date, the ordered quantity, the quantity delivered, and the status. The quantity delivered is the sum of that order's shipments, in the order's unit. Each line has product, quantity, unit, rate basis, delivery need, and a specification version. The unit is meters, feet, or piece, chosen beside the quantity. The order rate sits beside the rate basis. A length unit can be priced per that unit or per square. A piece is priced per piece. The order is a purchase order or job work. Job work means the party supplies the yarn, and the order records an allowed variance as a percentage. That percentage is how far the yarn received, in kilograms, and the delivered weight, in kilograms, may differ. A purchase order means the factory buys the yarn. A product image can be attached. It is optional. A missing or inactive party refuses the order.

**Sample states:** `DRAFT → SUBMITTED → REVISION_REQUIRED → RESUBMITTED → APPROVED or REJECTED`.

**Order states:** `OPEN → SCHEDULED → YARN_PREPARATION → LOOM_SETUP → PRODUCTION → COMPLETED`. Open is the order as received. The owner then assigns a master, a loom, a worker, and a rate. When all of those are set, the order becomes scheduled. Yarn preparation comes after that, not before: it is warping and wefting, and it cannot start until the schedule exists. Loom setup and getting comes next. Production starts only after loom setup is done. Yarn can be received, and the product can be delivered, while the order is still on its way to completion. Each product delivery records a quantity and a weight. Delivered quantity is the sum of those deliveries, in the order's unit, with no conversion. The order is marked complete when that sum reaches the ordered quantity. A smaller delivery leaves the order where it is. Good production is the sum of good quantities recorded in the same unit. Rejected and rework quantities are left out. A line that requires a sample stays `SAMPLE_PENDING` until that sample is approved, and only then becomes open. `CANCELLED` is allowed only before any dispatch. The owner, the order coordinator, or the weaving master can hold an order that is not already held, cancelled, completed, or closed. The weaving master sees every order, in the same list as the owner, without the order rate or the worker rate. The master assigns a loom and a worker without entering a rate, and moves that order from open to yarn preparation, then loom setup, then production. Completing the order stays with the owner or the order coordinator. The quality inspector sees only orders in production, records the production, and the home lists what to collect today, the other orders still in production, and the completed orders. The production supervisor is senior to the weaving master and the quality inspector. That person can do either job: the order list without the order rate, loom and worker assignment, the status changes through production, hold and resume, yarn receipt, and collecting production. The supervisor sees the worker rate, the payable on that production, and the worker's payments. Recording a payment stays with the owner and accounts. The hold asks for a reason and a comment. The reasons start as Yarn available, Waiting for yarn, Yarn problem, Payment problem, and Others. A new reason can be typed, and that reason is offered the next time. The order stays on hold, and the reason and comment stay on the order. Resume shows that hold reason and asks for a justification. The justification is stored with the reason, and the order returns to the status it had before the hold, including production when that was the status.

**Acceptance:**

- Planning a sample-required line with no approval and no exception is refused.
- Two revisions and their feedback remain visible after the second submission.
- Editing an approved specification creates a new version.
- A repeat product whose policy allows the existing approved specification can be planned without a new sample.
- A sample-pending order cannot be placed on a loom. Production cannot be recorded before the production state. Pay is refused until a rate, rounding rule, and tolerance are configured.
- An order whose good production or delivered quantity is not exactly the ordered quantity cannot be completed without a remark.

## 5. WF-02 Procurement and stock

**Actors:** procurement, storekeeper, weaving master, owner for exceptions.

The weaving master receives yarn from a requesting party on the same receipt as the storekeeper. The quantity is always in kilograms. The yarn page lists the yarn on hand by party. Each party lists that party's orders, with yarn received, yarn consumed, and yarn remaining, all in kilograms. The lines for an order stay collapsed until that order's total is opened. The next rows are marked R for received or C for consumed, in small type. The date is the day, month, and two-digit year, and the kilograms column is the number. A received row also shows the thread. Opening a row shows every stored field. A receipt lists the yarn and the delivery, including the vehicle, the driver, and the driver's phone. A consumed row lists the production, including the worker, the loom, the result, the weight, and the grams. Yarn used is the weight recorded on that order's production, including rejected and rework. That weight is taken off the yarn received for the same order. A production with no weight does not change the remaining yarn. Receive Yarn opens one form with two sections. The requesting party is chosen from a list that opens when tapped. That party's orders are then listed, and the receipt is stored against the chosen order. Yarn holds the lot, the kilograms, the type, count, color, quality, form, and an optional photo. Delivery holds the vehicle number, the driver, and the driver's phone. The entry boxes sit in two columns. Each of those details is optional. Every receipt records a yarn rate. The value of that receipt is the rate times the quantity received, with no conversion between units. That lot is owned by the party.

A purchase order has supplier, yarn count, colour, form, quantity, unit, price, expected date, and ownership (`FACTORY` or `CUSTOMER`). Customer ownership names the customer.

A receipt posts one movement of kind `RECEIPT` for a lot. The receipt carries an idempotency key. The same key returns the original receipt and does not add stock. Quantity and unit are required. Quantity is greater than zero.

On-hand for a lot is opening plus inbound minus outbound. Nobody sets an on-hand total. A wrong receipt is corrected by an `ADJUSTMENT` movement. The original stays. The creator of that adjustment cannot approve it.

Supplier documents and a supplier bill attach to the purchase or the receipt: reference, date, party, quantity, unit, rate, and amount. An issued bill is voided with a reason. It is not rewritten. This is the operational supplier invoice. It is not a tax return.

**Acceptance:** 40 and 60 against a purchase of 100 leaves 100 on hand and nothing outstanding. A retried receipt does not make 160. Customer-supplied yarn is not shown as factory-purchased.

## 6. WF-03 Processing and preparation

**Actors:** external processing coordinator, warping/preparation supervisor.

A processing job has a vendor, lots sent, expected return, actual return, loss, and charge. Send and return are movements `PROCESSING_SEND` and `PROCESSING_RETURN`. They are not a second, unrelated stock issue. A repeated send key does not increase the vendor balance twice.

Outstanding at the vendor stays visible until returned or written off. Loss quantity without a disposition blocks reconciliation of the job.

A preparation job allocates input lots and outputs a beam or prepared lot. The beam links to the order line when it is for an order. Loss on preparation also needs a disposition.

**Acceptance:** send 50, receive 35, record 5 as loss with a reason, and still see 10 outstanding.

## 7. WF-04 Production

**Actors:** weaving master, artisan if output reporting is enabled, owner for an overlap override.

The loom and the worker must already exist under WF-00. The master does not create either record on this screen. An allocation has a start and an end. Overlap on the same loom is rejected unless the override has both a reason and an owner. A `DOWN` or `RETIRED` loom, and an `INACTIVE` worker, are refused for a new assignment. The owner, the weaving master, and the production supervisor can add another loom and worker to an order that is still open, scheduled, in yarn preparation, in loom setup, or in production. Each of those mappings has End assignment beside Assign another mapping. End assignment asks for a reason, stores it, and sets the end date to today. On a loom, and on the worker, the same roles, and the factory admin, can add another worker assignment and end the current one. End assignment asks for a reason, stores it, and sets that assignment's end date to today.

An assignment links a worker and the rate card that applies. Each day, any time that day, the weaving master or the quality inspector records one quantity for a worker who is assigned to a loom on an order. The quantity is recorded in meters or in pieces. An optional weight in kilograms can be added. From that weight the screen shows, and the record stores, grams per meter or grams per piece, matching the quantity. The same step marks that quantity good, rejected, or rework. Rejected and rework each require a comment, and that comment is stored with the line. An image may be attached and is optional. A good quantity is kept on that order and on the worker who produced it. The payable amount is a good quantity times the rate on that loom assignment when the quantity uses the same basis as the rate. There is no currency and no conversion between meters and pieces. A work date outside that assignment is refused. The owner, the master, and the inspector see that day's production on their home. The loom page lists the current status. The output page shows the current production and has no entry boxes. Record production opens the form, which collects the quantity and the weight. A correction inserts an adjustment and does not replace the original numbers.

A worker may see their own assignments. A worker cannot clear their own dispute.

**Job states:** `PLANNED → MATERIAL_READY → SCHEDULED → IN_PROGRESS → AWAITING_INSPECTION → REWORK → ACCEPTED → COMPLETED`. `REWORK` is used only when inspection sends work back.

**Acceptance:** the master sees daily output and loom use by order and by worker. An order that is not open cannot take a loom. Daily production is refused until the order is in production.

## 8. WF-05 Quality, finishing, packing

**Actors:** quality inspector, finishing/packing operator, master where the route gives them the inspection step.

An inspection records inspected, accepted, held, rejected, rework, and released quantities. Those result quantities do not overlap, and their sum cannot exceed the inspected quantity. Required checklist fields block completion when empty.

**Inspection states:** `PENDING → ACCEPTED, HELD, REWORK_REQUIRED, REJECTED, or EXCEPTION_APPROVED`.

Only `released` quantity can be packed or handed to dispatch. A rework completion creates a new inspection. It does not add the original good quantity again. An external finishing step records quantity out and quantity back.

**Acceptance:** held cloth is absent from the dispatch picker. After a passing reinspection, only the newly released quantity is offered.

## 9. WF-06 Dispatch and closure

**Actors:** dispatch clerk, owner for a closure exception.

A dispatch has one or more lines, each drawn from released unpacked quantity, plus challan reference, transporter, shipment date, shipping charges, and handover note. Confirmation uses an idempotency key. A repeat does not ship twice. Quantity above the remaining released balance is an overship and is refused. Held quantity is refused even if it sits on the same order.

The customer bill for a shipment stores reference, date, party, quantity, unit, rate basis, and amount, linked to that dispatch. It is the bill that goes back with the cloth. It is not a statutory invoice. An issued bill is voided, not edited.

Progress figures, kept separate: ordered, woven, inspected, accepted, reworked, rejected, packed, dispatched, outstanding.

Closure from `RECONCILIATION_PENDING` requires yarn and quantity reconciliation, or an approval exception with permission and reason. The exception stays on the audit record.

When the order is ready to be marked complete, and after it is completed, Generate invoice opens the bill for the party. The bill is two tables. Yarn received has the date, the lot, the quantity with its unit in brackets, and a description. On a purchase order it also has the yarn rate and the value, which is that rate times the quantity received. Job work does not show a yarn cost. Delivery has the quantity with its unit in brackets, the weight in kilograms, the order rate, and the amount. The amount is the delivered quantity times the order rate. A purchase order bill adds the yarn amount to the delivery amount. A job-work bill is the delivery amount, until the order is completed. Then the invoice compares the yarn received with the delivered weight, both in kilograms. The allowed variance is that percentage of the yarn received. Only the kilograms beyond it are valued at the yarn rate, with no conversion, and that amount is subtracted from the delivery amount. A delivery is recorded in Dispatch for one party under one dispatch ID, and that ID can contain several items. It stays in process until its status is set to done, partially done, or returned, with the name of the person who receives it, a comment, and optional evidence. Each item is the manufactured product of an order, with its quantity and weight, or the yarn still on hand for that party on a particular order. Product deliveries made before the order is complete stay on the invoice. Returned yarn is a line in the yarn section of the invoice, and that quantity is removed from the yarn compared with the delivered weight. If a delivered weight or a yarn rate is missing, the delivery amount stays as it is. The order rate is not the worker rate. The bill does not show a unit, a worker, a loom, or production. If the order rate is blank, the amount is left blank. Print sends that same bill to the printer. There is no currency. An issued reconciliation record, when one is stored, still uses an allowance typed from 5% to 10% and does not compare yarn with cloth across different units.

**Acceptance:** two shipments of 30 and 50 against 80 released leave zero, and a further unit is refused.

## 10. WF-07 Settlement

**Actors:** accounts/payroll, owner as approver, master as the person who confirmed output, worker as the subject of a dispute.

Gross pay is the sum of approved payable quantity times the rate effective on the work date, for that rate basis. Disputed and unconfirmed output is excluded. Net pay is gross plus approved adjustments, minus advances, minus deductions. The rounding rule is **TBD**. If a remainder exists and no rounding rule is configured, calculation stops.

**Settlement states:** `OPEN → CALCULATED → REVIEWED → APPROVED → PAID`. Disputed lines are flagged beside the settlement. They are not silently included.

One calculation exists per factory, pay period, and worker. A second run returns that calculation. A payment has its own idempotency key. A `PAID` settlement rejects line edits. A later change is a new adjustment.

The payment page is one week at a time, Monday through Sunday. It shows the week's total payable, then one table row per worker with payable, paid, and remaining. Remaining is payable minus paid, with no rounding. Opening a row lists that worker's production in the week and the payable on each line. Payable is the sum of good production whose quantity uses the same basis as the rate. Rejected and rework quantities are left out. There is no currency. Advances, deductions, and rounding are not applied, because those rules are not configured. The owner or accounts records the amount being paid. The same record does not pay twice. A later payment in that week is added to the paid total.

An advance reduces net and does not change gross.

**Acceptance:** 10 approved pieces and 2 disputed pieces produce gross on the 10 only. One advance is applied once. A repeated payment does not change the paid total.

## 11. Home information

The owner home shows open orders, orders in production, overdue orders, material shortages, hold orders, quality holds, today's loom assignments, and settlement exceptions. Hold orders counts orders placed on hold. Each row opens the record.

The master home shows orders ready to weave, today's loom board, output waiting for confirmation, and inspections waiting.

Other roles land on the queue for their job: receipts to post, vendor lots outstanding, packing to finish, shipments to make, pay periods to review. The visual pattern is the same. The queue changes with the role.

## 12. Audit

Every critical write stores entity, action, before, after, reason when a reason is required, actor, and time. The record is insert-only. Approval events store the decision.

Critical writes include registering and deactivating a requesting party, registering a loom and changing its status, registering and deactivating a worker, receipts, adjustments, sample approvals, exceptions, output confirmations and corrections, inspection dispositions, dispatch confirmations, bill issue and void, settlement approval, and payment.

## 13. Reporting in P0

- Order progress, with the separate quantity figures in WF-06.
- Material reconciliation for a lot and for an order.
- Production by loom and by worker for a date.
- Worker earnings for a period, including excluded disputes.

Cost margin and overhead allocation are **TBD** and are P1. They are not hard-coded from interview examples.

## 14. Errors the person can see

The screen states what failed in plain language and does not offer the forbidden action again as if it had worked.

`Unauthenticated`. `No access to this factory`. `Name is required`. `A party with this name already exists`. `This party cannot be used on a new order`. `Loom number already exists`. `This loom cannot be assigned`. `This loom has an open assignment`. `This worker cannot be assigned`. `Sample approval required`. `Loom already assigned`. `Unit missing or conversion not signed off`. `Quantity exceeds released cloth`. `Held cloth cannot ship`. `Already recorded`. `Reconciliation still open`. `Rate, rounding, or tolerance is not configured`. `Someone else changed this record`. `This posted record cannot be edited`.
