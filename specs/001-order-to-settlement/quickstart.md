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

Sign in as the seeded owner, then as the seeded master. The seed lives with the foundation slice and creates one factory, one owner, one master, one customer, one worker, and one loom. It does not seed a wastage percent or a rate. The pay scenario below configures a rate card first.

## Scenarios

Each scenario passes only when the shared test and the matching screen agree.

1. **New product.** As owner, create an order, submit a sample, record feedback, submit a second revision, and try to plan it. Planning is refused. Approve the latest version. Planning becomes available. History shows both revisions.
2. **Repeat product.** Confirm an order that reuses an approved specification. It can be planned without a new sample.
3. **Two receipts.** Raise a yarn purchase for 100 kg. Receive 40 kg and 60 kg. Retry the second receipt with the same idempotency key. On hand is 100 kg. Outstanding is 0. A supplier bill on the second receipt is visible.
4. **Vendor.** Send 50 kg out. Receive 35 kg. Outstanding is 15 kg. Record 5 kg loss with a disposition. Outstanding is 10 kg. A second send with the same key does not change the vendor balance.
5. **Loom conflict.** Assign loom 1 for a shift. Assign loom 1 again for an overlapping time. The second assignment is refused. An owner override with a reason is kept on the allocation.
6. **Correction.** Confirm output, then correct the good quantity with a reason. The original entry is still readable.
7. **Hold.** Fail inspection. Dispatch of that cloth is refused. After rework and a passing reinspection, only the released quantity can ship, and the original output is not duplicated.
8. **Two shipments.** Release 80 units. Ship 30 and 50, each with a customer bill. A further unit is refused. Repeating the second confirmation does not change the balance.
9. **Pay.** Configure a per-piece rate. Confirm 10 pieces and dispute 2. Record an advance. Calculate twice. Gross uses 10 pieces. The advance reduces net once. Approve and pay. A second payment does not change the paid total. The paid settlement cannot be edited.
10. **Close.** Close is refused while yarn or quantity is open. An owner exception with a reason closes the order and remains in history.
11. **Other factory.** Sign in as a user of factory A and open a factory B reference. No rows are shown and no write succeeds.
12. **Units.** Submit a quantity with no unit, and submit a kg-to-piece conversion that is not signed off. Both are refused.

## Expected automated entry

`./gradlew :shared:allTests` is green, including the twelve scenarios above. A failed business rule fails the test, not a mocked success.
