# Factory components

Build these in `composeApp/src/commonMain/kotlin/factory/ops/ui/components/`. Screens compose them. Screens do not restyle Material defaults ad hoc.

## FactoryTheme

Material 3 color scheme mapped from the skill tokens. Background is Canvas. Primary is Action. OnPrimary is OnAction. Surface is Surface. Outline is Line. Error is Bad.

## FactoryScaffold

Bottom bar plus content. Content padding is inside the scaffold, above the sticky action if one exists. The sticky action is one small capsule at the trailing edge, not a full-width bar. Only one sticky button.

## FactoryTopBar

Back affordance when the screen is not a tab root. Title 22sp semibold Ink. Optional status as 14sp InkMuted on the same row, trailing.

## SearchField

48dp, Surface, 1dp Line, radius 8. Placeholder 14sp InkMuted. One field per list.

## FilterChips

Horizontal scroll, 8dp gap. Unselected: Chip fill, Ink text. Selected: Action fill, OnAction text. Height 36dp inside a 48dp touch target.

## RecordCard

Surface, 1dp Line, radius 8, padding 16, gap 8 between cards.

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

Every button is this capsule. Corner radius is half the height. Padding is 14dp horizontal and 6dp vertical. Label is 14sp semibold OnAction. Filled Action for a primary or add. Filled Bad for remove. Filled InkMuted for No or Cancel. Disabled fill is Line and the label is InkMuted. Do not stretch a button to the screen width, and do not grow it to the 48dp touch minimum. The capsule stays at the size of its label.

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
