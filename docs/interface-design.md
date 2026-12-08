# Interface Design

**Product:** Weaving Factory Operations Platform
**Status:** The visual contract for every phone screen.
**Inspiration:** The Booking.com mobile app: a gray canvas, white cards, a strong blue action, search at the top of a list, filter chips, a sticky primary action, and a bottom navigation. This product does not use the Booking.com name, logo, illustrations, or marketing site.
**Not copied:** Fake scarcity, countdown pressure, hidden totals, crossed-out prices, or any prompt that pushes a person to confirm before they can see the quantity and the unit.

The running app uses this visual system: canvas, white cards, blue action, and one shell per role. Screens that are not built yet stay empty, with the sticky action disabled.

## 1. Principles

1. One job per screen. A list finds a record. A detail does the next legal action.
2. The number and its unit are the loudest facts. Status is the next.
3. Buttons are small capsules with fully round ends. The primary action is one blue capsule, trailing at the bottom when the screen is a form or a confirmation. A repeated row can also show Remove on the left and Add another on the right, kept apart. Remove is a red capsule and asks before it deletes. Add another is a blue capsule. No leaves the row in place.
4. Search and filters sit above the list, not in a menu.
5. Refused actions stay on screen with the plain error from `docs/fsd.md`. The button does not pretend the write succeeded.
6. Fields and rows are at least 48dp. Buttons stay smaller: a capsule only as tall as its label. Page margin is 16dp. Text is at least 14sp except captions at 12sp.
7. English strings live in Compose resources. Layouts leave room for a longer Hindi string later.

## 2. Color

| Token | Hex | Use |
| --- | --- | --- |
| `canvas` | `#F2F6FA` | Page background |
| `surface` | `#FFFFFF` | Cards, sheets, fields |
| `ink` | `#1A1A1A` | Primary text and quantities |
| `inkMuted` | `#5C6B7A` | Labels, secondary facts |
| `line` | `#E7EEF5` | Card and divider lines |
| `blue` | `#003B95` | Navigation active, titles on the sign-in screen |
| `action` | `#006CE4` | Primary button, links, selected chip |
| `onAction` | `#FFFFFF` | Text on `action` and `blue` |
| `hold` | `#B45309` | Held, disputed, overdue |
| `good` | `#067647` | Released, paid, confirmed |
| `bad` | `#C2410C` | Rejected, overship, sign-in failure |
| `chip` | `#E8F1FB` | Unselected filter chip |

Do not introduce a second accent. Do not color entire cards by status. Put status in a small text label.

## 3. Type and space

Use the platform sans. Do not bundle a display font.

| Style | Size | Weight | Use |
| --- | --- | --- | --- |
| Screen title | 22sp | Semibold | Top of a detail or home |
| Section | 16sp | Semibold | Group label inside a screen |
| Body | 16sp | Regular | Names, instructions |
| Quantity | 20sp | Semibold | Amounts, with the unit in body text beside them |
| Meta | 14sp | Regular | Dates, units, secondary facts. Color `inkMuted` |
| Caption | 12sp | Regular | Timestamps, audit hints |

Space scale: 4, 8, 12, 16, 24. Cards padding 16. Gap between cards 8. Radius 8 on cards and fields. Radius 999 on chips. A card is white with a 1dp `line` border and a soft shadow. Fields do not take that shadow.

## 4. Shell

Sign-in is a single column on `canvas`. The blue mark is centered, with the word "Factory" in `blue` at 22sp under it. The mark is two gears above an open yarn shed. The PIN is four boxes under that. The phone keyboard enters one digit in each box. The fourth digit signs the person in. A wrong PIN clears the boxes and shows the error line. The PIN is not printed on the screen. There is no login name and no account-swap button. The phone back button steps back inside the app and does not leave it.

