package ir.jaroo.ai

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import ir.jaroo.data.repo.SettingsRepository
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ModelStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var settings: SettingsRepository

    @Before
    fun setUp() {
        settings = SettingsRepository(ApplicationProvider.getApplicationContext<Context>())
    }

    @Test
    fun refusesDownloadWhenDiskIsTooSmall() = runBlocking {
        val store = ModelStore(tmp.root, settings, freeSpaceBytes = { 1024L })

        val states = store.download(ModelCatalog.default).toList()

        val failed = states.single()
        assertTrue(failed is DownloadState.Failed)
        assertTrue((failed as DownloadState.Failed).message.contains("فضا"))
    }

    @Test
    fun reportsOnlyInstalledModels() {
        val store = ModelStore(tmp.root, settings)
        assertTrue(store.installed().isEmpty())

        File(tmp.root, ModelCatalog.qwen3.effectiveFileName).writeBytes(ByteArray(8))

        assertEquals(listOf(ModelCatalog.qwen3), store.installed())
        assertTrue(store.isInstalled(ModelCatalog.qwen3))
        assertFalse(store.isInstalled(ModelCatalog.default))
    }

    @Test
    fun deletingTheActiveModelClearsTheSelection() = runBlocking {
        val store = ModelStore(tmp.root, settings)
        File(tmp.root, ModelCatalog.qwen3.effectiveFileName).writeBytes(ByteArray(8))

        store.activate(ModelCatalog.qwen3)
        assertEquals(ModelCatalog.qwen3.id, store.activeModel()?.id)

        store.delete(ModelCatalog.qwen3)

        assertNull(store.activeModel())
        assertFalse(store.isInstalled(ModelCatalog.qwen3))
    }

    @Test
    fun theEmbeddingModelCanNeverBecomeTheAssistantModel() = runBlocking {
        val store = ModelStore(tmp.root, settings)

        store.activate(ModelCatalog.defaultEmbedding)

        assertNull(store.activeModel())
    }
}
