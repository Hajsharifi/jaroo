# Jaroo v11 «کنترل» Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give every scanned file a type, make the two empty categories real, keep duplicate categories consistent after deletions, and put the semantic index under the user's control (batch size, browser, per-item removal, stats).

**Architecture:** Add one nullable `kind` column to `scanned_files` and one `empty_folders` table through an additive Room migration (v3 → v4). Classification is a pure `FileKinds.of(name, mimeType)` used by the scanner and the migration backfill. Empty folders are collected by a second directory-only walk and persisted per scan session. Installed-APK detection is injected as an `ApkInspector` seam so the scanner stays unit-testable. Duplicate tags are recomputed from stored hashes by a pure-data `DuplicateReconciler` after trash/restore. The indexer gains a `limit`, and a new read-only index browser uses a vector-free summary query and the existing safe trash path.

**Tech Stack:** Kotlin 2.0, Jetpack Compose Material 3, Room 2.6 with exported schemas, Robolectric + JUnit4, Gradle 8.5, minSdk 31 / targetSdk 36.

**Spec:** `docs/superpowers/specs/2026-12-02-jaroo-v11-control-design.md`

## Global Constraints

- Personal sideload app; fully offline. No network except existing model downloads.
- Never auto-delete. Files always go to trash with restore. The only permanent deletion is an explicitly confirmed empty folder, which contains no files; re-check emptiness immediately before deleting.
- Persian RTL UI with Persian digits (`toPersianDigits()`). No English UI strings except model names and file names.
- Database migrations are additive and data-preserving. Never add `fallbackToDestructiveMigration`. Every schema version gets a real migration and a migration test.
- No new native dependencies. `QUERY_ALL_PACKAGES` is a normal manifest permission, not a dependency.
- Do not rotate the signing key. Release signing passwords come only from `KEYSTORE_PASSWORD` / `KEY_PASSWORD`.
- Kotlin, Compose, Room, and existing repositories only; follow the existing package and naming style.
- Baseline: 204 unit tests green, `versionCode = 11`, `versionName = "1.1.0"`, `minSdk = 31`.
- Build/test command:
  `export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 SSL_CERT_FILE=/etc/ssl/certs/ca-certificates.crt && cd /root/jaroo && ./gradlew testDebugUnitTest --no-daemon --console=plain`
- Release command adds `KEYSTORE_PASSWORD=jaroo-pass KEY_PASSWORD=jaroo-pass` and runs `assembleRelease`.
- Each task ends with its own tests green and one commit. Do not claim a task done before its test command passes.

## Review Focus

- **Upgrading a populated v3 database must keep every scan row and trash entry, and backfill `kind` without wiping.** Pinned in Task 2.
- **Uppercase, double, and missing extensions must classify the same as lowercase ones.** `IMG_0001.JPG` → PHOTO, `logs.tar.gz` → ARCHIVE, `README` → OTHER. Pinned in Task 1.
- **A folder whose only content is hidden (for example `.nomedia`) must never be offered as empty.** Pinned in Task 4.
- **A cancelled scan must not replace the previous empty-folder list or mark unseen files deleted.** Pinned in Task 4.
- **Restoring a file from trash must put it back into its duplicate group, not just back on disk.** Pinned in Task 7.

---

### Task 1: File kind classification

**Files:**
- Create: `app/src/main/java/ir/jaroo/scan/FileKind.kt`
- Test: `app/src/test/java/ir/jaroo/scan/FileKindTest.kt`

**Interfaces:**
- Produces: `enum class FileKind { PHOTO, VIDEO, AUDIO, DOCUMENT, ARCHIVE, APK, OTHER }`
- Produces: `object FileKinds { fun of(name: String, mimeType: String?): FileKind }`

- [ ] **Step 1: Write the failing test**

```kotlin
package ir.jaroo.scan

import org.junit.Assert.assertEquals
import org.junit.Test

class FileKindTest {

    @Test
    fun mimeWinsWhenItIsKnown() {
        assertEquals(FileKind.VIDEO, FileKinds.of("photo.jpg", "video/mp4"))
    }

    @Test
    fun classifiesByExtensionWhenMimeIsMissing() {
        assertEquals(FileKind.PHOTO, FileKinds.of("IMG_0001.JPG", null))
        assertEquals(FileKind.AUDIO, FileKinds.of("voice.ogg", null))
        assertEquals(FileKind.DOCUMENT, FileKinds.of("report.pdf", null))
        assertEquals(FileKind.ARCHIVE, FileKinds.of("backup.7z", null))
        assertEquals(FileKind.APK, FileKinds.of("app.apk", null))
    }

    @Test
    fun doubleExtensionUsesTheLastOne() {
        assertEquals(FileKind.ARCHIVE, FileKinds.of("logs.tar.gz", null))
    }

    @Test
    fun unknownAndMissingExtensionsAreOther() {
        assertEquals(FileKind.OTHER, FileKinds.of("blob.bin", null))
        assertEquals(FileKind.OTHER, FileKinds.of("README", null))
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.scan.FileKindTest" --no-daemon --console=plain`
Expected: FAIL — `Unresolved reference: FileKind`.

- [ ] **Step 3: Implement `FileKind.kt`**

