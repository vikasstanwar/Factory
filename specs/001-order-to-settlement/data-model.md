# Data Model: Order to Settlement

Identifiers are UUID text. Human-readable reference numbers are unique per factory. Every aggregate stores `created_at`, `created_by`, `updated_at`, `updated_by`, and `version` (integer, starts at 1). Quantities and money are canonical decimal text, never float. A quantity always has a `uom_code`. Money always has a `currency_code` of exactly 3 letters. Status values below are the only allowed values.

Posted stock movements, issued bills, approved production entries, and paid settlements are not updated in place. A correction inserts a reversal or adjustment.

## Identity

### Factory

- `id`, `code` (unique, required), `name` (required), `status` (`ACTIVE` or `INACTIVE`).

### Location

- `id`, `factory_id`, `code` unique within the factory, `name`, `kind` (`WAREHOUSE`, `WORKSTATION`, or `EXTERNAL`).

### User, Role, Permission, UserFactoryAccess

- User: `id`, `display_name` (required), `login_name` unique, `password_hash`, `status` (`ACTIVE` or `DISABLED`).
- Role: `id`, `code` (`OWNER`, `MASTER`, and later codes from the responsibility matrix), `name`.
- Permission: `id`, `code` (for example `ORDER_CONFIRM`, `OUTPUT_CONFIRM`, `SETTLEMENT_APPROVE`, `STOCK_ADJUST_APPROVE`).
- UserFactoryAccess: `user_id`, `factory_id`, `role_id`. Unique on (`user_id`, `factory_id`, `role_id`). A user with no row for a factory cannot read or write that factory.

## Catalog

### Party (Customer, Supplier, Worker)

Shared party fields: `id`, `factory_id`, `kind` (`CUSTOMER`, `SUPPLIER`, `WORKER`), `name` required, `status` (`ACTIVE` or `INACTIVE`), and nullable `phone`, `address`, `city`, `region`, `postal_code`, `gstin`, `contact_name`, and `email`. A requesting party uses the contact, address, and GST fields. A worker uses phone and address and does not store a GST number. Trimmed `name` is unique for (`factory_id`, `kind`). Rows are not deleted.

A `CUSTOMER` is a requesting party: the party who places a manufacturing order. The factory admin or the owner registers it. A new order accepts only `ACTIVE`.

A `WORKER` is a person who can be assigned to a loom. The factory admin or the owner registers it. The record has no rate and no sign-in. Phone is readable by payroll and by the master who assigns the worker. An `INACTIVE` worker cannot be newly assigned.

### Product, SpecificationVersion, OperationRoute

- Product: `id`, `factory_id`, `code` unique in the factory, `name`, `default_uom_code`.
- SpecificationVersion: `id`, `product_id`, `version_number` integer starting at 1, unique per product, `status` (`DRAFT`, `APPROVED`, `SUPERSEDED`), `construction`, `colour`, `uom_code`, `sample_required` boolean. Approving a version sets the previous approved version to `SUPERSEDED`. An approved row is not edited.
- OperationRoute: ordered steps for a specification. `step_number`, `operation_code` (`DYEING`, `WARPING`, `WEAVING`, `INSPECTION`, `FINISHING`, `PACKING`, `DISPATCH`), `required` boolean, `location_kind` (`INTERNAL` or `EXTERNAL`).

### UnitOfMeasure, Conversion

- Unit: `code` primary key, `name`.
- Conversion: `product_id`, `from_uom_code`, `to_uom_code`, `factor` decimal text, `status` (`DRAFT` or `SIGNED_OFF`). Only `SIGNED_OFF` rows may be applied. Missing conversion rejects the entry. No generic kg-to-piece or metre-to-square-foot conversion exists.

### RateCard

- `id`, `factory_id`, `worker_id` nullable (null means the factory default for that product), `product_id`, `basis` (`PER_PIECE` or `AREA`), `rate_amount` decimal text, `currency_code`, `effective_from` date, `effective_to` date nullable. Lookup uses the rate whose range contains the work date. If none is configured, pay calculation is blocked.

### InspectionTemplate

- `id`, `product_id`, required checks (`SIZE`, `QUANTITY`, and optional `WEIGHT`, `GSM`, `COLOUR`). A required check with an empty value blocks completion.

## Customer order

### CustomerOrder

