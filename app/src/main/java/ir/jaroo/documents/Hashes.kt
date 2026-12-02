package ir.jaroo.documents

import java.security.MessageDigest

object Hashes {

    /** Lowercase hex SHA-256, used for APK signing certificates. */
    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }
}
