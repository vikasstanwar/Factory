package factory.ops.data.auth

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.CommonCrypto.CC_SHA256
import platform.CommonCrypto.CC_SHA256_DIGEST_LENGTH

@OptIn(ExperimentalForeignApi::class)
actual fun hashPassword(value: String): String {
    val digest = ByteArray(CC_SHA256_DIGEST_LENGTH.toInt())
    value.encodeToByteArray().usePinned { input ->
        digest.usePinned { output ->
            CC_SHA256(input.addressOf(0), value.encodeToByteArray().size.toUInt(), output.addressOf(0))
        }
    }
    return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
}