`of` checks MIME first (`image/`, `video/`, `audio/`, APK MIME, PDF, zip/rar/7z/gzip/tar), then the lowercased extension. Extension sets: photos `jpg jpeg png webp heic heif gif bmp tif tiff avif dng raw`; videos `mp4 mkv avi mov webm 3gp m4v ts flv wmv`; audio `mp3 m4a aac wav flac ogg opus amr wma mid midi`; documents `pdf doc docx xls xlsx ppt pptx txt rtf odt ods odp csv md epub html htm xml json`; archives `zip rar 7z tar gz tgz bz2 xz iso jar`; APKs `apk apks xapk`. Everything else is `OTHER`.

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.scan.FileKindTest" --no-daemon --console=plain`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/ir/jaroo/scan/FileKind.kt app/src/test/java/ir/jaroo/scan/FileKindTest.kt
git commit -m "feat(scan): classify every file into a kind"
```

---

### Task 2: Database v4 — `kind` column and `empty_folders`

**Files:**
- Modify: `app/src/main/java/ir/jaroo/data/db/entity/ScannedFile.kt` (add `kind: String? = null` after `mimeType`)
- Create: `app/src/main/java/ir/jaroo/data/db/entity/EmptyFolder.kt`
- Create: `app/src/main/java/ir/jaroo/data/db/dao/EmptyFolderDao.kt`
- Modify: `app/src/main/java/ir/jaroo/data/db/JarooDatabase.kt` (entity, version 4, DAO)
- Modify: `app/src/main/java/ir/jaroo/data/db/JarooMigrations.kt` (`MIGRATION_3_4`, `ALL`)
- Modify: `app/src/test/java/ir/jaroo/data/db/MigrationTest.kt`
- Generated: `app/schemas/ir.jaroo.data.db.JarooDatabase/4.json`

**Interfaces:**
- Produces: `EmptyFolder(id: Long = 0, path: String, name: String, scanSessionId: Long, discoveredAt: Long = System.currentTimeMillis())`
- Produces: `EmptyFolderDao.insert(folder: EmptyFolder): Long`, `getBySession(sessionId: Long): List<EmptyFolder>`, `countBySession(sessionId: Long): Int`, `insertAll(items: List<EmptyFolder>)`, `deleteForSession(sessionId: Long)`, `deleteById(id: Long)`
- Produces: `JarooDatabase.emptyFolderDao()`, database version 4.

- [ ] **Step 1: Write the failing migration test**

Add to `MigrationTest` and change every `assertEquals(3, userVersion(db))` to `4`:

```kotlin
@Test
fun upgradeFromVersionThreeBackfillsKindAndAddsFolders() {
    val name = "migration-kind.db"
    createDatabase(name, version = 3)

    val db = open(name)

    val file = runBlocking { db.fileDao().getById(1) }!!
    assertEquals("/sdcard/DCIM/keep.jpg", file.path)
    assertEquals("PHOTO", file.kind)
    assertEquals(4, userVersion(db))

    val folderId = runBlocking {
        db.emptyFolderDao().insert(
            EmptyFolder(path = "/sdcard/DCIM/empty", name = "empty", scanSessionId = 7)
        )
    }
    assertTrue(folderId > 0)
    assertEquals(1, runBlocking { db.emptyFolderDao().countBySession(7) })
}
```

Also assert in `upgradeFromVersionOneKeepsUserRecords` (and the v2 test) that the trash row still exists; those already do.

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.data.db.MigrationTest" --no-daemon --console=plain`
Expected: FAIL — `Unresolved reference: emptyFolderDao` / `kind` / schema 4 missing.

- [ ] **Step 3: Implement the schema and migration**

`ScannedFile` gets `val kind: String? = null` immediately after `mimeType`.

`EmptyFolder` entity:

```kotlin
@Entity(
    tableName = "empty_folders",
    indices = [Index(value = ["scanSessionId", "path"], unique = true)]
)
data class EmptyFolder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val path: String,
    val name: String,
    val scanSessionId: Long,
    val discoveredAt: Long = System.currentTimeMillis()
)
```

`JarooDatabase`: bump `version = 4`, add `EmptyFolder::class`, add `abstract fun emptyFolderDao(): EmptyFolderDao`.

`JarooMigrations.MIGRATION_3_4` runs, in order:

```sql
ALTER TABLE `scanned_files` ADD COLUMN `kind` TEXT
UPDATE `scanned_files` SET `kind` = CASE
  WHEN `mimeType` LIKE 'image/%' THEN 'PHOTO'
  WHEN `mimeType` LIKE 'video/%' THEN 'VIDEO'
  WHEN `mimeType` LIKE 'audio/%' THEN 'AUDIO'
  WHEN `mimeType` = 'application/vnd.android.package-archive' THEN 'APK'
  WHEN `mimeType` = 'application/pdf' THEN 'DOCUMENT'
  WHEN `mimeType` IN ('application/zip','application/x-rar-compressed','application/x-7z-compressed','application/gzip','application/x-tar') THEN 'ARCHIVE'
  WHEN lower(`name`) LIKE '%.jpg' OR lower(`name`) LIKE '%.jpeg' OR lower(`name`) LIKE '%.png' OR lower(`name`) LIKE '%.webp' OR lower(`name`) LIKE '%.heic' OR lower(`name`) LIKE '%.heif' OR lower(`name`) LIKE '%.gif' OR lower(`name`) LIKE '%.bmp' OR lower(`name`) LIKE '%.tif' OR lower(`name`) LIKE '%.tiff' OR lower(`name`) LIKE '%.avif' OR lower(`name`) LIKE '%.dng' OR lower(`name`) LIKE '%.raw' THEN 'PHOTO'
  WHEN lower(`name`) LIKE '%.mp4' OR lower(`name`) LIKE '%.mkv' OR lower(`name`) LIKE '%.avi' OR lower(`name`) LIKE '%.mov' OR lower(`name`) LIKE '%.webm' OR lower(`name`) LIKE '%.3gp' OR lower(`name`) LIKE '%.m4v' OR lower(`name`) LIKE '%.ts' OR lower(`name`) LIKE '%.flv' OR lower(`name`) LIKE '%.wmv' THEN 'VIDEO'
  WHEN lower(`name`) LIKE '%.mp3' OR lower(`name`) LIKE '%.m4a' OR lower(`name`) LIKE '%.aac' OR lower(`name`) LIKE '%.wav' OR lower(`name`) LIKE '%.flac' OR lower(`name`) LIKE '%.ogg' OR lower(`name`) LIKE '%.opus' OR lower(`name`) LIKE '%.amr' OR lower(`name`) LIKE '%.wma' OR lower(`name`) LIKE '%.mid' OR lower(`name`) LIKE '%.midi' THEN 'AUDIO'
  WHEN lower(`name`) LIKE '%.pdf' OR lower(`name`) LIKE '%.doc' OR lower(`name`) LIKE '%.docx' OR lower(`name`) LIKE '%.xls' OR lower(`name`) LIKE '%.xlsx' OR lower(`name`) LIKE '%.ppt' OR lower(`name`) LIKE '%.pptx' OR lower(`name`) LIKE '%.txt' OR lower(`name`) LIKE '%.rtf' OR lower(`name`) LIKE '%.odt' OR lower(`name`) LIKE '%.ods' OR lower(`name`) LIKE '%.odp' OR lower(`name`) LIKE '%.csv' OR lower(`name`) LIKE '%.md' OR lower(`name`) LIKE '%.epub' OR lower(`name`) LIKE '%.html' OR lower(`name`) LIKE '%.htm' OR lower(`name`) LIKE '%.xml' OR lower(`name`) LIKE '%.json' THEN 'DOCUMENT'
  WHEN lower(`name`) LIKE '%.zip' OR lower(`name`) LIKE '%.rar' OR lower(`name`) LIKE '%.7z' OR lower(`name`) LIKE '%.tar' OR lower(`name`) LIKE '%.gz' OR lower(`name`) LIKE '%.tgz' OR lower(`name`) LIKE '%.bz2' OR lower(`name`) LIKE '%.xz' OR lower(`name`) LIKE '%.iso' OR lower(`name`) LIKE '%.jar' THEN 'ARCHIVE'
  WHEN lower(`name`) LIKE '%.apk' OR lower(`name`) LIKE '%.apks' OR lower(`name`) LIKE '%.xapk' THEN 'APK'
  ELSE 'OTHER'
END
CREATE TABLE IF NOT EXISTS `empty_folders` (
  `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
  `path` TEXT NOT NULL,
  `name` TEXT NOT NULL,
  `scanSessionId` INTEGER NOT NULL,
  `discoveredAt` INTEGER NOT NULL)
