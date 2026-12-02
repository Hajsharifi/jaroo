package ir.jaroo.documents

import org.junit.Assert.assertEquals
import org.junit.Test

class HashesTest {

    @Test
    fun sha256MatchesTheKnownVector() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            Hashes.sha256Hex("abc".toByteArray())
        )
    }
}
