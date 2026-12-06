# Research: Order to Settlement

## Decision: Kotlin Multiplatform with Compose Multiplatform

- **Decision**: Build one mobile application with Kotlin 2.4.20 and Compose Multiplatform 1.13.0, targeting Android and iOS.
- **Rationale**: The owner asked for a Kotlin Multiplatform Android and iOS app. Compose Multiplatform 1.13.0 (1 December 2026) is the current stable UI toolkit and requires Kotlin 2.4.20 for its native and JS targets. One UI codebase keeps the owner and master screens from drifting apart. Kotlin 2.5.0 is newer than the Compose 1.13.0 compiler line, so it is not the pin.
- **Alternatives considered**: The TypeScript, React, and Next.js stack suggested in `doc/AGENTS.md` is a proposal, not a confirmed business requirement, and it does not produce native Android and iOS apps. Separate native Swift and Kotlin apps would duplicate every screen. Flutter was not requested.

## Decision: SQLDelight on SQLite now, repository boundary for PostgreSQL later

- **Decision**: Persist with SQLDelight 2.4.1 (6 October 2026) and the platform SQLite driver. Domain code depends on repository interfaces. UI code does not call the database.
- **Rationale**: The first release must run on one device with no network. SQLDelight is the maintained Kotlin Multiplatform SQL library and generates typed queries from `.sq` files for Android and iOS. PostgreSQL is the later shared store. Repositories let a future server implementation replace the on-device one without rewriting screens. The REST shape in `doc/AGENTS.md` is documented as a later mapping, not built now.
- **Alternatives considered**: Room is Android-only. Core Data is Apple-only. Shipping PostgreSQL on the phone is out of scope. A remote API in the first release would block offline floor use and needs a host the project does not have yet.

## Decision: Decimal text for quantity and money

- **Decision**: Store quantities and money as canonical decimal text plus a unit or currency code. Never use floating point. Reject a conversion unless that product has an explicit signed-off conversion.
- **Rationale**: SQLDelight has no decimal column. Textile quantities mix kg, metres, and pieces. Float rounding would corrupt stock and pay. Text decimals keep the exact digits the user entered, with parsing and scale checks in the domain.
- **Alternatives considered**: Integer minor units need a fixed scale per unit, which the factory has not signed. Storing Double was rejected by the constitution.

## Decision: Local accounts and factory-scoped permissions

- **Decision**: Users, roles, and factory access live in the local database. Passwords are hashed on device. Every use case checks factory access and the role permission before it reads or writes. Owner and Master are the first navigation shells. The other roles in `docs/interface-design.md` have their own shells.
- **Rationale**: There is no identity server in the first release. The business rule is still factory scope and segregation of duties. The owner approves payouts. The master confirms output. A worker cannot clear their own dispute.
- **Alternatives considered**: A single shared PIN would not satisfy segregation or cross-factory tests. Online OAuth needs a network the first release does not have.

## Decision: No dependency-injection framework in the first release

- **Decision**: Wire repositories and use cases in a manual composition root.
- **Rationale**: The graph is one database and a handful of use cases. A framework would add concepts without removing a real problem.
- **Alternatives considered**: Koin is fine later if the graph becomes hard to follow. It is not needed to ship the first slice.

## Decision: Operational bills, not statutory accounting

- **Decision**: Supplier bills and customer bills are documents linked to a receipt or a dispatch. They store reference, date, party, quantity, rate basis, and amount. They do not post a general ledger or compute tax.
- **Rationale**: The owner asked to handle invoices and to send the product back with the bills. `doc/AGENTS.md` forbids statutory accounting in the first release. Linking bills to the source document keeps the trace without inventing a tax engine.
- **Alternatives considered**: A full invoice ledger would duplicate the later accounting integration and hard-code tax rules that are still undecided.

## Decision: English labels, translation-ready copy

- **Decision**: First-release strings are English, in string resources rather than scattered literals, so Hindi can be added when the owner confirms it.
- **Rationale**: Bilingual labels are explicitly undecided. Building both languages now would invent copy.
- **Alternatives considered**: Hindi-only would block an English-speaking reviewer. Hard-coded English in composables would make a later translation a rewrite.

## Decision: Automated tests live in the shared module

- **Decision**: Domain and database tests use `kotlin.test` and the SQLDelight in-memory driver in `shared` common tests. Compose UI checks are added for the owner and master shells on Android.
- **Rationale**: The invariants (stock, idempotency, factory scope, pay) are shared. Running them once covers both phones. UI tests prove the two shells, not every business rule.
- **Alternatives considered**: Manual-only checking conflicts with the constitution. Duplicating the suite on iOS and Android would slow every slice.