After sign-in, the usual page starts 40 percent `blue` and 60 percent white, including the area behind the status bar. The header stays fixed: the page title on the left, the mark centered, and the signed-in name with the role under it on the right. Title, name, and role use the contrasting color of the band, white on the current blue. The same contrast applies to every other text or icon sitting on that band outside a white card, field, chip, or button, and it follows the band color if that color changes. Text on a white card keeps its own color. The mark in that row is a white plate with the blue drawing. For the owner and the factory admin, a horizontal tab row sits on the blue directly under that row: Party, Looms, and Workers, and the owner also has Worker earnings. Each tab is a white icon and label with no caption. The open tab has a white outline. Tiles and sections carry a soft shadow and cross from the blue onto the white. The blue below the header scrolls with the page and disappears at the header's bottom edge. The header itself stays blue. On Party, Looms, Workers, and Worker earnings, and on a form with many fields, the blue stops at the bottom of that menu and the rest of the page is white. A bottom navigation of four or five items shows icon and label on a white bar. A 1dp `line` separates that bar from the screen. Padding above and below the items is 2dp. The active item is `action`. Inactive items are `inkMuted`.

| Shell | Items |
| --- | --- |
| Owner | Home, Orders, Yarn, Dispatch, More |
| Order coordinator | Orders, Samples, More |
| Sample coordinator | Samples, More |
| Master | Orders, Looms, Yarn, More |
| Procurement | Purchases, Receipts, Suppliers, More |
| Storekeeper | To receive, Lots, Adjustments, More |
| Processing coordinator | Vendor jobs, Outstanding, More |
| Production supervisor | Home, Orders, Looms, Yarn, More |
| Inspector | Home, Production, Hold, More |
| Finishing | To finish, Packed, More |
| Dispatch | To ship, Shipments, More |
| Accounts | Payments, Advances, Approvals, More |
| Worker | My jobs, My output |
| Factory admin | Setup, Rates, More |

Every screen shows the signed-in name and role in that header row. More opens with a profile card for that person, their role, and sign-out, then master data. The factory admin Setup tab and the owner's More menu use the tiles Party, Looms, and Workers. The owner also has Reports on that header row. It lists order progress, yarn, and output. Each captions its count. The owner's More menu also places Worker earnings beside those tiles, captioned with this week's total payable and total paid. The master's Looms tab assigns registered machines and does not add one. A role never sees another role's tab. A user with two roles gets a factory-and-role switcher in More, not a mixed set of buttons.

## 5. Patterns

**List.** Title, then a full-width search field 48dp tall, then a horizontal row of chips (status, date, factory). Then white cards. A card's first line is the reference. The second line is the party or product. The trailing side is the status word. The bottom line is the key quantity and unit. Tapping a card opens detail.

**Detail.** Reference as the title, status as meta. There is no Back link. The phone back button returns. Sections are stacked cards: parties, lines, quantities, documents, history. The sticky bar contains one primary verb: Confirm, Receive, Approve, Ship, Pay. If the action is illegal, the bar shows the reason and the button is disabled.

**Entry.** Labels sit above fields. Numeric fields use the decimal keyboard. The unit is a trailing control on the same row, not a hint buried below. Date and shift default to today and the current shift and are tappable rows that open a sheet.

**Sheet.** Filters, unit pickers, and exception reasons open a bottom sheet on `surface` with a title, the choices, and one action. An exception reason is an empty field until the person types it. It is never pre-filled.

**Empty.** One sentence and one action. No illustration that implies a feature we do not have.

**Progress.** On an order, show ordered, woven, inspected, released, dispatched, and outstanding as separate rows. Do not collapse them into one percent.

## 6. Screen map

These are the screens from `doc/AGENTS.md` section 8, drawn with the patterns above. Build Owner and Master first. The others use the same patterns when that role's slice is built.

