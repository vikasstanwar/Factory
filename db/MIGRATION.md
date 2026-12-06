# Shared database plan

The phone still stores its pilot data in SQLDelight. The Aiven database named in `.env` holds the shared tables in the `factory` schema. Connection settings stay in `.env`. They are not copied into this file.

## What version 001 creates

Version `db/migrations/001_factory_schema.sql` is the current operating model, plus the workflow tables `docs/fsd.md` already names.

| Workflow | Tables |
| --- | --- |
| Sign-in and factory access | `factory`, `role`, `app_user`, `user_factory_access` |
| WF-00 parties, looms, workers | `party`, `loom`, `loom_allocation`, `worker_loom_assignment` |
| Specifications | `spec_version`, `spec_step` |
| WF-01 orders and samples | `customer_order`, `order_line`, `sample_revision`, `order_hold` |
| WF-02 yarn and purchases | `purchase_order`, `yarn_receipt`, `supplier_bill`, `supplier_bill_void`, `stock_movement`, `stock_adjustment_approval` |
| WF-03 processing and preparation | `processing_job`, `preparation_job`, `preparation_output` |
| WF-04 production | `weaving_job`, `worker_rate`, `daily_production`, `output_entry` |
| WF-05 inspection | `inspection_entry` |
| WF-06 dispatch and the customer bill | `dispatch_order`, `order_shipment`, `yarn_return`, `delivery_mark`, `order_invoice` |
| WF-07 payments recorded today | `worker_payment` |
| Audit | `audit_event` |

Quantities and amounts are text, as they are on the phone. There is no default currency, wastage rate, unit conversion, or rounding rule.

These rows cannot be updated or deleted: audit events, yarn receipts, stock movements, supplier bills and their voids, daily production, shipments, yarn returns, issued order invoices, and worker payments. A correction is a new row. A dispatch header can still change status, because opening a dispatch records who received it.

The creator of a stock adjustment cannot be stored as its approver. That check is on `stock_adjustment_approval`.

Role names are loaded. No user, PIN, factory, or order is loaded.

## What stays out

Advances, deductions, and pay rounding are not tables. `docs/fsd.md` says those rules are not configured, and a missing rule must stop the calculation rather than invent one.

Inspection checklists, packing records, and unit conversions are not tables. The specification names the rule and does not name the fields.

Android reads and writes the on-device SQLDelight file. A background sync sends those changes to this schema and copies the shared tables back onto the phone. The debug build takes the connection from `.env`. iOS still uses only the on-device file. The emulator's pilot rows were copied once: parties, looms, orders, yarn, production, dispatches, payments, and audit events. Signing in still uses the same PINs. A new install does not create a second copy of those rows.
