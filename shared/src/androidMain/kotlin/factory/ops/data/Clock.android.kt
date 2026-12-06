package factory.ops.data

import java.time.Instant

actual fun currentTimestamp(): String = Instant.now().toString()
