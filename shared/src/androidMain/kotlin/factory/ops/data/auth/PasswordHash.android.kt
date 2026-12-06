package factory.ops.data.auth

import java.security.MessageDigest

actual fun hashPassword(value: String): String = MessageDigest
    .getInstance("SHA-256")
    .digest(value.encodeToByteArray())
    .joinToString(separator = "") { byte -> "%02x".format(byte) }