CREATE UNIQUE INDEX IF NOT EXISTS `index_empty_folders_scanSessionId_path`
  ON `empty_folders` (`scanSessionId`, `path`)
```

Add `MIGRATION_3_4` to `ALL`. Run a KSP build so `4.json` is generated, then commit it.

- [ ] **Step 4: Run the migration test and the whole DB suite**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.data.db.*" --no-daemon --console=plain`
Expected: PASS, `4.json` present.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/ir/jaroo/data/db app/src/test/java/ir/jaroo/data/db/MigrationTest.kt app/schemas
git commit -m "feat(db): add file kind and empty folders in a data-preserving v4 migration"
```

---

### Task 3: Scanner writes `kind` and richer MIME types

**Files:**
- Modify: `app/src/main/java/ir/jaroo/scan/ScanCoordinator.kt` (`persist`, `mimeFor`)
- Modify: `app/src/test/java/ir/jaroo/scan/ScanCoordinatorTest.kt`

**Interfaces:**
- Consumes: `FileKinds.of(name, mimeType)` from Task 1.
- Produces: every persisted `ScannedFile.kind` is one of the `FileKind` names.

- [ ] **Step 1: Write the failing tests**

Add to `ScanCoordinatorTest`; add `metadataReader: MediaMetadataReader = FakeMetadataReader()` to the `coordinator()` helper and pass it through:

```kotlin
@Test
fun scanStoresKindForDocumentsArchivesAndPhotos() = runBlocking {
    write("Documents/report.pdf", size = 2048)
    write("Download/backup.zip", size = 2048)
    write("DCIM/photo.jpg", size = 2048)

    coordinator().scan(sessionId)

    val byName = fileRepo.getAllFilesBySession(sessionId).associateBy { it.name }
    assertEquals("DOCUMENT", byName.getValue("report.pdf").kind)
    assertEquals("ARCHIVE", byName.getValue("backup.zip").kind)
    assertEquals("PHOTO", byName.getValue("photo.jpg").kind)
}

