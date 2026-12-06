# Factory

Mobile operations platform for a weaving factory, following an order from customer confirmation through material, production, inspection, dispatch, and worker settlement.

The current product specification is in [specs/001-order-to-settlement/spec.md](specs/001-order-to-settlement/spec.md). See the [implementation plan](specs/001-order-to-settlement/plan.md), [task list](specs/001-order-to-settlement/tasks.md), and [quickstart](specs/001-order-to-settlement/quickstart.md).

The proposed app is Kotlin Multiplatform with Android and iOS hosts. Once the Gradle project is scaffolded, run:

```bash
./gradlew :shared:allTests
./gradlew :composeApp:assembleDebug
```
