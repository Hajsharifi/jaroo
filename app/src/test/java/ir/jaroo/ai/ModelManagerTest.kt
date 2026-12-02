package ir.jaroo.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.security.MessageDigest

class ModelManagerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var server: MockWebServer
    private lateinit var modelsDir: java.io.File

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        modelsDir = java.io.File(tmp.root, "models")
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    private fun info(payload: ByteArray) = ModelInfo(
        id = "test-model",
        displayName = "Test",
        url = server.url("/model.gguf").toString(),
        sha256 = sha256(payload),
        sizeBytes = payload.size.toLong()
    )

    @Test
    fun successfulDownloadVerifiesChecksum() = runBlocking {
        val payload = ByteArray(1024 * 1024) { (it % 251).toByte() }
        server.enqueue(MockResponse().setBody(okio.Buffer().write(payload)))

        val states = ModelManager(modelsDir).download(info(payload)).toList()

        val completed = states.filterIsInstance<DownloadState.Completed>().single()
        assertTrue(completed.file.isFile)
        assertEquals(payload.size.toLong(), completed.file.length())
        assertTrue(states.any { it is DownloadState.Progress })
    }

    @Test
    fun checksumMismatchDeletesFile() = runBlocking {
        val payload = ByteArray(2048) { 1 }
        server.enqueue(MockResponse().setBody(okio.Buffer().write(payload)))

        val badInfo = info(payload).copy(sha256 = "00".repeat(32))
        val states = ModelManager(modelsDir).download(badInfo).toList()

        assertTrue(states.last() is DownloadState.Failed)
        assertFalse(modelsDir.exists() && (modelsDir.listFiles()?.isNotEmpty() ?: false))
    }

    @Test
    fun disabledModelIsRejected() = runBlocking {
        val states = ModelManager(modelsDir)
            .download(ModelCatalog.default.copy(enabled = false))
            .toList()
        assertTrue(states.single() is DownloadState.Failed)
    }

    @Test
    fun resumesFromAPartialFileUsingARangeRequest() = runBlocking {
        val payload = ByteArray(1024 * 1024) { (it % 251).toByte() }
        val half = payload.size / 2
        modelsDir.mkdirs()
        java.io.File(modelsDir, "test-model.part").writeBytes(payload.copyOfRange(0, half))

        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .setBody(okio.Buffer().write(payload.copyOfRange(half, payload.size)))
        )

        val states = ModelManager(modelsDir).download(info(payload)).toList()
        val completed = states.filterIsInstance<DownloadState.Completed>().single()

        assertEquals(payload.size.toLong(), completed.file.length())
        assertArrayEquals(payload, completed.file.readBytes())
        assertEquals("bytes=$half-", server.takeRequest().getHeader("Range"))
    }

    @Test
    fun concurrentDownloadsShareOneTransfer() = runBlocking {
        val payload = ByteArray(1024 * 1024) { (it % 251).toByte() }
        server.enqueue(MockResponse().setBody(okio.Buffer().write(payload)))
        val manager = ModelManager(modelsDir)
        val info = info(payload)

        val first = async(Dispatchers.IO) { manager.download(info).toList() }
        val second = async(Dispatchers.IO) { manager.download(info).toList() }
        val runs = listOf(first.await(), second.await())

        assertTrue(runs.all { states -> states.any { it is DownloadState.Completed } })
        assertEquals("one transfer for two collectors", 1, server.requestCount)
        assertEquals(payload.size.toLong(), manager.modelFile(info).length())
    }

    @Test
    fun importingACatalogModelWithTheWrongBytesIsRejected() {
        val info = ModelCatalog.default
        val wrong = ByteArray(256) { 3 }

        val error = runBlocking {
            runCatching { ModelManager(modelsDir).importStream(info.id, wrong.inputStream()) }
        }

        assertTrue(error.isFailure)
        assertFalse(ModelManager(modelsDir).isInstalled(info.id))
        assertTrue(modelsDir.listFiles().isNullOrEmpty())
    }

    @Test
    fun resumingRejectsAContentRangeWithAnotherStart() = runBlocking {
        val payload = ByteArray(1024) { (it % 251).toByte() }
        val half = payload.size / 2
        modelsDir.mkdirs()
        java.io.File(modelsDir, "test-model.part").writeBytes(payload.copyOfRange(0, half))

        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .addHeader("Content-Range", "bytes 100-${100 + half - 1}/${payload.size}")
                .setBody(okio.Buffer().write(payload.copyOfRange(half, payload.size)))
        )

        val states = ModelManager(modelsDir).download(info(payload)).toList()

        assertTrue(states.last() is DownloadState.Failed)
        assertFalse(java.io.File(modelsDir, "test-model.part").exists())
    }

    @Test
    fun noWifiIsRejected() = runBlocking {
        val payload = ByteArray(8) { 1 }
        val states = ModelManager(modelsDir, wifiAvailable = { false })
            .download(info(payload)).toList()
        assertTrue(states.single() is DownloadState.Failed)
    }

    @Test
    fun httpErrorIsReported() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(500))
        val payload = ByteArray(8) { 1 }
        val states = ModelManager(modelsDir).download(info(payload)).toList()
        assertTrue(states.last() is DownloadState.Failed)
    }

    @Test
    fun importStreamStoresModel() = runBlocking {
        val payload = ByteArray(1024) { 5 }
        val file = ModelManager(modelsDir)
            .importStream("manual-model", payload.inputStream())

        assertTrue(file.isFile)
        assertEquals(1024L, file.length())
        assertTrue(ModelManager(modelsDir).isInstalled("manual-model"))
    }
}