@Test
fun scanClassifiesAudioByExtension() = runBlocking {
    write("Music/song.ogg", size = 2048)

    coordinator(
        metadataReader = object : MediaMetadataReader {
            override suspend fun read(path: String): FileMeta? = null
        }
    ).scan(sessionId)

    assertEquals("AUDIO", fileRepo.getAllFilesBySession(sessionId).single().kind)
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.scan.ScanCoordinatorTest" --no-daemon --console=plain`
Expected: FAIL — `kind` is null.

- [ ] **Step 3: Implement**

In `persist`, add `kind = FileKinds.of(item.raw.name, item.meta?.mimeType).name` to the `ScannedFile(...)` constructor. Extend `mimeFor` with the same document/archive/audio/image extensions used by `FileKinds` (for example `pdf → application/pdf`, `docx → application/vnd.openxmlformats-officedocument.wordprocessingml.document`, `ogg → audio/ogg`, `rar → application/x-rar-compressed`, `7z → application/x-7z-compressed`, `bmp → image/bmp`, `avif → image/avif`). Keep the existing mappings.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.scan.ScanCoordinatorTest" --no-daemon --console=plain`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/ir/jaroo/scan/ScanCoordinator.kt app/src/test/java/ir/jaroo/scan/ScanCoordinatorTest.kt
git commit -m "feat(scan): persist the file kind and recognise document mime types"
```

---

### Task 4: Empty-folder detection and persistence

**Files:**
- Modify: `app/src/main/java/ir/jaroo/scan/FileEnumerator.kt`
- Create: `app/src/main/java/ir/jaroo/data/repo/EmptyFolderRepository.kt`
- Modify: `app/src/main/java/ir/jaroo/data/repo/ScanRepository.kt` (prune empty folders with old sessions)
- Modify: `app/src/main/java/ir/jaroo/scan/ScanCoordinator.kt` (new optional constructor parameter)
- Modify: `app/src/main/java/ir/jaroo/service/ScanService.kt`
- Test: `app/src/test/java/ir/jaroo/scan/FileEnumeratorTest.kt`
- Test: `app/src/test/java/ir/jaroo/scan/ScanCoordinatorTest.kt`
- Test: `app/src/test/java/ir/jaroo/data/db/ScanPruneTest.kt`

**Interfaces:**
- Produces: `FileEnumerator.emptyDirectories(): List<File>` — topmost directories with no file (hidden included) anywhere beneath, excluding root, protected, unreadable, and hidden dirs.
- Produces: `EmptyFolderRepository(database: JarooDatabase)` with `replaceForSession(sessionId, paths, now)`, `getBySession(sessionId)`, `countBySession(sessionId)`, `delete(id)`.
- Produces: `EmptyFolderDao.deleteBefore(cutoffId: Long)` and `ScanRepository.pruneSessionsBefore(cutoffId)` also deletes empty folders.
- Produces: `ScanCoordinator(..., emptyFolderRepository: EmptyFolderRepository? = null)`.

- [ ] **Step 1: Write the failing tests**

`FileEnumeratorTest`:

```kotlin
@Test
fun reportsOnlyTheTopmostEmptyDirectory() {
    File(tmp.root, "a/b/c").mkdirs()

    val names = FileEnumerator(config()).emptyDirectories().map { it.name }

    assertEquals(listOf("a"), names)
}

@Test
fun hiddenContentMakesADirectoryNonEmpty() {
    File(tmp.root, "keep").mkdirs()
    File(tmp.root, "keep/.nomedia").writeBytes(ByteArray(1))

    assertTrue(FileEnumerator(config()).emptyDirectories().isEmpty())
}

@Test
fun protectedDirectoriesAreNeverReported() {
    File(tmp.root, "Android/data/com.x/cache").mkdirs()

    assertTrue(FileEnumerator(config()).emptyDirectories().isEmpty())
}

@Test
fun reportsAnEmptyChildOfANonEmptyParent() {
    write(1000, "parent/file.jpg")
    File(tmp.root, "parent/empty").mkdirs()

    val names = FileEnumerator(config()).emptyDirectories().map { it.name }

    assertEquals(listOf("empty"), names)
}
```

`ScanCoordinatorTest` (add `emptyFolders: EmptyFolderRepository? = null` to the helper):

```kotlin
@Test
fun completeScanPersistsEmptyFolders() = runBlocking {
    write("DCIM/a.jpg", seed = 1)
    File(tmp.root, "empty/nested").mkdirs()
    val folders = EmptyFolderRepository(db)

    coordinator(emptyFolders = folders).scan(sessionId)

    val saved = folders.getBySession(sessionId)
    assertEquals(1, saved.size)
    assertEquals(File(tmp.root, "empty").absolutePath, saved.single().path)
}

@Test
fun cancelledScanKeepsThePreviousEmptyFolderList() = runBlocking {
    File(tmp.root, "first").mkdirs()
    val folders = EmptyFolderRepository(db)
    coordinator(emptyFolders = folders).scan(sessionId)

    File(tmp.root, "second").mkdirs()
    coordinator(emptyFolders = folders, cancelled = { true }).scan(sessionId)

    assertEquals(listOf("first"), folders.getBySession(sessionId).map { it.name })
}
```

`ScanPruneTest` (reuse its existing session setup):

```kotlin
@Test
fun pruningRemovesEmptyFoldersOfOldSessions() = runBlocking {
    val first = scans.createSession(ScanSession(startedAt = 1))
    val second = scans.createSession(ScanSession(startedAt = 2))
    db.emptyFolderDao().insert(EmptyFolder(path = "/old", name = "old", scanSessionId = first))
    db.emptyFolderDao().insert(EmptyFolder(path = "/new", name = "new", scanSessionId = second))

    scans.pruneSessionsBefore(second)

    assertEquals(1, db.emptyFolderDao().countBySession(second))
    assertEquals(0, db.emptyFolderDao().countBySession(first))
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.scan.FileEnumeratorTest" --tests "ir.jaroo.scan.ScanCoordinatorTest" --no-daemon --console=plain`
Expected: FAIL — `emptyDirectories` / `EmptyFolderRepository` unresolved.

- [ ] **Step 3: Implement**

`FileEnumerator.emptyDirectories()` walks the same tree with a recursive `walk(dir): Boolean` (returns true when the directory has content). Rules: unreadable or null `listFiles()` counts as content; any file counts as content (hidden included); protected or hidden child directories count as content and are not descended; a directory with no content is a candidate; then keep only candidates whose immediate parent is not also a candidate. Guard against symlink cycles with a `visited` set of `canonicalPath`.

`EmptyFolderRepository` wraps the DAO in `database.withTransaction { deleteForSession; insertAll(paths.map { EmptyFolder(path, File(path).name, sessionId, now) }) }`.

`ScanCoordinator`: after the persist loop and before `updateSessionProgress`, if `!cancelled`, `runCatching { emptyFolderRepository?.replaceForSession(sessionId, enumerator.emptyDirectories().map { it.absolutePath }) }`. Use a tree walk independent of `minFileSizeBytes`.

`ScanService`: pass `emptyFolderRepository = EmptyFolderRepository(db)`.

`ScanRepository.pruneSessionsBefore`: inside the existing transaction, also call `database.emptyFolderDao().deleteBefore(cutoffId)`.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.scan.FileEnumeratorTest" --tests "ir.jaroo.scan.ScanCoordinatorTest" --tests "ir.jaroo.data.db.ScanPruneTest" --no-daemon --console=plain`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/ir/jaroo/scan/FileEnumerator.kt app/src/main/java/ir/jaroo/data/repo/EmptyFolderRepository.kt app/src/main/java/ir/jaroo/data/repo/ScanRepository.kt app/src/main/java/ir/jaroo/scan/ScanCoordinator.kt app/src/main/java/ir/jaroo/service/ScanService.kt app/src/test/java/ir/jaroo/scan app/src/test/java/ir/jaroo/data/db/ScanPruneTest.kt
git commit -m "feat(scan): find and persist empty folders"
```

---

### Task 5: Empty-folder category in the dashboard and UI

**Files:**
- Create: `app/src/main/java/ir/jaroo/ui/dashboard/DashboardCategories.kt`
- Modify: `app/src/main/java/ir/jaroo/ui/dashboard/DashboardViewModel.kt`
- Create: `app/src/main/java/ir/jaroo/ui/category/EmptyFolderCleaner.kt`
- Modify: `app/src/main/java/ir/jaroo/ui/category/CategoryViewModel.kt`
- Modify: `app/src/main/java/ir/jaroo/ui/category/CategoryScreen.kt`
- Test: `app/src/test/java/ir/jaroo/ui/dashboard/DashboardCategoriesTest.kt`
- Test: `app/src/test/java/ir/jaroo/ui/category/EmptyFolderCleanerTest.kt`

**Interfaces:**
- Produces: `DashboardCategories.build(stats: Map<String, TagDao.TagStats>, emptyFolderCount: Int): List<CategorySummary>`
- Produces: `EmptyFolderCleaner.deleteIfEmpty(path: String): Boolean`
- Produces: `CategoryUiState.folders: List<EmptyFolder>` and `CategoryViewModel.deleteFolder(folder)`.

- [ ] **Step 1: Write the failing tests**

```kotlin
class DashboardCategoriesTest {
    @Test
    fun emptyFolderCategoryAppearsOnlyWhenCountIsPositive() {
        val stats = mapOf(
            FileCategory.LARGE_FILE.name to TagDao.TagStats(FileCategory.LARGE_FILE.name, 2, 100)
        )

        assertTrue(DashboardCategories.build(stats, 0).none { it.tag == FileCategory.EMPTY_FOLDER.name })

        val withFolders = DashboardCategories.build(stats, 3)
        val folder = withFolders.single { it.tag == FileCategory.EMPTY_FOLDER.name }
        assertEquals(3, folder.count)
        assertEquals(0L, folder.totalBytes)
    }
}
```

```kotlin
class EmptyFolderCleanerTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun deletesOnlyAnEmptyDirectory() {
        val empty = File(tmp.root, "empty").apply { mkdirs() }
        assertTrue(EmptyFolderCleaner.deleteIfEmpty(empty.absolutePath))
        assertFalse(empty.exists())
    }

    @Test
    fun refusesWhenAFileAppeared() {
        val dir = File(tmp.root, "dir").apply { mkdirs() }
        File(dir, "x.txt").writeText("x")
        assertFalse(EmptyFolderCleaner.deleteIfEmpty(dir.absolutePath))
        assertTrue(dir.exists())
    }

    @Test
    fun refusesMissingDirectory() {
        assertFalse(EmptyFolderCleaner.deleteIfEmpty(File(tmp.root, "missing").absolutePath))
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.ui.dashboard.DashboardCategoriesTest" --tests "ir.jaroo.ui.category.EmptyFolderCleanerTest" --no-daemon --console=plain`
Expected: FAIL — unresolved references.

- [ ] **Step 3: Implement**

Move the `CategoryCatalog.orderedNames.mapNotNull { ... }` block from `DashboardViewModel` into `DashboardCategories.build`. For `EMPTY_FOLDER`, emit `CategorySummary(tag, title, emptyFolderCount, 0, warning = false, aiHint = info.fallbackHint)` only when `emptyFolderCount > 0`; other tags keep the existing `TagStats` mapping.

`DashboardViewModel`: add `emptyFolderRepo` and read `countBySession(latest.id)` in the same `withContext(IO)` block; pass to `DashboardCategories.build`.

`EmptyFolderCleaner.deleteIfEmpty`: return false unless `File(path).isDirectory`, `listFiles()` is non-null and empty, and `delete()` succeeds.

`CategoryViewModel`: add `emptyFolderRepo` and `private var sessionId: Long?`. In `load()`, store `session.id`; when `tag == FileCategory.EMPTY_FOLDER.name`, load `folders` and skip file advice. `deleteFolder(folder)` runs `EmptyFolderCleaner.deleteIfEmpty` on IO, deletes the row on success, sets a Persian message, and reloads. Selection methods are no-ops for the folder category.

`CategoryScreen`: for `state.tag == FileCategory.EMPTY_FOLDER.name`, show a folder list (`📁`, name, full path, «حذف پوشه»), hide the advice bar, the selection grid, and the bottom trash bar; show an `AlertDialog` before deleting with the text «این پوشه هیچ فایلی ندارد. حذفش دائمی است و به سبد نمی‌رود.» Header count uses `state.folders.size`.

- [ ] **Step 4: Run tests and compile**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.ui.dashboard.DashboardCategoriesTest" --tests "ir.jaroo.ui.category.EmptyFolderCleanerTest" --no-daemon --console=plain`
Then: `./gradlew assembleDebug --no-daemon --console=plain`
Expected: PASS and BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/ir/jaroo/ui app/src/test/java/ir/jaroo/ui
git commit -m "feat(ui): show and safely remove empty folders"
```

---

### Task 6: Installed APK detection

**Files:**
- Create: `app/src/main/java/ir/jaroo/scan/ApkInspector.kt`
- Modify: `app/src/main/java/ir/jaroo/scan/ScanCoordinator.kt`
- Modify: `app/src/main/java/ir/jaroo/service/ScanService.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Test: `app/src/test/java/ir/jaroo/scan/ScanCoordinatorTest.kt`

**Interfaces:**
- Produces: `interface ApkInspector { fun installedPackages(): Set<String>; fun packageName(apkPath: String): String? }`
- Produces: `PackageManagerApkInspector(context: Context)`
- Produces: `ScanCoordinator(..., apkInspector: ApkInspector? = null)`

- [ ] **Step 1: Write the failing test**

```kotlin
private class FakeApkInspector(
    private val installed: Set<String>,
    private val names: Map<String, String>
) : ApkInspector {
    override fun installedPackages() = installed
    override fun packageName(apkPath: String) = names[apkPath]
}

@Test
fun tagsOnlyApksWhosePackageIsInstalled() = runBlocking {
    val installed = write("Download/installed.apk", size = 2048)
    val other = write("Download/other.apk", size = 2048)
    val inspector = FakeApkInspector(
        installed = setOf("com.example.app"),
        names = mapOf(
            installed.absolutePath to "com.example.app",
            other.absolutePath to "com.example.other"
        )
    )

    coordinator(apkInspector = inspector).scan(sessionId)

    val tagged = fileRepo.filesByTag("INSTALLED_APK", sessionId).map { it.path }
    assertEquals(listOf(installed.absolutePath), tagged)
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.scan.ScanCoordinatorTest" --no-daemon --console=plain`
Expected: FAIL — `ApkInspector` unresolved.

- [ ] **Step 3: Implement**

`ApkInspector` and `PackageManagerApkInspector` use `getInstalledPackages(0).map { it.packageName }` and `getPackageArchiveInfo(path, 0)?.packageName` inside `runCatching`.

`ScanCoordinator`: add `apkInspector: ApkInspector? = null`. Compute `val installedPackages = runCatching { apkInspector?.installedPackages() }.getOrNull().orEmpty()` once before the persist loop. Pass `installedPackages` and `apkPackageResolver = { path -> runCatching { apkInspector?.packageName(path) }.getOrNull() }` into `persist`, which forwards them to `HeuristicTaggers.tagsFor`.

`ScanService`: pass `apkInspector = PackageManagerApkInspector(this)`.

Manifest: add `<uses-permission android:name="android.permission.QUERY_ALL_PACKAGES" />`.

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.scan.ScanCoordinatorTest" --no-daemon --console=plain`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/ir/jaroo/scan/ApkInspector.kt app/src/main/java/ir/jaroo/scan/ScanCoordinator.kt app/src/main/java/ir/jaroo/service/ScanService.kt app/src/main/AndroidManifest.xml app/src/test/java/ir/jaroo/scan/ScanCoordinatorTest.kt
git commit -m "feat(scan): tag APKs whose package is installed"
```

---

### Task 7: Duplicate groups stay consistent after trash and restore

**Files:**
- Create: `app/src/main/java/ir/jaroo/scan/DuplicateReconciler.kt`
- Modify: `app/src/main/java/ir/jaroo/data/repo/FileRepository.kt` (`replaceTagMembers`)
- Modify: `app/src/main/java/ir/jaroo/ui/category/CategoryViewModel.kt`
- Modify: `app/src/main/java/ir/jaroo/ui/trash/TrashViewModel.kt`
- Test: `app/src/test/java/ir/jaroo/scan/DuplicateReconcilerTest.kt`

**Interfaces:**
- Produces: `DuplicateReconciler(fileRepository, scanRepository) { suspend fun reconcile(sessionId: Long) }`
- Produces: `FileRepository.replaceTagMembers(tag: String, fileIds: Set<Long>)`
- Consumes: `NearDuplicateDetector.group(Map<String, Long>)` and `FileCategory.DUPLICATE_*`.

- [ ] **Step 1: Write the failing test**

```kotlin
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DuplicateReconcilerTest {
    // in-memory db + FileRepository + ScanRepository + session id, like ScanPruneTest
    @Test
    fun deletingOneCopyRemovesTheExactTagFromTheLeftoverAndItsGroup() = runBlocking {
        val first = insert(path = "/a.jpg", hashFull = "same", tag = "DUPLICATE_EXACT")
        val second = insert(path = "/b.jpg", hashFull = "same", tag = "DUPLICATE_EXACT")
        // both also carry LARGE_FILE
        fileRepo.setTagRefs(first, setOf("DUPLICATE_EXACT", "LARGE_FILE"))
        fileRepo.setTagRefs(second, setOf("DUPLICATE_EXACT", "LARGE_FILE"))
        scanRepo.insertDuplicateGroups(listOf(group(first)))

        db.fileDao().markDeleted(first, now = 1)
        DuplicateReconciler(fileRepo, scanRepo).reconcile(sessionId)

        assertTrue(fileRepo.filesByTag("DUPLICATE_EXACT", sessionId).isEmpty())
        assertTrue(fileRepo.filesByTag("LARGE_FILE", sessionId).any { it.id == second })
        assertEquals(0, scanRepo.countDuplicateGroupsBySession(sessionId))
    }

    @Test
    fun restoringACopyPutsItBackInTheGroup() = runBlocking {
        // same setup, mark deleted then present again, reconcile
        db.fileDao().markPresentByPath("/a.jpg", now = 2)
        DuplicateReconciler(fileRepo, scanRepo).reconcile(sessionId)

        assertEquals(2, fileRepo.filesByTag("DUPLICATE_EXACT", sessionId).size)
        assertEquals(1, scanRepo.countDuplicateGroupsBySession(sessionId))
    }

    @Test
    fun nearDuplicateTagFollowsPerceptualClusters() = runBlocking {
        val a = insertImage("/p1.jpg", perceptualHash = 0L)
        val b = insertImage("/p2.jpg", perceptualHash = 0L)
        fileRepo.setTagRefs(a, setOf("DUPLICATE_NEAR"))
        fileRepo.setTagRefs(b, setOf("DUPLICATE_NEAR"))
        db.fileDao().markDeleted(a, now = 1)

        DuplicateReconciler(fileRepo, scanRepo).reconcile(sessionId)

        assertTrue(fileRepo.filesByTag("DUPLICATE_NEAR", sessionId).isEmpty())
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.scan.DuplicateReconcilerTest" --no-daemon --console=plain`
Expected: FAIL — unresolved references.

- [ ] **Step 3: Implement**

`reconcile`: load all non-deleted files of the session; group by `hashFull` and keep groups of 2+; run `NearDuplicateDetector.group` on images with a `perceptualHash` and keep clusters; call `replaceTagMembers` for both tags; delete and rebuild `duplicate_groups` from the exact groups (representative = first file, total size = sum).

`FileRepository.replaceTagMembers` runs in `database.withTransaction { tagDao.deleteCrossRefsForTag(tag); if (ids.isNotEmpty()) tagDao.insertCrossRefs(ids.map { FileTagCrossRef(it, tag) }) }`.

`CategoryViewModel`: after a successful `trashManager.moveToTrash`, call `DuplicateReconciler(fileRepo, scanRepo).reconcile(sessionId)` when the tag is a duplicate category, then `load()`. Hold the session id from `load()`.

`TrashViewModel`: add `fileRepo`, `scanRepo`, and the reconciler; after `restore` returns `restored > 0`, run `scanRepo.getLatestSession()?.let { reconciler.reconcile(it.id) }` before `refresh()`.

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.scan.DuplicateReconcilerTest" --no-daemon --console=plain`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/ir/jaroo/scan/DuplicateReconciler.kt app/src/main/java/ir/jaroo/data/repo/FileRepository.kt app/src/main/java/ir/jaroo/ui/category/CategoryViewModel.kt app/src/main/java/ir/jaroo/ui/trash/TrashViewModel.kt app/src/test/java/ir/jaroo/scan/DuplicateReconcilerTest.kt
git commit -m "fix(duplicates): recompute groups after trash and restore"
```

---

### Task 8: Batch-limited indexing

**Files:**
- Modify: `app/src/main/java/ir/jaroo/search/SemanticIndexer.kt`
- Test: `app/src/test/java/ir/jaroo/search/SemanticIndexerBatchTest.kt`

**Interfaces:**
- Produces: `SemanticIndexer.run(modelId, dimension, limit: Int = Int.MAX_VALUE, onProgress)`.
- Produces: `IndexProgress.remaining: Int = 0` and `IndexSummary.remaining: Int = 0`.
- Rule: `limit <= 0` means “no limit”; the UI passes `Int.MAX_VALUE` for «همه».

- [ ] **Step 1: Write the failing test**

```kotlin
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SemanticIndexerBatchTest {
    @get:Rule val tmp = TemporaryFolder()
    // in-memory db, session, five real files with mimeType image/jpeg

    private class FakeEmbedder : MediaEmbedder {
        override val lastError: String? = null
        override val isReady = true
        override suspend fun embedText(text: String) = FloatArray(4) { 1f }
        override suspend fun embedImage(imageBytes: ByteArray) = FloatArray(4) { 1f }
        override suspend fun embedAudio(audioBytes: ByteArray) = FloatArray(4) { 1f }
    }

    @Test
    fun limitsEachRunAndReportsWhatIsLeft() = runBlocking {
        val indexer = SemanticIndexer(fileRepo, scanRepo, db.semanticDao(), FakeEmbedder())

        val first = indexer.run("model", 4, limit = 2)
        assertEquals(2, first.added)
        assertEquals(3, first.remaining)
        assertEquals(2, db.semanticDao().count())

        val second = indexer.run("model", 4, limit = 2)
        assertEquals(2, second.added)
        assertEquals(1, second.remaining)

        val third = indexer.run("model", 4, limit = 2)
        assertEquals(1, third.added)
        assertEquals(0, third.remaining)
        assertEquals(5, db.semanticDao().count())
    }

    @Test
    fun zeroOrNegativeMeansEverything() = runBlocking {
        val indexer = SemanticIndexer(fileRepo, scanRepo, db.semanticDao(), FakeEmbedder())
        val summary = indexer.run("model", 4, limit = 0)
        assertEquals(5, summary.added)
        assertEquals(0, summary.remaining)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.search.SemanticIndexerBatchTest" --no-daemon --console=plain`
Expected: FAIL — `limit` / `remaining` unresolved.

- [ ] **Step 3: Implement**

`run` and `runOnIo` take `limit`. Compute `val all = IndexPlanner.candidates(files, indexedPaths)`; `val effective = if (limit <= 0) Int.MAX_VALUE else limit`; `val candidates = all.take(effective)`; `val remaining = all.size - candidates.size`. Use `candidates.size` as `IndexProgress.total`. Add `remaining` to the initial, per-item, and final progress, and to `IndexSummary`. Do not change the resume behaviour: already indexed paths are still excluded by `IndexPlanner`.

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.search.SemanticIndexerBatchTest" --no-daemon --console=plain`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/ir/jaroo/search/SemanticIndexer.kt app/src/test/java/ir/jaroo/search/SemanticIndexerBatchTest.kt
git commit -m "feat(search): index a chosen number of items per run"
```

---

### Task 9: Batch controls and the index entry point in the search tab

**Files:**
- Modify: `app/src/main/java/ir/jaroo/ui/search/SearchViewModel.kt`
- Modify: `app/src/main/java/ir/jaroo/ui/search/SearchScreen.kt`

**Interfaces:**
- Produces: `SearchUiState.batchSize: Int = 200` and `SearchViewModel.setBatchSize(size: Int)`.
- Produces: `SearchScreen(onNavigateToModels: () -> Unit = {}, onOpenIndex: () -> Unit = {})`.
- Consumes: `IndexProgress.remaining` from Task 8.

- [ ] **Step 1: Compile the current UI (no new test; this task is UI-only)**

Run: `./gradlew compileDebugKotlin --no-daemon --console=plain`
Expected: BUILD SUCCESSFUL before changes.

- [ ] **Step 2: Implement the state and call**

`SearchUiState` gains `batchSize: Int = 200`. `setBatchSize` updates it. `startIndexing` reads `val limit = if (state.batchSize <= 0) Int.MAX_VALUE else state.batchSize` before launching and passes it to `indexer.run`.

- [ ] **Step 3: Implement the controls in `IndexCard`**

Add `onOpenIndex` to `IndexCard` and `SearchScreen`. In the idle state show:
- `Text("تعداد در این نوبت")`
- four `FilterChip`s: «۵۰»، «۲۰۰»، «۵۰۰»، «همه» (value `0`), selected from `state.batchSize`.
- the start button label: if `state.index.remaining > 0` then «ادامه (${remaining} مورد مانده)» else «به‌روزرسانی ایندکس».
- an `OutlinedButton(onClick = onOpenIndex) { Text("دیدن ایندکس") }`.

- [ ] **Step 4: Compile**

Run: `./gradlew assembleDebug --no-daemon --console=plain`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/ir/jaroo/ui/search/SearchViewModel.kt app/src/main/java/ir/jaroo/ui/search/SearchScreen.kt
git commit -m "feat(search): choose the index batch and open the index browser"
```

---

### Task 10: Index browser

**Files:**
- Modify: `app/src/main/java/ir/jaroo/data/db/dao/SemanticDao.kt`
- Create: `app/src/main/java/ir/jaroo/ui/search/IndexBrowserViewModel.kt`
- Create: `app/src/main/java/ir/jaroo/ui/search/IndexBrowserScreen.kt`
- Modify: `app/src/main/java/ir/jaroo/ui/nav/JarooNavHost.kt`
- Test: `app/src/test/java/ir/jaroo/search/SemanticDaoSummaryTest.kt`

**Interfaces:**
- Produces: `SemanticDao.IndexItem(id, fileId, path, name, kind, mimeType, sizeBytes, indexedAt)`
- Produces: `SemanticDao.KindCount(kind, count)`
- Produces: `SemanticDao.summaryAll(): List<IndexItem>` (no `vector` column) and `countsByKind(): List<KindCount>`.
- Produces: `IndexBrowserScreen(onBack: () -> Unit = {})`.

- [ ] **Step 1: Write the failing DAO test**

```kotlin
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SemanticDaoSummaryTest {
    // in-memory db

    @Test
    fun summaryOmitsVectorsAndCountsKinds() = runBlocking {
        val dao = db.semanticDao()
        dao.upsert(vector("/a.jpg", "PHOTO"))
        dao.upsert(vector("/b.mp4", "VIDEO"))

        val items = dao.summaryAll()
        assertEquals(2, items.size)
        assertEquals("PHOTO", items.single { it.path == "/a.jpg" }.kind)

        val counts = dao.countsByKind().associate { it.kind to it.count }
        assertEquals(1, counts["PHOTO"])
        assertEquals(1, counts["VIDEO"])
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.search.SemanticDaoSummaryTest" --no-daemon --console=plain`
Expected: FAIL — `summaryAll` / `countsByKind` unresolved.

- [ ] **Step 3: Implement the DAO, ViewModel, screen and route**

DAO: add the two POJOs and the two `@Query`s exactly as in the Interfaces block.

`IndexBrowserViewModel`: load `summaryAll()` and `countsByKind()` on refresh; `filter: String?` for `PHOTO`/`VIDEO`/`AUDIO`/`null`; `removeFromIndex(item)` deletes by path; `moveToTrash(item)` resolves the file by path in the latest session, uses the same `TrashManager` setup as `SearchViewModel`, then deletes the vector; refresh after both.

`IndexBrowserScreen`: header with total and kind chips; `LazyColumn` rows with `MediaThumb(path, mimeType)`, name, Persian kind label, size, and the two text buttons «حذف از ایندکس» and «انتقال به سبد»; a message card for outcomes. Persian only.

`JarooNavHost`: add `composable("index") { IndexBrowserScreen(onBack = { navController.popBackStack() }) }`, and pass `onOpenIndex = { navController.navigate("index") }` to `SearchScreen`.

- [ ] **Step 4: Run the DAO test and compile**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.search.SemanticDaoSummaryTest" --no-daemon --console=plain`
Then: `./gradlew assembleDebug --no-daemon --console=plain`
Expected: PASS and BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/ir/jaroo/data/db/dao/SemanticDao.kt app/src/main/java/ir/jaroo/ui/search app/src/main/java/ir/jaroo/ui/nav/JarooNavHost.kt app/src/test/java/ir/jaroo/search/SemanticDaoSummaryTest.kt
git commit -m "feat(search): add an index browser with per-item removal"
```

---

### Task 11: Full verification, docs and beta 11

**Files:**
- Create: `docs/releases/v1.1.0-beta.11.md`
- Modify: `docs/stabilization/progress.md`
- Modify: `app/build.gradle.kts` (`versionCode = 12`)

- [ ] **Step 1: Run the whole suite**

Run: `./gradlew testDebugUnitTest --no-daemon --console=plain`
Expected: BUILD SUCCESSFUL; record the total test count (204 baseline + new tests).

- [ ] **Step 2: Write release notes and update the ledger**

Persian notes covering: file kinds, empty folders, installed APKs, duplicate consistency, batch indexing, index browser, and what still needs device verification. Update `progress.md` with the new phase and evidence.

- [ ] **Step 3: Bump and build the signed release**

Set `versionCode = 12` and run:

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 \
       SSL_CERT_FILE=/etc/ssl/certs/ca-certificates.crt \
       KEYSTORE_PASSWORD=jaroo-pass KEY_PASSWORD=jaroo-pass
./gradlew assembleRelease --no-daemon --console=plain
sha256sum app/build/outputs/apk/release/app-release.apk
/usr/lib/android-sdk/build-tools/36.0.0/aapt2 dump badging \
  app/build/outputs/apk/release/app-release.apk | head -1
```

Expected: BUILD SUCCESSFUL, `versionCode='12'`.

- [ ] **Step 4: Commit and publish**

```bash
git add -A
git commit -m "chore(release): jaroo 1.1.0-beta.11"
git push origin master
gh release create v1.1.0-beta.11 --prerelease \
  --title "جارو ۱.۱ — پیش‌نمایش (بتا ۱۱)" \
  --notes-file docs/releases/v1.1.0-beta.11.md \
  app/build/outputs/apk/release/app-release.apk
```

- [ ] **Step 5: Verify the published artifact**

```bash
cd /tmp && rm -f jaroo-beta11.apk
gh release download v1.1.0-beta.11 -R Hajsharifi/jaroo -p app-release.apk -O jaroo-beta11.apk --clobber
sha256sum jaroo-beta11.apk
/usr/lib/android-sdk/build-tools/36.0.0/apksigner verify --print-certs /tmp/jaroo-beta11.apk | head -2
```

Expected: the downloaded SHA-256 equals the local file, and the certificate is `bd1d6913…0cfa`.
