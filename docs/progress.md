# Progress

## 2026-12-02 — Discovery and planning complete

- Product requirements, functional specification, technical design, and interface design are in `docs/prd.md`, `docs/fsd.md`, `docs/technical-design.md`, and `docs/interface-design.md`.
- Product scope, workflow rules, data model, screen contract, implementation plan, and task breakdown are present in `specs/001-order-to-settlement/`. Where those notes narrow a role or a screen, the documents in `docs/` win.
- Foundation documentation has been created: decisions, assumptions, and open questions.
- Setup tasks T001–T007 are complete: Kotlin Multiplatform, Android, iOS, Compose, SQLDelight, resource, and ktlint configuration are in place.
- Build verification uses Gradle 9.5, Android Gradle Plugin 9.1.1, and compile/target SDK 37; these satisfy Compose Multiplatform 1.13.0's Android requirements.

## 2026-12-03 — Role shells match the screen contract

- Sign-in is four PIN boxes. The phone keyboard enters one digit in each. Each pilot role has its own PIN. The PIN is not shown on screen, and there is no account-swap control.
- Each of the 15 roles has its own bottom navigation. Owner and master no longer stand in for the other roles.
- Lists that have no records yet show an empty state. Sticky actions stay disabled with “This step has no records yet.”
- The Android driver already creates the database, so startup no longer runs schema creation a second time.

## 2026-12-03 — Setup workflows written, not built

- WF-00 in `docs/fsd.md` defines who registers a requesting party, a loom, and a worker, and what a weaving job requires before the master can create it.
- The technical design, the feature spec (User Story 9, FR-018, FR-022 to FR-024), the data model, and tasks T074–T080 match that workflow.
- User Story 9 is now in the app. The factory admin Setup tab and the owner's More menu are tiles for Add party, Add looms, and Add worker. The master loom board lists only available looms and active workers, and Assign stays disabled until an order is ready.

## Next smallest step

Begin T008–T020: domain primitives, factory-scoped authorization, audit, and catalog schema. The role shells in `RoleShell.kt` cover the T022 navigation; the workflow screens named in later tasks are still empty.

## Verification

2026-12-03: `./gradlew --no-daemon :composeApp:assembleDebug` completed successfully. The debug APK installed on the `daksh-api36` emulator. Sign-in as owner opened Home, Orders, Yarn, Dispatch, and More, with zero counts and no seed password on screen.

2026-12-02: `./gradlew --no-daemon :shared:allTests :composeApp:assembleDebug` completed successfully. The shared test task currently has no test sources; the Android debug APK assembled successfully.

2026-12-02: Android emulator smoke testing found that AGP 9 transitional KMP compatibility compiled but did not package an activity from the KMP Android source set. The Android launcher now uses the conventional application source set. After a clean rebuild, the debug APK installed and launched successfully on the `daksh-api36` emulator; the activity remained running with no fatal exception.

2026-12-02: Replaced the placeholder startup label with a usable landing screen. That landing was replaced on 2026-12-03 by the role shells above.
