package factory.ops.data

import platform.Foundation.NSDate
import platform.Foundation.NSISO8601DateFormatter

actual fun currentTimestamp(): String = NSISO8601DateFormatter().stringFromDate(NSDate())
