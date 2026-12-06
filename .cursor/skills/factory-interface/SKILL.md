---
name: factory-interface
description: >-
  Applies the Factory phone interface, a Booking.com-inspired layout of gray
  canvas, white cards, blue primary actions, search, filter chips, and bottom
  navigation. Use before creating or changing any Factory screen, control,
  button, table, or layout. Read this skill for design elements and layout
  specifications first.
---

# Factory interface

Read `docs/interface-design.md` before editing a screen. Functional behavior comes from `docs/fsd.md`. This skill is the visual system only.

The product is not Booking.com. Do not copy that name, logo, illustrations, or urgency tactics (fake scarcity, hidden totals, pre-checked extras).

## Before writing UI

1. Name the role and the one job of the screen (list, detail, or entry).
2. Use the shell in the interface design. Owner and master do not share one home.
3. Put strings in `composeApp/src/commonMain/composeResources/values/strings.xml`.

## Tokens

Define these once in `composeApp/src/commonMain/kotlin/factory/ops/ui/theme/FactoryTheme.kt` and use only them. Replace the teal `FactoryBlue` (`#155E75`) in `App.kt`.

| Token | Hex | Use |
| --- | --- | --- |
| Canvas | `#F2F6FA` | Page |
| Surface | `#FFFFFF` | Card, sheet, field |
| Ink | `#1A1A1A` | Text, quantities |
| InkMuted | `#5C6B7A` | Labels |
| Line | `#E7EEF5` | 1dp border |
| Blue | `#003B95` | Sign-in title, rare emphasis |
| Action | `#006CE4` | The one filled button, links, selected chip |
| OnAction | `#FFFFFF` | Label on Action |
| Hold | `#B45309` | Held, disputed, overdue text |
| Good | `#067647` | Confirmed, released, paid text |
| Bad | `#C2410C` | Errors |
| Chip | `#E8F1FB` | Unselected chip fill |

No second accent. No status-colored card fills. No drop shadows. Cards stay at 8dp. Buttons are small capsules: corner radius half the height, 14sp semibold, 14dp horizontal padding, 6dp vertical padding. Page margin 16dp. Rows and fields stay at least 48dp. Buttons are the exception and stay small.

## Layout

- Home scheduled deliveries are one section. Every open delivery is a row in that table, sorted by due date. The order shows the party under it, then the product, a short due date, and the quantity. An overdue due date is Hold.
- List: title, 48dp search, horizontal chips, then one white card per party. The party name is the heading. That party's orders are rows in a table under it. Tap a row to open the record. Do not put the party name under each order.
- A yarn order row shows received, consumed, and remaining. The received and consumed lines stay collapsed until that order's total is opened. A yarn receipt puts the yarn rate beside the value. The value is the rate times the quantity. It is calculated, not typed.
- A completed job-work invoice compares yarn received with delivered weight, both in kilograms, in a table. Only the kilograms beyond the allowed variance are valued at the yarn rate and shown as a row subtracted from the delivery total. A delivery is the product, quantity beside weight, or excess yarn returned to the party. Returned yarn is a line in the yarn section and comes out of the yarn compared with the delivered weight. Do not invent the percentage, the weight, or a conversion.
- A worker's pay row is payable, paid, and remaining. Opening it keeps those columns. Each production shows the order and the quantity under the worker, and the payable in the payable column. Each payment shows in the paid column. The total closes that table. Payment date and the amount sit side by side below a gap.
- Dispatch lists one card per party. Each dispatch has one ID and can hold several items. The ID and its status sit on the same row as the first item, beside the order, what was delivered, and the quantity. Further items of that ID continue on the next rows, with the ID left blank. Opening the ID sets the status to done, partially done, or returned, and records the name of the person who receives it, a comment, and an optional photo. Deliver opens one form for that party. Each item is an order, then the product or the yarn on hand for that order. A product delivery can be part of the order. The order is complete when the delivered quantity reaches the ordered quantity. Product quantity sits beside weight. Every item ends in one row: minus on the left when there is more than one item, plus on the right of every item. Plus adds another item after that one. Minus asks before it removes the item. Save is a small capsule centered under the items, clear of the plus.
- Detail: back, reference, status, stacked section cards, one sticky primary verb.
- Entry: label above the field. Two related choices sit on one line, each a dropdown. Quantity and unit sit on one row. The unit is a dropdown of meters, feet, or piece. Order rate and rate basis sit on one row. Rate basis is a dropdown: per and per square when the unit is a length, and per piece when the unit is piece. The order type is a dropdown of purchase order or job work. Job work puts the allowed variance beside it. Quantity and unit, and order rate and rate basis, are two equal columns. Each column is a label with 4dp above a 48dp box. Decimal keyboard for quantities. A date that belongs to a mapping sits on that mapping, and the start date opens on today.
- A mapping that can be repeated ends in one row. Remove is on the left. Add another is on the right. `Arrangement.SpaceBetween` keeps them apart, with 16dp above the row. Remove is a small Bad capsule. Add another is a small Action capsule. Both labels are OnAction. Neither is full width, and neither replaces the sticky primary. The sticky primary is the same small capsule, trailing, not a full-width bar.
- Remove does not delete on the first tap. A prompt asks, with Remove in Bad and No in InkMuted. No, and dismissing the prompt, leaves the mapping.
- Bottom navigation: 4 or 5 items, icon plus label, Action when selected.
- Disabled illegal actions stay visible with the FSD error sentence. Do not clear the form on failure.

## Do not

- Center a welcome column and call it a home.
- Print the seed password on the sign-in screen.
- Add a control that swaps owner and master without signing in.
- Collapse ordered, woven, released, and dispatched into one percentage.
- Invent a wastage default, a rate, or a conversion on a screen.

## Done when

- Colors come from `FactoryTheme`.
- The screen matches one row of the screen map in `docs/interface-design.md`.
- A quantity without a unit cannot be submitted.
- Width 320dp does not scroll horizontally, except the chip row.

## Component anatomy

See [components.md](components.md).