- `id`, `factory_id`, `customer_id`, `reference` unique in the factory, `order_date`, `due_date`, `status`.
- Status, derived from lines and later stages, not set by hand to skip work: `DRAFT`, `CONFIRMED`, `SAMPLE_PENDING`, `READY`, `IN_PRODUCTION`, `QUALITY_FINISHING`, `PARTIALLY_DISPATCHED`, `DISPATCHED`, `RECONCILIATION_PENDING`, `CLOSED`, plus `ON_HOLD` and `CANCELLED`.
- Allowed exceptions: `ON_HOLD` from any open state, `CANCELLED` only before dispatch, `CLOSED` only from `RECONCILIATION_PENDING` or by an approval exception.

### OrderLine

- `id`, `order_id`, `product_id`, `spec_version_id`, `quantity` decimal text required, `uom_code` required, `rate_basis`, `rate_amount` nullable until billing, `currency_code`.
- A line with `sample_required` and no approved sample stays out of `READY`.

### SampleVersion, SampleApproval

- Sample status: `DRAFT`, `SUBMITTED`, `REVISION_REQUIRED`, `RESUBMITTED`, `APPROVED`, `REJECTED`.
- Fields: `order_line_id`, `revision_number`, `feedback` nullable, `evidence_note` nullable, `attachment_ref` nullable.
- Approval stores `approved_by`, `approved_at`, and evidence. The approver cannot be empty. An exception stores `reason`, `actor_id`, and `at`.

## Inventory and bills

### PurchaseOrder, PurchaseOrderLine

- Purchase: `id`, `factory_id`, `supplier_id`, `reference` unique in the factory, `expected_on` date, `status` (`DRAFT`, `OPEN`, `PARTIALLY_RECEIVED`, `RECEIVED`, `CANCELLED`).
- Line: yarn `spec` text required (count, colour, form), `quantity`, `uom_code`, `price_amount`, `currency_code`, `ownership` (`FACTORY` or `CUSTOMER`). Customer ownership requires `owner_customer_id`.

### GoodsReceipt, MaterialLot, StockMovement

- Receipt: `id`, `purchase_order_id`, `idempotency_key` unique, `received_at`.
- Receipt line: `lot_id`, `quantity`, `uom_code`. Quantity must be greater than zero.
- Lot: `id`, `factory_id`, `spec`, `owner_party_id`, `uom_code`, `location_id`.
- Movement: `id`, `lot_id`, `kind` (`RECEIPT`, `ISSUE`, `TRANSFER`, `PROCESSING_SEND`, `PROCESSING_RETURN`, `CONSUMPTION`, `WASTE`, `RETURN`, `ADJUSTMENT`), `quantity_signed` decimal text (inbound positive, outbound negative), `uom_code`, `source_type`, `source_id`, `from_location_id`, `to_location_id`. Exactly one physical action. Balance is the sum of signed movements. No row is updated after insert.

### SupplierBill, CustomerBill

- Shared: `id`, `factory_id`, `party_id`, `reference`, `bill_date`, `quantity`, `uom_code`, `rate_amount`, `amount`, `currency_code`, `status` (`DRAFT`, `ISSUED`, `VOIDED`).
- Supplier bill links to `purchase_order_id` or `goods_receipt_id`. Customer bill links to `dispatch_id`.
- `ISSUED` is not edited. Voiding inserts a reversing status change with reason, actor, and time, and does not delete the row.

## Preparation and processing

### ProcessingJob

- `id`, `factory_id`, `order_id` nullable, `vendor_id`, `status` (`OPEN`, `PARTIALLY_RETURNED`, `RECONCILED`, `CANCELLED`).
- Send and return are stock movements of kind `PROCESSING_SEND` and `PROCESSING_RETURN` with `idempotency_key` unique per job.
- Loss: `quantity`, `uom_code`, `disposition` required before `RECONCILED`. Charge: `amount`, `currency_code`, optional vendor bill link.

### PreparationJob, Beam

- Preparation consumes allocated lots and outputs a beam. `input_lot_id`, `input_quantity`, `output_beam_id`, `loss_quantity`, `loss_disposition` required when loss is non-zero.
- Beam: `id`, `factory_id`, `code` unique in the factory, `order_line_id` nullable, `uom_code`, `quantity`.

## Production

### Machine

