# Use-case contract

These are the operations the shared domain exposes. Screens call these. They do not talk to the database. A later HTTP API may mirror the same names. This release does not open a port.

Every command takes `actor_id` and `factory_id`. The implementation rejects the command when the actor has no access to that factory. Commands that post stock, bills, dispatches, or payments take an `idempotency_key`. A repeated key returns the original result and does not post again. Conflicts on `version` reject the write.

Money and quantity fields are decimal text plus `currency_code` or `uom_code`. Missing unit, float input, or an unsigned conversion is `UNIT_REJECTED`.

## Orders and samples

| Command | Who | Preconditions | Result |
| --- | --- | --- | --- |
| `CreateCustomerOrder` | Owner | Customer and factory active | Order `DRAFT` |
| `AddOrderLine` | Owner | Order `DRAFT` or `CONFIRMED` and not in production | Line with quantity and unit required |
| `ConfirmOrder` | Owner | At least one line | `CONFIRMED` or `SAMPLE_PENDING` |
| `SubmitSample` | Owner | Line exists | New revision; prior revisions kept |
| `RecordSampleFeedback` | Owner | Sample `SUBMITTED` or `RESUBMITTED` | `REVISION_REQUIRED`, feedback kept |
| `ApproveSample` | Owner | Evidence note or attachment ref present | Sample `APPROVED`; line may become `READY` |
| `AuthorizeSampleException` | Owner | Reason required | Line may become `READY` without approval |
| `ReleaseForPlanning` | Owner | Approved sample or exception, or policy allows an existing approved spec | Line plannable. Refused with `SAMPLE_REQUIRED` otherwise |

Editing an approved specification is `ReviseSpecification`, which inserts a new version and leaves the approved row unchanged.

## Production

| Command | Who | Preconditions | Result |
| --- | --- | --- | --- |
| `AllocateLoom` | Master | Line plannable, machine `AVAILABLE` | Allocation. Overlap returns `LOOM_CONFLICT` unless `override_reason` is present and the actor is an owner |
| `AssignWorker` | Master | Allocation exists, worker active | Assignment linked to a rate card |
| `RecordOutput` | Master | Assignment covers the work date | Entry `SUBMITTED` with good, rejected, rework, and unit |
| `ConfirmOutput` | Master | Entry `SUBMITTED` | `CONFIRMED`. Actor, time stored |
| `CorrectOutput` | Master | Reason required | Original kept. Adjustment inserted |
| `DisputeOutput` | Owner or Master | Entry `CONFIRMED` | `DISPUTED`. Excluded from pay |

## Yarn, stock, supplier bills

| Command | Who | Preconditions | Result |
| --- | --- | --- | --- |
| `CreateYarnPurchase` | Owner | Supplier, spec, quantity, unit, price | Purchase `OPEN` |
| `ReceiveYarn` | Owner | Purchase open, quantity > 0, unit present, idempotency key | Lot and one `RECEIPT` movement. Repeat key does not add stock |
| `ReceiveCustomerYarn` | Owner | `ownership = CUSTOMER` and customer id | Lot owned by the customer |
| `ReverseMovement` | Owner | Reason required. Actor is not the user who needs a second approver when the permission split is configured | New `ADJUSTMENT` movement. Original untouched |
| `IssueSupplierBill` | Owner | Linked purchase or receipt, amount and currency | Bill `ISSUED` |
| `VoidBill` | Owner | Reason required | `VOIDED`. Row kept |

On-hand for a lot is the sum of `quantity_signed`. There is no command to set on-hand.

## Quality, dispatch, customer bills

| Command | Who | Preconditions | Result |
| --- | --- | --- | --- |
| `RecordInspection` | Master | Required checklist fields present. Result quantities do not overlap and do not exceed inspected quantity | Disposition stored |
| `ReleaseAfterRework` | Master | New inspection against the rework quantity | Released quantity increases once |
| `PackReleased` | Owner | Quantity ≤ released and not yet packed | Packing unit `PACKED` |
| `ConfirmDispatch` | Owner | Lines only from released unpacked quantity. Idempotency key. Quantity ≤ remaining released | `CONFIRMED` dispatch. Overship returns `OVERSHIP`. Held cloth returns `HELD` |
| `IssueCustomerBill` | Owner | Dispatch `CONFIRMED` | Bill linked to that dispatch |

## Preparation and outside work

| Command | Who | Preconditions | Result |
| --- | --- | --- | --- |
| `SendToVendor` | Owner | Lot on hand, idempotency key | `PROCESSING_SEND`. Vendor balance increases once |
| `ReceiveFromVendor` | Owner | Quantity ≤ still at vendor | `PROCESSING_RETURN`. Outstanding visible |
| `RecordProcessLoss` | Owner | Disposition required | Loss posted. Job cannot be `RECONCILED` without it |
| `CompletePreparation` | Master | Input lots allocated | Beam linked to inputs. Loss requires disposition |

## Pay and closure

| Command | Who | Preconditions | Result |
| --- | --- | --- | --- |
| `RecordAdvance` | Owner | Worker active, amount > 0 | Open advance |
| `CalculateSettlement` | Owner | Rate card covers each work date. Rounding configured or no remainder | One settlement per worker per period. Second call returns the same settlement |
| `ApproveSettlement` | Owner | Status `CALCULATED` or `REVIEWED`. Approver is not the worker whose dispute is being cleared | `APPROVED` |
| `PaySettlement` | Owner | `APPROVED`, idempotency key | `PAID`. Repeat does not pay again |
| `CloseOrder` | Owner | Ordered, made, and shipped figures reconcile, and yarn for the order reconciles | `CLOSED`. Otherwise `RECONCILIATION_OPEN` unless `exception_reason` is present |

## Query reads

- `OrderProgress`: ordered, woven, inspected, accepted, reworked, rejected, packed, dispatched, outstanding. Separate numbers.
- `LotLedger`: movements and derived balance.
- `DailyOutput`: by order and by worker for a date.
- `FactoryHome`: overdue orders, shortages, holds, loom assignments, settlement exceptions. Scoped to the actor's factories.

## Errors

Stable codes, each with a human message: `UNAUTHENTICATED`, `FORBIDDEN_FACTORY`, `SAMPLE_REQUIRED`, `LOOM_CONFLICT`, `UNIT_REJECTED`, `OVERSHIP`, `HELD`, `IDEMPOTENT_REPLAY`, `RECONCILIATION_OPEN`, `RULE_UNCONFIGURED`, `VERSION_CONFLICT`, `IMMUTABLE`.
