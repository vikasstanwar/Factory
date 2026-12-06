# Assumptions

## Current pilot assumptions

- The pilot serves one factory on one device, without network connectivity.
- Owner and weaving master are the first two shells to build. The other roles in `docs/prd.md` stay in the product, with their own permissions and screens. Their work is not reassigned to the owner or the master.
- A worker registered for a loom is a party record. It is not a sign-in account, and it does not carry a rate.
- All monetary values and quantities use decimal values with explicit currency or unit codes.
- Inventory, production corrections, dispatches, and payments are append-only records rather than editable posted totals.
- English UI labels are supplied first; Hindi/bilingual labels remain TBD.

## Validation boundary

These are **PROPOSED** implementation assumptions, not confirmed operating policy. A missing approved conversion, rate, or rounding rule must block the applicable operation instead of applying a default.