- `id`, `factory_id`, `code` unique in the factory, `loom_type`, `status` (`AVAILABLE`, `DOWN`, `RETIRED`).
- One row is one machine. `code` is the number on the machine. The loom count is the number of rows not `RETIRED`.
- The factory admin or the owner registers the row. New rows start `AVAILABLE`. `RETIRED` is refused while an allocation on that machine is still open. Only `AVAILABLE` accepts a new allocation.

### MachineAllocation, WorkerAssignment

- Allocation: `machine_id`, `order_line_id`, `starts_at`, `ends_at`. Overlap on the same machine is rejected unless `override_reason` and `override_by` are both set.
- Assignment: `allocation_id`, `worker_id`, `rate_card_id`.

### ProductionEntry

- `id`, `assignment_id`, `work_date`, `shift_code`, `good_quantity`, `rejected_quantity`, `rework_quantity`, `uom_code`, `status` (`SUBMITTED`, `CONFIRMED`, `DISPUTED`).
- Confirmation stores `confirmed_by` and `confirmed_at`. A correction inserts `ProductionAdjustment` with `reason`, `actor_id`, and the delta. The original quantities stay.

## Quality and packing

### Inspection, Defect, ReworkJob, PackingUnit

- Inspection: `id`, `order_line_id`, `lot_or_entry_ref`, `inspected_quantity`, `accepted_quantity`, `held_quantity`, `rejected_quantity`, `rework_quantity`, `released_quantity`, `uom_code`, `status` (`PENDING`, `ACCEPTED`, `HELD`, `REWORK_REQUIRED`, `REJECTED`, `EXCEPTION_APPROVED`).
- The five result quantities are disjoint and their sum cannot exceed `inspected_quantity`.
- `released_quantity` is the only quantity packing and dispatch may consume.
- Defect: `inspection_id`, `code`, `quantity`.
- Rework completion adds a new inspection. It does not copy the original good quantity into a second production entry.
- PackingUnit: `id`, `released_from_inspection_id`, `quantity`, `uom_code`, `status` (`PACKED` or `SHIPPED`).

## Dispatch

### Dispatch, DispatchLine

- Dispatch: `id`, `factory_id`, `order_id`, `idempotency_key` unique, `status` (`DRAFT`, `CONFIRMED`), `challan_ref`, `transporter`, `shipped_on`.
- Line: `packing_unit_id` or released lot, `quantity`, `uom_code`. Sum of confirmed lines for a released source cannot exceed released quantity minus already confirmed dispatches.

## Payroll

### Advance, EarningLine, Settlement, Payment

- Advance: `worker_id`, `amount`, `currency_code`, `advanced_on`, `status` (`OPEN` or `APPLIED`).
- EarningLine: `worker_id`, `production_entry_id`, `quantity`, `rate_card_id`, `gross_amount`. Built only from `CONFIRMED` entries. `DISPUTED` entries are excluded. Gross = approved payable quantity × rate effective on `work_date`, using the rate basis. If rounding is unconfigured, calculation is blocked when a remainder exists.
- Settlement: `id`, `factory_id`, `period_start`, `period_end`, `status` (`OPEN`, `CALCULATED`, `REVIEWED`, `APPROVED`, `PAID`). Unique calculation per (`factory_id`, `period_start`, `period_end`, `worker_id`).
- Net = gross + approved adjustments − advances − deductions. Advances do not change gross.
- Payment: `settlement_id`, `idempotency_key` unique, `amount`, `paid_on`, `reference`. A `PAID` settlement accepts no line edits. Further changes are new adjustment rows.
- The actor who confirms their own disputed output cannot also clear that dispute.

## Audit

### AuditEvent, ApprovalEvent

- `id`, `factory_id`, `entity_type`, `entity_id`, `action`, `before_json`, `after_json`, `reason` nullable, `actor_id`, `at`.
- Insert only. Approval events use the same shape with `decision` (`APPROVED` or `REJECTED`).

## Relationships

- Factory 1:N locations, users via access, orders, purchases, lots.
- Order 1:N lines. Line 1:N samples, allocations, inspections, dispatches.
- Purchase line 1:N receipt lines. Lot 1:N movements.
- Assignment 1:N production entries. Entry 1:N adjustments and earning lines.
- Settlement 1:N earning lines. Dispatch 1:N lines and 0:1 customer bill.
- Inspection 1:N defects and packing units.