| Screen | Shell | Layout |
| --- | --- | --- |
| Requesting parties | Factory admin, owner | Tile, then list and detail. Sticky action is Add. Edit on the detail changes the stored fields and adds more contacts. Each extra contact is a name and a phone on one row, and ends with Remove on the left and Add contact on the right. Remove asks first. Name required. No rate |
| Looms | Factory admin, owner | One card per machine number, tagged Assigned or Unassigned for today. Sticky action is Add. Opening a loom lists each worker assignment. End assignment asks for a reason, then sets that end date to today. Add assignment opens another worker and date range. The master loom board is not this screen |
| Workers | Factory admin, owner | List, then detail with work history and payment history. Each card leads with Active or Inactive. Mapped and Assigned sit on that same line, after the status. An active worker mapped to a loom today is tagged Mapped. Assigned follows Mapped, and only when that worker is also on an order today. Sticky action is Add. Edit on the detail changes the stored fields and adds more contacts, in the same row as a party. No rate and no PIN |
| Home | Owner | Summary tiles in two columns (open orders, orders in production, overdue orders, shortages, hold orders, quality holds, pay exceptions), then scheduled deliveries in one table, sorted by due date, with the party under the order, the product, a short due date, and the quantity, today's assigned looms, and today's production as one card per worker |
| Orders | Owner, coordinator | The list shows open orders, then closed orders, grouped by party. Each party lists its orders with the product, a short due date, the ordered quantity, the quantity delivered, and the status. Delivered quantity is the sum of that order's shipments, in the order's unit. The opened order shows the same delivered total beside the ordered quantity. Create opens the party list when tapped. Order date and due date sit on one line. Create needs an active party, dates, and one line, and can attach a product image. Quantity and unit sit on one line. The unit is a dropdown of meters, feet, or piece. Order rate and rate basis sit on one line. Rate basis is per or per square when the unit is a length, and per piece when the unit is piece. The order type is a dropdown of purchase order or job work. Job work puts the allowed variance, a percentage, on the same row. Quantity and unit sit in two equal columns, as do order rate and rate basis. Each column is a label and a 48dp box. The order status follows open, scheduled, yarn preparation, loom setup and getting, production, and completed. An order still marked open does not show Deliver or Generate invoice, and assigning a loom stays the step. Once the order has left open, Deliver and Generate invoice are pinned at the bottom as larger capsules, with the step action when there is one. Assign loom puts each mapping together: a loom dropdown, a worker dropdown, a start date, and an end date. The start date opens on today. Another mapping can be added, and it starts on today as well. On an order that already has a mapping, the owner, the coordinator, the master, and the production supervisor see End assignment and Assign another mapping together on that mapping, through production. End assignment asks for a reason before it sets the end date to today. The order becomes scheduled when a master, a loom, a worker, and a rate are all set. Complete order shows the ordered, produced, and delivered quantities. When produced or delivered is not the ordered quantity, a remark is required and the button stays disabled until that remark is written. Confirm sends a sample-required line to sample pending, and any other line to ready. Draft and unapproved sample orders cannot start weaving. Dispatch, closure, and pay stay refused until released cloth, reconciliation, and a rate exist. When the order is ready to be marked complete, Generate invoice opens the bill. The bill is a header and two tables, yarn received and delivery. Yarn and delivery quantities show the unit in brackets. Delivery also has a weight column, in kilograms, beside the quantity. Delivery is quantity, weight, the order rate, and the amount. The order rate is separate from the worker rate. Job work leaves the yarn cost off the bill. When that order is completed, the bill compares yarn received with delivered weight, both in kilograms. Yarn beyond the allowed variance, valued at the yarn rate, is subtracted from the delivery amount. Deliver records either the product, with quantity and weight, or excess yarn returned to the party. Returned yarn is a line in the yarn section and is removed from the yarn compared with the delivered weight. A missing weight or yarn rate leaves that amount unchanged. A purchase order records a yarn price on each receipt, and the bill adds that price times the quantity to the delivery amount. Print is a capsule on the bill. There is no currency |
| Sample | Coordinator | Revision list, feedback, evidence note, Approve or Request revision |
| Yarn purchases | Procurement | List, detail, Receive as the sticky action |
| Receipt | Storekeeper, procurement, owner, weaving master | The page lists yarn by party. Each party lists its orders, with received, consumed, and remaining kilograms. The R and C rows stay collapsed until that order's total is opened, then show a short date, the kilograms as a number, and the thread. Tapping a row opens every stored field: a receipt shows the yarn and the delivery, including the driver, and a consumed row shows the production. Receive Yarn opens one form with a Yarn section and a Delivery section. The party is chosen first, then one of that party's orders. Quantity in kilograms and a lot. The receipt is stored against that order. Type, count, quality, form, a photo, the delivery vehicle, and the driver are optional. Color is chosen from the yarn color list: typing offers the matching colors, and the saved color is the primary colour and the shade together. The yarn rate sits beside the value. The value is the rate times the quantity received, with no conversion. A job-work bill leaves that value off. A purchase-order bill includes it. The lot stays owned by that party |
| Lot ledger | Storekeeper | Movement rows. No edit control on a posted row. Correct opens an adjustment sheet |
| Vendor job | Processing coordinator | Sent, returned, outstanding, loss, charge |
| Beam | Preparation supervisor | Input lots and output beam |
| Loom board | Master, production supervisor | One card per loom with its current status. Opening a loom lists each worker assignment. End assignment asks for a reason, then sets that end date to today. The worker detail uses that same prompt. Add assignment opens another worker and date range. Add production opens the production form |
| Daily output | Master, inspector | The page shows the current production and has no entry boxes. Record production opens the form. The form collects a quantity with the unit beside it. The unit is a dropdown that opens on Pieces, and meters is the other choice. An optional weight in kilograms follows, then marks the quantity good, rejected, or rework. Rejected or rework opens a comment, and the line cannot be saved until that comment is entered. An image is optional. Payable is a good quantity times the matching rate. No currency |
| Inspection | Inspector | Checklist, five quantities, Hold / Release / Rework |
| Packing | Finishing | Released quantity offered. Held quantity absent |
| Dispatch | Owner, dispatch clerk | Deliveries grouped by party. Each dispatch has one ID. The ID and its status sit on the same row as the first item, and further items of that ID continue on the next rows. The status of the ID is in process until it is set to done, partially done, or returned. Opening the ID records the name of the person who receives it, a comment, and an optional photo. Deliver opens a form for one party. Each item chooses an order, then the product or the yarn still on hand for that order. The product can be delivered before the order is complete. The order is complete when the delivered quantity reaches the ordered quantity. Product quantity sits beside its weight. Plus on every item adds another item after it. Minus removes that item after a prompt. |
| Pay | Accounts, owner | One week, Monday through Sunday. The week's total payable sits above a table of payable, paid, and remaining for each worker. Opening a worker keeps those columns. Each production sits under the worker, with the order and the quantity, and its payable in the payable column. Each payment sits in the paid column. The total closes that table. Payment date and the amount sit side by side below a gap. Paying records the amount for that week, and the new payment appears in paid. No currency |
| Masters | Factory admin, owner | Grouped list into the catalog editors |
| Reports | Owner | A header tab. One report per card: order progress, yarn, and output. More does not list these cards. Worker earnings sits with the Party, Looms, and Workers tiles |
| Audit | Owner, system admin | Filterable list of events. Rows do not edit |

## 7. Motion and feedback

State changes are instant. Do not animate a quantity. A successful post replaces the sticky action with the new status. A failure leaves the typed values in the fields.

Loading a list uses three gray rows on `surface`, not a spinner that hides the chrome.

## 8. Checklist before a screen is done

- Canvas, surface, and action colors match the tokens.
- Buttons are small capsules. The sticky primary sits at the trailing edge. Remove is a red capsule and Add another is a blue capsule, on opposite sides of one row. Add on Orders, Receive yarn, and Deliver on Dispatch are the larger trailing capsule, and the page shows through beside them with no white bar behind the button.
- Every quantity shows a unit.
- A forbidden transition is disabled and explained.
- Owner and master do not share one generic home.
- Strings are in resources.
- The screen is usable at 320dp wide without horizontal scrolling, except the chip row.
