# Screen contract

One phone application. After sign-in the shell follows the actor's role. An owner who is also given master permission still sees owner actions. A master does not see purchasing, bills, settlement approval, or order close.

Labels are short, English, and live in string resources. Quantities always show the unit beside the number. Dates and shifts default to today and the current shift. Status is visible on the order and the job.

## Sign in

- Login name and password.
- Failure says the sign-in failed, without revealing which field was wrong.
- Success opens the owner home or the master home.

## Owner home

Shows counts and lists, each row opening the record:

- Active and overdue orders
- Material shortages
- Quality holds
- Today's loom assignments
- Settlement exceptions

## Owner sections

1. **Masters.** Factories, locations, looms, workers, customers, suppliers, products, specification versions, units, routes, rate cards, inspection checklists.
2. **Orders.** List and detail, lines, sample history, approval, progress.
3. **Yarn.** Purchase list and detail, partial receipt, lot ledger, supplier bill.
4. **Dispatch.** Released cloth picker, partial shipment, challan, transporter, customer bill.
5. **Pay.** Earning lines, advances, disputes, period calculation, approval, payment.
6. **Close.** Reconciliation for one order. Close, or close with a reason.

## Master home

- Orders ready to weave
- Today's loom board
- Output still to confirm
- Inspections waiting

## Master sections

1. **Board.** Assign loom and worker. Overlap is explained on the screen when refused.
2. **Output.** Good, rejected, rework, unit, shift. Confirm. Correct with a reason.
3. **Inspection.** Checklist, hold, reject, rework, release.
4. **Preparation.** Beam jobs and vendor balances the owner has opened. The master can complete preparation. The master cannot send new vendor lots unless also granted that permission.

## Shared behavior

- A refused action shows the stable error message from the use-case contract.
- Lists search by reference, party, and product.
- The master never sees a control for pay approval, bill void, stock reversal, or order close.
- A second factory the user cannot access does not appear in any picker.
