# Factory components

Build these in `composeApp/src/commonMain/kotlin/factory/ops/ui/components/`. Screens compose them. Screens do not restyle Material defaults ad hoc.

## FactoryTheme

Material 3 color scheme mapped from the skill tokens. Background is Canvas. Primary is Action. OnPrimary is OnAction. Surface is Surface. Outline is Line. Error is Bad.

## FactoryScaffold

The usual page starts 40 percent Blue and 60 percent white, including the status-bar area. The header stays fixed and blue: page title on the left, the mark centered on a white plate, and the signed-in name with the role under it on the right. Those use `Blue.contrastColor()`, white on the current blue, and the same function if the band color changes. Text and icons on the band that are not inside a white card, field, chip, or button use that contrast color, and return to ink once they scroll onto the white page. `PageText` does this. `OnSurface` keeps the text on a card, field, chip, or button in its own color. For the owner and the factory admin, a horizontal tab row sits on the blue under that row: Party, Looms, and Workers, plus Worker earnings for the owner. Each tab is a white icon and label with no caption. The open tab has a white outline. The blue below the header is part of the scrolling page. It moves up with the scroll and is clipped at the bottom of the header, so it vanishes there and the page under the header becomes white. The first cards cross from the blue onto the white while that blue is still visible. On Party, Looms, Workers, and Worker earnings, and on a form with many fields, there is no scrolling blue: the fixed header is the whole blue area and the rest of the page is white. Content padding is 16dp on the sides and bottom. Add on Orders, Receive yarn, and Deliver on Dispatch float at the trailing edge as the larger capsule, and the page shows through beside them. There is no white bar behind that capsule. Other sticky actions stay one small capsule at the trailing edge, not a full-width bar. An order that has left Open pins Generate invoice at the trailing edge as a larger capsule. Deliver appears there only when the order is in Production. The bottom menu is white, with no line and no white band above it, and 2dp padding above and below the items.

## FactoryTopBar

The signed-in header is the one row in the blue band, not a second bar in the content. A nested screen has no Back link. The phone back button returns. Title 22sp semibold OnAction. Name 16sp semibold OnAction. Role 12sp OnAction.

## SearchField

48dp, Surface, 1dp Line, radius 8. Placeholder 14sp InkMuted. One field per list.

## FilterChips

Horizontal scroll, 8dp gap. Unselected: Chip fill, Ink text. Selected: Action fill, OnAction text. Height 36dp inside a 48dp touch target.

## RecordCard

Surface, 1dp Line, radius 8, a soft shadow, padding 16, gap 8 between cards.

- Line 1: reference, 16sp semibold Ink, and trailing status 14sp (Good, Hold, Bad, or InkMuted).
- Line 2: party or product, 14sp InkMuted.
- Line 3: quantity 20sp semibold Ink, unit 16sp Ink immediately after a 4dp gap.

The whole card is one click target. No nested buttons.

## QuantityField

Label 14sp InkMuted above. Row: numeric field (decimal keyboard) and a unit dropdown. Empty unit fails validation before submit. Order rate sits on the same row as its rate-basis dropdown.

## SectionCard

Title 16sp semibold, then label/value rows. Label 14sp InkMuted, value 16sp Ink. Used on detail screens for parties, documents, and history.

## ProgressList

One row per figure: ordered, woven, inspected, released, dispatched, outstanding. Never a single percent.

## BottomSheet

Surface, title 16sp semibold, content, one Action button. Used for filters, units, and exception reasons. Reason starts empty.

## PillButton

Every button is this capsule. Corner radius is half the height. Padding is 14dp horizontal and 6dp vertical. Label is 14sp semibold OnAction. Filled Action for a primary or add. Filled Bad for remove. Filled InkMuted for No or Cancel. Disabled fill is Line and the label is InkMuted. Do not stretch a button to the screen width, and do not grow it to the 48dp touch minimum. The capsule stays at the size of its label. Sign-in PIN is four boxes. The phone keyboard enters one digit in each box. The digits are not shown.

## Paired actions

One row, 16dp below the fields it belongs to. Remove at the start, a small Bad capsule. Add another at the end, a small Action capsule. The row uses space between, so the buttons stay at opposite edges. Remove opens a prompt first: the question, a Bad Remove capsule, and an InkMuted No capsule. No leaves the row in place.

## EmptyState

One 16sp sentence and one text button in Action color. No illustration.

## Status text

| Word | Color |
| --- | --- |
| Confirmed, Released, Paid, Received | Good |
| Held, Disputed, Overdue, Sample pending | Hold |
| Rejected, Cancelled, Failed | Bad |
| Draft, Planned | InkMuted |

## Navigation destinations

Match the shell table in `docs/interface-design.md`. Adding a tab requires a role row there first.
