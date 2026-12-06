# Use-case contract

These are the operations the shared domain exposes. Screens call these. They do not talk to the database. A later HTTP API may mirror the same names. This release does not open a port.

Every command takes `actor_id` and `factory_id`. The implementation rejects the command when the actor has no access to that factory. Commands that post stock, bills, dispatches, or payments take an `idempotency_key`. A repeated key returns the original result and does not post again. Conflicts on `version` reject the write.

Money and quantity fields are decimal text plus `currency_code` or `uom_code`. Missing unit, float input, or an unsigned conversion is `UNIT_REJECTED`.

## Setup (WF-00)

These commands do not post stock or money. They do not accept a rate. A repeated register of the same trimmed name, or the same loom number, is refused. It is not treated as a successful replay.

| Command | Who | Preconditions | Result |
| --- | --- | --- | --- |
| `RegisterRequestingParty` | Factory admin, owner | Name present. No other `CUSTOMER` in the factory has that trimmed name | Party `ACTIVE` |
| `DeactivateRequestingParty` | Factory admin, owner | Party is `CUSTOMER` | `INACTIVE`. Existing orders keep the party |
| `RegisterLoom` | Factory admin, owner | Loom number present and unique in the factory | Machine `AVAILABLE` |
| `SetLoomStatus` | Factory admin, owner | `RETIRED` only when no allocation on that loom is still open | `AVAILABLE`, `DOWN`, or `RETIRED` |
| `RegisterWorker` | Factory admin, owner | Name present. No other `WORKER` in the factory has that trimmed name. Actor is not that worker | Party `ACTIVE`. No user and no PIN |
| `DeactivateWorker` | Factory admin, owner | Actor is not the worker | `INACTIVE` |

`CreateCustomerOrder` requires the party to be an `ACTIVE` customer. `AllocateLoom` requires the machine to be `AVAILABLE`. `AssignWorker` requires the worker to be `ACTIVE`. The master is not in the Who column above.

## Orders and samples

| Command | Who | Preconditions | Result |
| --- | --- | --- | --- |
| `CreateCustomerOrder` | Order coordinator | Customer and factory active | Order `DRAFT` |
| `AddOrderLine` | Order coordinator | Order `DRAFT` or `CONFIRMED` and not in production | Line with quantity and unit required |
| `ConfirmOrder` | Order coordinator | At least one line | `CONFIRMED` or `SAMPLE_PENDING` |
| `SubmitSample` | Sample coordinator | Line exists | New revision; prior revisions kept |
| `RecordSampleFeedback` | Order coordinator | Sample `SUBMITTED` or `RESUBMITTED` | `REVISION_REQUIRED`, feedback kept |
| `ApproveSample` | Order coordinator or owner, with evidence | Evidence note or attachment ref present. Sample coordinator cannot self-approve | Sample `APPROVED`; line may become `READY` |
| `AuthorizeSampleException` | Owner | Reason required | Line may become `READY` without approval |
| `ReleaseForPlanning` | Order coordinator | Approved sample or exception, or policy allows an existing approved spec | Line plannable. Refused with `SAMPLE_REQUIRED` otherwise |

Editing an approved specification is `ReviseSpecification`, which inserts a new version and leaves the approved row unchanged.

## Production

| Command | Who | Preconditions | Result |
| --- | --- | --- | --- |
| `AllocateLoom` | Master | Line plannable, machine `AVAILABLE` | Allocation. Overlap returns `LOOM_CONFLICT` unless `override_reason` is present and the actor is an owner |
| `AssignWorker` | Master | Allocation exists, worker active | Assignment linked to a rate card |
| `RecordOutput` | Master, or worker when reporting is enabled | Assignment covers the work date | Entry `SUBMITTED` with good, rejected, rework, and unit |
| `ConfirmOutput` | Master | Entry `SUBMITTED` | `CONFIRMED`. Actor, time stored |
| `CorrectOutput` | Master | Reason required | Original kept. Adjustment inserted |
| `DisputeOutput` | Master or accounts | Entry `CONFIRMED`. The worker cannot dispute-clear their own output | `DISPUTED`. Excluded from pay |

## Yarn, stock, supplier bills

