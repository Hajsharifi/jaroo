package ir.jaroo.ai

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.jaroo.data.db.JarooDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatRepositoryTest {

    private lateinit var db: JarooDatabase
    private lateinit var repo: ChatRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            JarooDatabase::class.java
        ).allowMainThreadQueries().build()
        repo = ChatRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun storesAndReadsMessagesInOrder() = runBlocking {
        repo.add("user", "سلام")
        repo.add("assistant", "سلام! چطور کمک کنم؟")

        val messages = repo.messages().first()

        assertEquals(listOf("user", "assistant"), messages.map { it.role })
        assertEquals("سلام", messages.first().content)
    }

    @Test
    fun clearRemovesOnlyChatHistory() = runBlocking {
        repo.add("user", "یک")
        repo.add("assistant", "دو")

        repo.clear()

        assertTrue(repo.messages().first().isEmpty())
    }
}
