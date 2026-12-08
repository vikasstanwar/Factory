---
name: factory-interface
description: >-
  Applies the Factory phone interface, a Booking.com-inspired layout with a
  blue top 40 percent, gray canvas, white cards, blue primary actions, search,
  filter chips, and bottom navigation. Use before creating or changing any Factory screen, control,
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
| Blue | `#003B95` | Top 40 percent of a usual signed-in screen, scrolling with the page until it passes the fixed header. On Party, Looms, Workers, Worker earnings, Reports, and long forms, only the fixed header. Sign-in title |
| Action | `#006CE4` | The one filled button, links, selected chip |
| OnAction | `#FFFFFF` | Label on Action |
| On band | `Blue.contrastColor()` | Text and icons drawn on the band. White while Blue is `#003B95`. If Blue changes, this color changes with it |
| Hold | `#B45309` | Held, disputed, overdue text |
| Good | `#067647` | Confirmed, released, paid text |
| Bad | `#C2410C` | Errors |
| Chip | `#E8F1FB` | Unselected chip fill |

No second accent. No status-colored card fills. Tiles and sections keep an 8dp corner and a soft shadow. Fields do not. Cards stay at 8dp. Buttons are small capsules: corner radius half the height, 14sp semibold, 14dp horizontal padding, 6dp vertical padding. Page margin 16dp. Rows and fields stay at least 48dp. Buttons are the exception and stay small.

## Layout