| Command | Who | Preconditions | Result |
| --- | --- | --- | --- |
| `CreateYarnPurchase` | Procurement | Supplier, spec, quantity, unit, price | Purchase `OPEN` |
| `ReceiveYarn` | Storekeeper | Purchase open, quantity > 0, unit present, idempotency key | Lot and one `RECEIPT` movement. Repeat key does not add stock |
| `ReceiveCustomerYarn` | Storekeeper | `ownership = CUSTOMER` and customer id | Lot owned by the customer |
| `ReverseMovement` | Storekeeper creates, a different authorized user approves | Reason required. Creator and approver differ | New `ADJUSTMENT` movement. Original untouched |
| `IssueSupplierBill` | Procurement | Linked purchase or receipt, amount and currency | Bill `ISSUED` |
| `VoidBill` | Procurement or owner | Reason required | `VOIDED`. Row kept |

On-hand for a lot is the sum of `quantity_signed`. There is no command to set on-hand.

## Quality, dispatch, customer bills

| Command | Who | Preconditions | Result |
| --- | --- | --- | --- |
| `RecordInspection` | Quality inspector, or master when the route assigns inspection | Required checklist fields present. Result quantities do not overlap and do not exceed inspected quantity | Disposition stored |
| `ReleaseAfterRework` | Quality inspector | New inspection against the rework quantity | Released quantity increases once |
| `PackReleased` | Finishing operator | Quantity ≤ released and not yet packed | Packing unit `PACKED` |
| `ConfirmDispatch` | Dispatch clerk | Lines only from released unpacked quantity. Idempotency key. Quantity ≤ remaining released | `CONFIRMED` dispatch. Overship returns `OVERSHIP`. Held cloth returns `HELD` |
| `IssueCustomerBill` | Dispatch clerk | Dispatch `CONFIRMED` | Bill linked to that dispatch |

## Preparation and outside work

| Command | Who | Preconditions | Result |
| --- | --- | --- | --- |
| `SendToVendor` | Processing coordinator | Lot on hand, idempotency key | `PROCESSING_SEND`. Vendor balance increases once |
| `ReceiveFromVendor` | Processing coordinator | Quantity ≤ still at vendor | `PROCESSING_RETURN`. Outstanding visible |
| `RecordProcessLoss` | Processing coordinator | Disposition required | Loss posted. Job cannot be `RECONCILED` without it |
| `CompletePreparation` | Preparation supervisor | Input lots allocated | Beam linked to inputs. Loss requires disposition |

## Pay and closure

| Command | Who | Preconditions | Result |
| --- | --- | --- | --- |
| `RecordAdvance` | Accounts | Worker active, amount > 0 | Open advance |
| `CalculateSettlement` | Accounts | Rate card covers each work date. Rounding configured or no remainder | One settlement per worker per period. Second call returns the same settlement |
| `ApproveSettlement` | Accounts approver or owner, not the calculator when both roles exist | Status `CALCULATED` or `REVIEWED`. Approver is not the worker whose dispute is being cleared | `APPROVED` |
| `PaySettlement` | Accounts approver | `APPROVED`, idempotency key | `PAID`. Repeat does not pay again |
| `CloseOrder` | Owner | Ordered, made, and shipped figures reconcile, and yarn for the order reconciles | `CLOSED`. Otherwise `RECONCILIATION_OPEN` unless `exception_reason` is present |

## Query reads

- `OrderProgress`: ordered, woven, inspected, accepted, reworked, rejected, packed, dispatched, outstanding. Separate numbers.
- `LotLedger`: movements and derived balance.
- `DailyOutput`: by order and by worker for a date.
- `FactoryHome`: overdue orders, shortages, holds, loom assignments, settlement exceptions. Scoped to the actor's factories.

## Errors

Stable codes, each with a human message: `UNAUTHENTICATED`, `FORBIDDEN_FACTORY`, `SAMPLE_REQUIRED`, `LOOM_CONFLICT`, `UNIT_REJECTED`, `OVERSHIP`, `HELD`, `IDEMPOTENT_REPLAY`, `RECONCILIATION_OPEN`, `RULE_UNCONFIGURED`, `VERSION_CONFLICT`, `IMMUTABLE`.
