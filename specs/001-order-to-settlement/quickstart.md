# Quickstart

Validates the order-to-settlement loop on a local Android or iOS build. No server and no network are required.

## Prerequisites

- Android Studio or a JDK plus Android SDK sufficient for the project Gradle wrapper.
- Xcode for the iOS host.
- A simulator or device.

## Setup

From the repository root, after the Gradle wrapper exists:

```bash
./gradlew :shared:allTests
./gradlew :composeApp:assembleDebug
```

iOS: open `iosApp` in Xcode and run the shared scheme on a simulator.

Sign in as the seeded user for the role under test. The seed lives with the foundation slice and creates one factory, one user per role in `docs/prd.md`, one customer, one worker, and one loom. It does not seed a wastage percent, a currency, or a rate. The pay scenario below configures a rate card first.

## Scenarios

Each scenario passes only when the shared test and the matching screen agree.

0. **Register the floor.** As the factory admin, open Setup and add a requesting party, loom 1, loom 2, and one worker. A second party with the same name is refused. The worker has no rate and no sign-in. Retire is refused if loom 1 still has an open allocation. The owner sees the same three tiles in More. The master assigns only loom 1 and that worker, and cannot type a new loom number or a new person. The order coordinator cannot add a party, a loom, or a worker.
1. **New product.** As the order coordinator, create an order for the party from scenario 0. As the sample coordinator, submit a sample, record feedback, and submit a second revision. Try to plan it. Planning is refused. Approve the latest version with evidence. Planning becomes available. History shows both revisions. The sample coordinator cannot approve without evidence.
2. **Repeat product.** Confirm an order that reuses an approved specification. It can be planned without a new sample.
3. **Two receipts.** As procurement, raise a yarn purchase for 100 kg. As the storekeeper, receive 40 kg and 60 kg. Retry the second receipt with the same idempotency key. On hand is 100 kg. Outstanding is 0. A supplier bill on the second receipt is visible. An adjustment creator cannot approve that adjustment.
4. **Vendor.** Send 50 kg out. Receive 35 kg. Outstanding is 15 kg. Record 5 kg loss with a disposition. Outstanding is 10 kg. A second send with the same key does not change the vendor balance.
5. **Loom conflict.** Assign loom 1 for a shift. Assign loom 1 again for an overlapping time. The second assignment is refused. An owner override with a reason is kept on the allocation.
6. **Correction.** Confirm output, then correct the good quantity with a reason. The original entry is still readable.
7. **Hold.** Fail inspection. Dispatch of that cloth is refused. After rework and a passing reinspection, only the released quantity can ship, and the original output is not duplicated.
8. **Two shipments.** Release 80 units. Ship 30 and 50, each with a customer bill. A further unit is refused. Repeating the second confirmation does not change the balance.
9. **Pay.** As accounts, configure a per-piece rate. Confirm 10 pieces and dispute 2. Record an advance. Calculate twice. Gross uses 10 pieces. The advance reduces net once. A different approver approves and pays. A second payment does not change the paid total. The paid settlement cannot be edited. The calculator cannot approve when both roles exist.
10. **Close.** Close is refused while yarn or quantity is open. An owner exception with a reason closes the order and remains in history.
11. **Other factory.** Sign in as a user of factory A and open a factory B reference. No rows are shown and no write succeeds.
12. **Units.** Submit a quantity with no unit, and submit a kg-to-piece conversion that is not signed off. Both are refused.

## Expected automated entry

`./gradlew :shared:allTests` is green, including the twelve scenarios above. A failed business rule fails the test, not a mocked success.