- Sign-in stays on the canvas. The PIN is four boxes. The phone keyboard enters one digit in each box. The fourth digit signs the person in. A wrong PIN clears the boxes. The digits are not shown.
- After sign-in, the usual page starts 40 percent Blue and 60 percent white, including the area behind the status bar. The header stays fixed: the page title on the left, the mark centered, and the signed-in name with the role under it on the right. Title, name, role, and the header tabs use `Blue.contrastColor()`, which is white on the current blue. The mark in that row is a white plate with the blue drawing. Any other text or icon that sits on the band, and is not inside a white card, field, chip, or button, uses that same contrast color. A heading, count, or empty line does this while it is on the band, and returns to its own ink, muted, or status color once it has scrolled onto the white part of the page. Do not hardcode white for that text. Text on a white card, field, chip, or button keeps its own color. For the owner and the factory admin, a horizontal tab row sits on the blue directly under that row: Party, Looms, and Workers, and the owner also has Worker earnings and Reports. Reports lists order progress, yarn, and output. More does not list those cards. Each tab is a white icon and label. The open one has a white outline. These tabs have no captions. The blue below that header scrolls with the page and is clipped at the header, so it moves up and is gone once the page has passed it. The fixed header stays blue. The first cards cross from the blue onto the white while the blue is still on screen. On Party, Looms, Workers, and Worker earnings, and on a form with many fields, the blue is only the fixed header. The rest of that page is white. Side page margin stays 16dp. The page meets the bottom bar with no extra white band. The bottom bar stays white.
- The bottom menu is a white bar with no line and no white band above it. The page meets the menu directly. Each item is an icon and a label, Action when selected and InkMuted otherwise. Padding above and below the items is 2dp. Do not add a second inset or a colored indicator behind the selected item.
- Home scheduled deliveries are one section. Every open delivery is a row in that table, sorted by due date. The order shows the party under it, then the product, a short due date, and the quantity. An overdue due date is Hold.
- List: title, 48dp search, horizontal chips, then one white card per party. The party name is the heading. That party's orders are rows in a table under it. Tap a row to open the record. Do not put the party name under each order.
- A yarn order row shows received, consumed, and remaining. The received and consumed lines stay collapsed until that order's total is opened. A yarn receipt puts the yarn rate beside the value. The value is the rate times the quantity. It is calculated, not typed. Color is chosen from the yarn color list. Typing offers the matching colors, and the saved color is the primary colour and the shade together.
- A completed job-work invoice compares yarn received with delivered weight, both in kilograms, in a table. Only the kilograms beyond the allowed variance are valued at the yarn rate and shown as a row subtracted from the delivery total. A delivery is the product, quantity beside weight, or excess yarn returned to the party. Returned yarn is a line in the yarn section and comes out of the yarn compared with the delivered weight. Do not invent the percentage, the weight, or a conversion.
- The Party, Looms, and Workers tiles caption the count of each. Worker earnings captions this week's total payable and total paid, with no currency. Opening a tile still opens that list or the pay screen. A worker card leads with Active or Inactive. Mapped and Assigned sit on that same line. Mapped follows when that active worker is on a loom today. Assigned follows Mapped when that worker is also on an order today. On a party or a worker, the owner and the factory admin see Edit. Edit changes the stored fields and adds more contacts. Each extra contact is a name and a phone on one row, and that row ends with Remove on the left and Add contact on the right. Remove asks first.
- A worker's pay row is payable, paid, and remaining. Opening it keeps those columns. Each production shows the order and the quantity under the worker, and the payable in the payable column. Each payment shows in the paid column. The total closes that table. Payment date and the amount sit side by side below a gap.
- Dispatch lists one card per party. Each dispatch has one ID and can hold several items. The ID and its status sit on the same row as the first item, beside the order, what was delivered, and the quantity. Further items of that ID continue on the next rows, with the ID left blank. Opening the ID sets the status to done, partially done, or returned, and records the name of the person who receives it, a comment, and an optional photo. Deliver opens one form for that party. Each item is an order, then the product or the yarn on hand for that order. A product delivery can be part of the order. The order is complete when the delivered quantity reaches the ordered quantity. Product quantity sits beside weight. Every item ends in one row: minus on the left when there is more than one item, plus on the right of every item. Plus adds another item after that one. Minus asks before it removes the item. Save is a small capsule centered under the items, clear of the plus.
- Detail: reference, status, stacked section cards, one sticky primary verb. No Back link. The phone back button returns. An order whose status is Open does not show Generate invoice. Deliver appears only when the order is in Production, not before. After the order leaves Open, Generate invoice sits at the bottom, and Deliver joins it once the order is in Production. Each is a larger capsule aligned to the trailing edge, with the step under them when there is one. The weaving master sees that same order list and does not see the order rate or the worker rate. The master assigns a loom and a worker, and moves the order from open to yarn preparation, then loom setup, then production. The owner, the master, and the production supervisor can add another mapping on an order that already has one, through production. End assignment and Assign another mapping sit on one row on that mapping. End assignment asks for a reason, then sets the end date to today. On a loom and on a worker, End assignment asks for a reason, then sets that end date to today, and Add assignment opens another one. Hold sits with those buttons, also trailing, for the owner, the order coordinator, and the weaving master. It asks for a reason and a comment before the order is held. While the order is on hold, Resume sits in that place. The quality inspector has Home, Production, Hold, and More. Home shows what to collect today, and the counts of orders in production, production collected today, orders to collect today, and orders on hold. Production lists the orders in production and the collection recorded for them. Report production opens the same form the owner uses, listing those orders rather than every order, and records the quantity. Hold lists the orders on hold. The production supervisor keeps a home of today's collection, the other orders in production, and the completed orders, plus the weaving master's orders, looms, and yarn. The order rate stays hidden from the supervisor. The worker rate, the payable, and the payments are visible from More. The supervisor does not record a payment. It shows the hold reason and asks for a justification, stores that note with the reason, and returns the order to the status it had before the hold. The reasons are Yarn available, Waiting for yarn, Yarn problem, Payment problem, and Others, plus any reason already used, and Add a reason for a new one. They are larger capsules than the small pills: at least 44dp tall, 16sp semibold, 20dp horizontal and 12dp vertical padding. Assigning a loom and the other order steps stay available.
- Entry: label above the field. Two related choices sit on one line, each a dropdown. Quantity and unit sit on one row. The unit is a dropdown of meters, feet, or piece. Order rate and rate basis sit on one row. Rate basis is a dropdown: per and per square when the unit is a length, and per piece when the unit is piece. The order type is a dropdown of purchase order or job work. Job work puts the allowed variance beside it. Quantity and unit, and order rate and rate basis, are two equal columns. Each column is a label with 4dp above a 48dp box. Decimal keyboard for quantities. Recording production puts the unit dropdown on the same row as the quantity. It opens on Pieces, and meters is the other choice. Choosing rejected or rework opens a comment under the result, and that comment is required. Good hides the comment. A date that belongs to a mapping sits on that mapping, and the start date opens on today.
- A mapping that can be repeated ends in one row. Remove is on the left. Add another is on the right. `Arrangement.SpaceBetween` keeps them apart, with 16dp above the row. Remove is a small Bad capsule. Add another is a small Action capsule. Both labels are OnAction. Neither is full width, and neither replaces the sticky primary. Add on Orders, Receive yarn, and Deliver on Dispatch are the larger trailing capsule: at least 44dp tall, 16sp semibold, 20dp horizontal and 12dp vertical padding. They float on the page. Nothing paints a white bar behind them, so the page shows through beside and under the capsule. Other sticky verbs stay the small capsule, trailing, not a full-width bar.
- Remove does not delete on the first tap. A prompt asks, with Remove in Bad and No in InkMuted. No, and dismissing the prompt, leaves the mapping.
- Bottom navigation: 4 or 5 items, icon plus label, on the white bar described above.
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
