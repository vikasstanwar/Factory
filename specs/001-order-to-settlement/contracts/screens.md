# Screen contract

One phone application. After sign-in the shell follows the actor's role, using the navigation in `docs/interface-design.md`. A person with two roles switches role in More. Tabs are not mixed.

Owner / Director and Weaving master are the first shells to build. The other shells below are part of this feature and are built with the slice that needs them.

Labels are short, English, and live in string resources. Quantities always show the unit beside the number. Dates and shifts default to today and the current shift. Status is a word, not a colored card. Lists put search and filter chips above the cards. A detail screen has one sticky primary action. Visual tokens are in `docs/interface-design.md`.

## Sign in

- One card with four PIN boxes. The phone keyboard enters one digit in each. The fourth digit submits.
- Failure says the sign-in failed and clears the PIN.
- The seed PIN is not printed on the screen.
- There is no control that swaps accounts without signing in.
- Success opens that role's home.

## Shells

| Role | Tabs |
| --- | --- |
| Owner | Home, Orders, Yarn, Dispatch, More |
| Master | Today, Looms, Output, Quality only if the route assigns inspection |
| Order coordinator | Orders, Samples, More |
| Sample coordinator | Samples, More |
| Procurement | Purchases, Receipts, Suppliers, More |
| Storekeeper | To receive, Lots, Adjustments, More |
| Processing coordinator | Vendor jobs, Outstanding, More |
| Preparation supervisor | Beams, Jobs, More |
| Inspector | To inspect, Holds, More |
| Finishing | To finish, Packed, More |
| Dispatch | To ship, Shipments, More |
| Accounts | Periods, Advances, Approvals, More |
| Worker | My jobs, My output |
| Factory admin | Setup, Rates, More |

More holds the profile, reports, and sign-out. The owner's More menu and the factory admin Setup tab are the same three tiles: Add party, Add looms, and Add worker. The master's Looms tab assigns registered machines and has no Add.

## Owner home

Summary cards, each opening the record:

- Active and overdue orders
- Material shortages
- Quality holds
- Today's loom assignments
- Settlement exceptions

Order progress on a detail screen lists ordered, woven, inspected, released, dispatched, and outstanding as separate rows.

## Master home

- Orders ready to weave
- Today's loom board
- Output still to confirm

The master does not see pay approval, bill void, stock reversal, or order close. Inspection appears only when the route assigns that step.

## Role screens

| Screen | Role | Sticky action |
| --- | --- | --- |
| Requesting parties | Factory admin, owner | Add |
| Looms, the machine register | Factory admin, owner | Add |
| Workers | Factory admin, owner | Add |
| Order list and detail, sample history | Order coordinator | Confirm |
| Sample revision and evidence | Sample coordinator | Submit. Approve only with evidence and permission |
| Yarn purchase | Procurement | Raise purchase |
| Receipt, supplier document, supplier bill | Storekeeper, procurement for the bill | Receive |
| Lot ledger | Storekeeper | Correct, which asks a different person to approve |
| Vendor send and return | Processing coordinator | Send or receive |
| Beam job | Preparation supervisor | Complete |
| Loom board and daily output | Master | Assign or Confirm. Pickers list registered available looms and active workers. There is no field for a new name or a new loom number |
| Own output | Worker | Report, when enabled |
| Inspection | Inspector | Hold, release, or rework |
| Packing | Finishing | Pack released quantity only |
| Dispatch, challan, customer bill | Dispatch clerk | Ship |
| Pay period | Accounts | Calculate. Approve and Pay are a separate permission |
| Masters | Factory admin, owner | Save |
| Close | Owner | Close, or close with an empty reason field |
| Audit | Owner, system admin | None. Rows are not editable |

## Shared behavior

- A refused action shows the plain error from `docs/fsd.md` and stays disabled.
- Lists search by reference, party, and product.
- A factory the user cannot access does not appear in any picker.
- Held cloth does not appear in the dispatch picker.
