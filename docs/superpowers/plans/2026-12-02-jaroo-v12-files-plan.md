# Jaroo v12 «دیدن همهٔ فایل‌ها» Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the file kinds from v11 usable: a file browser with type/search/sort/folder views, a change view against the previous scan, type filters inside every category, and a dashboard entry.

**Architecture:** All filtering, sorting, folder aggregation, and previous-scan comparison live in a pure `FileBrowser` object so they are testable without Android. `FilesViewModel` loads the latest session's files once and recomputes the display lists. The screen is Compose-only and reuses `MediaThumb`/`MediaPreviewDialog`. Category filtering is a small addition to `CategoryUiState` (`kindFilter` + `visibleFiles`). No database migration.

**Tech Stack:** Kotlin 2.0, Jetpack Compose Material 3, Room, Robolectric + JUnit4, Gradle 8.5, minSdk 31 / targetSdk 36.

**Spec:** `docs/superpowers/specs/2026-12-02-jaroo-v12-files-design.md`

## Global Constraints

- Fully offline; no new dependencies.
- Never auto-delete; the preview's trash action uses the existing `TrashManager`.
- Persian RTL UI with Persian digits; no English UI strings.
- No database migration for v12; `scanned_files.kind` already exists.
- Baseline: 230 unit tests green, `versionCode = 12`.
- Build/test command: `export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 SSL_CERT_FILE=/etc/ssl/certs/ca-certificates.crt && cd /root/jaroo && ./gradlew testDebugUnitTest --no-daemon --console=plain`
- Each task ends with its tests green and one commit.

## Review Focus

- **Case-insensitive name search must find Persian and Latin names.** Pinned in Task 1.
- **Folder totals must not double-count files and must use the immediate parent.** Pinned in Task 1.
- **The change view must not report a file as both added and grown.** Pinned in Task 1.
- **Category type filtering must update the header count and “select all”.** Pinned in Task 4.
- **A missing previous session must show an empty change view, not crash.** Pinned in Task 1/2.

---

### Task 1: Pure file browser logic

**Files:**
- Create: `app/src/main/java/ir/jaroo/ui/files/FileBrowser.kt`
- Create: `app/src/main/java/ir/jaroo/ui/files/FileKindLabels.kt`
- Test: `app/src/test/java/ir/jaroo/ui/files/FileBrowserTest.kt`

**Interfaces:**
- Produces: `enum class FileSort { SIZE, DATE, NAME }`
- Produces: `data class FolderSummary(path: String, name: String, count: Int, bytes: Long)`
- Produces: `data class ScanChanges(added: List<ScannedFile>, removed: List<ScannedFile>, grown: List<ScannedFile>)`
- Produces: `object FileBrowser` with `visible(files, kind, query, folder)`, `sorted(files, sort)`, `folders(files, limit = 50)`, `changes(previous, latest)`
- Produces: `fun fileKindLabel(kind: String?): String`

- [ ] **Step 1: Write the failing test**

```kotlin
package ir.jaroo.ui.files

class FileBrowserTest {
    private fun file(path: String, size: Long, date: Long, kind: String) = ScannedFile(
        path = path, name = path.substringAfterLast('/'), sizeBytes = size,
        lastModifiedEpochMs = date, mimeType = null, kind = kind,
        width = null, height = null, durationMs = null, scanSessionId = 1
    )

    @Test fun filtersByKindQueryAndFolder() {
        val files = listOf(
            file("/DCIM/Sea.JPG", 10, 1, "PHOTO"),
            file("/DCIM/report.pdf", 20, 2, "DOCUMENT"),
            file("/Download/report.zip", 30, 3, "ARCHIVE")
        )
        assertEquals(listOf("/DCIM/Sea.JPG"), FileBrowser.visible(files, FileKind.PHOTO, "", null).map { it.path })
        assertEquals(2, FileBrowser.visible(files, null, "REPORT", null).size)
        assertEquals(listOf("/DCIM/report.pdf"), FileBrowser.visible(files, null, "", "/DCIM").map { it.path })
    }

    @Test fun sortsBySizeDateAndName() {
        val small = file("/a.jpg", 10, 2, "PHOTO")
        val large = file("/b.jpg", 30, 1, "PHOTO")
        assertEquals(listOf(large, small), FileBrowser.sorted(listOf(small, large), FileSort.SIZE))
        assertEquals(listOf(small, large), FileBrowser.sorted(listOf(small, large), FileSort.DATE))
        assertEquals(listOf(small, large), FileBrowser.sorted(listOf(large, small), FileSort.NAME))
    }

    @Test fun folderTotalsUseTheImmediateParent() {
        val files = listOf(
            file("/DCIM/a.jpg", 10, 1, "PHOTO"),
            file("/DCIM/b.jpg", 20, 1, "PHOTO"),
            file("/Download/c.zip", 5, 1, "ARCHIVE")
        )
        val folders = FileBrowser.folders(files)
        assertEquals("/DCIM", folders.first().path)
        assertEquals(2, folders.first().count)
        assertEquals(30L, folders.first().bytes)
    }

    @Test fun changesReportAddedRemovedAndGrownOnce() {
        val previous = listOf(file("/a.jpg", 10, 1, "PHOTO"), file("/b.jpg", 10, 1, "PHOTO"))
        val latest = listOf(file("/a.jpg", 20, 1, "PHOTO"), file("/c.jpg", 10, 1, "PHOTO"))
        val changes = FileBrowser.changes(previous, latest)
        assertEquals(listOf("/c.jpg"), changes.added.map { it.path })
        assertEquals(listOf("/b.jpg"), changes.removed.map { it.path })
        assertEquals(listOf("/a.jpg"), changes.grown.map { it.path })
        assertTrue(changes.added.none { it.path == "/a.jpg" })
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.ui.files.FileBrowserTest" --no-daemon --console=plain`
Expected: FAIL — unresolved references.

- [ ] **Step 3: Implement**

`visible`: trim query; keep files where kind matches (`file.kind == kind.name`), name contains query ignoring case, and `file.path.substringBeforeLast('/') == folder` when folder is non-null.
`sorted`: SIZE = size desc then name; DATE = lastModified desc then name; NAME = lowercase name.
`folders`: group by `substringBeforeLast('/')`, map to `FolderSummary(path, lastSegment.ifBlank { path }, count, sum)`, sort by bytes desc, take limit.
`changes`: paths present only in latest → added; only in previous → removed; in both with larger latest size → grown.
`fileKindLabel`: PHOTO عکس، VIDEO ویدیو، AUDIO صدا، DOCUMENT سند، ARCHIVE آرشیو، APK «APK»، OTHER سایر، null سایر.

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.ui.files.FileBrowserTest" --no-daemon --console=plain`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/ir/jaroo/ui/files app/src/test/java/ir/jaroo/ui/files
git commit -m "feat(files): add pure browser filtering, sorting and scan diff"
```

---

### Task 2: Previous-session lookup

**Files:**
- Modify: `app/src/main/java/ir/jaroo/data/db/dao/ScanSessionDao.kt`
- Modify: `app/src/main/java/ir/jaroo/data/repo/ScanRepository.kt`

**Interfaces:**
- Produces: `ScanSessionDao.previous(): ScanSession?`
- Produces: `ScanRepository.getPreviousSession(): ScanSession?`

- [ ] **Step 1: Implement the query and repository method**

```kotlin
@Query("SELECT * FROM scan_sessions ORDER BY startedAt DESC LIMIT 1 OFFSET 1")
suspend fun previous(): ScanSession?

suspend fun getPreviousSession(): ScanSession? = sessionDao.previous()
```

- [ ] **Step 2: Compile**

Run: `./gradlew compileDebugKotlin --no-daemon --console=plain`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/ir/jaroo/data/db/dao/ScanSessionDao.kt app/src/main/java/ir/jaroo/data/repo/ScanRepository.kt
git commit -m "feat(scan): expose the previous scan session"
```

---

### Task 3: Files view model

**Files:**
- Create: `app/src/main/java/ir/jaroo/ui/files/FilesViewModel.kt`

**Interfaces:**
- Produces: `enum class BrowserMode { FILES, FOLDERS, CHANGES }`
- Produces: `data class FilesUiState(...)` with `all`, `display`, `folders`, `changes`, `kind`, `sort`, `query`, `folder`, `mode`, `hasPrevious`, `loading`, `message`
- Produces: `FilesViewModel.load()`, `setKind`, `setSort`, `setQuery`, `setFolder`, `setMode`, `trash(file)`, `clearMessage()`
- Consumes: `FileBrowser` (Task 1), `getPreviousSession` (Task 2).

- [ ] **Step 1: Implement the ViewModel**

`load()`:
- latest session; if null, `loading = false` and return.
- `all = fileRepo.getAllFilesBySession(latest.id)`.
- `previous = scanRepo.getPreviousSession()?.let { fileRepo.getAllFilesBySession(it.id) }`.
- `folders = FileBrowser.folders(all)`.
- `changes = previous?.let { FileBrowser.changes(it, all) } ?: ScanChanges()`.
- `hasPrevious = previous != null`.
- `display = recomputeDisplay(...)`.

`recompute()` applies `FileBrowser.visible(all, kind, query, folder)` then `FileBrowser.sorted(..., sort)`.

`setFolder(path)` sets `folder` and `mode = FILES`. `setKind` clears `selected`/message. `trash(file)` uses `TrashManager` exactly like `CategoryViewModel` (root from `TrashManager.rootFor(application)`, `TrashRepository(db)`, `AndroidMediaStoreNotifier`), then `load()` and a Persian message.

- [ ] **Step 2: Compile**

Run: `./gradlew compileDebugKotlin --no-daemon --console=plain`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/ir/jaroo/ui/files/FilesViewModel.kt
git commit -m "feat(files): load and filter the latest scan"
```

---

### Task 4: Files screen, navigation and dashboard entry

**Files:**
- Create: `app/src/main/java/ir/jaroo/ui/files/FilesScreen.kt`
- Modify: `app/src/main/java/ir/jaroo/ui/nav/JarooNavHost.kt`
- Modify: `app/src/main/java/ir/jaroo/ui/dashboard/DashboardScreen.kt`

**Interfaces:**
- Produces: `FilesScreen(onBack: () -> Unit = {})`
- Produces: `DashboardScreen(onNavigateToCategory, onNavigateToFiles)`
- Route: `files`.

- [ ] **Step 1: Implement `FilesScreen`**

Header with back and total count/bytes. Search `OutlinedTextField`. Mode chips «فایلها»، «پوشهها»، «تغییرها». In FILES mode: kind chips (only kinds present; «همه» first) and sort chips «حجم»، «تاریخ»، «نام»; `LazyVerticalGrid(GridCells.Fixed(3))` of `MediaThumb` cells with the filename overlay; tap opens `MediaPreviewDialog` with `onTrash = { vm.trash(file); preview = null }`. In FOLDERS mode: `LazyColumn` of cards (name, path, count, size) that call `vm.setFolder(path)`. In CHANGES mode: three labelled sections (تازه/حذفشده/بزرگشده) with counts and compact rows; an empty message when `!hasPrevious`. A clear-folder chip when `folder != null`.

- [ ] **Step 2: Wire navigation**

In `JarooNavHost`: import `FilesScreen`; pass `onNavigateToFiles = { navController.navigate("files") }` to `DashboardScreen`; add `composable("files") { FilesScreen(onBack = { navController.popBackStack() }) }`.

- [ ] **Step 3: Add the dashboard card**

After `StorageCard`, add an item card «مرور فایلها» with the subtitle «عکس، ویدیو، سند، آرشیو و بقیه — با فیلتر و جستوجو» and `onClick = onNavigateToFiles`.

- [ ] **Step 4: Compile**

Run: `./gradlew assembleDebug --no-daemon --console=plain`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/ir/jaroo/ui/files app/src/main/java/ir/jaroo/ui/nav/JarooNavHost.kt app/src/main/java/ir/jaroo/ui/dashboard/DashboardScreen.kt
git commit -m "feat(files): add the browser screen and a dashboard entry"
```

---

### Task 5: Type filter inside categories

**Files:**
- Modify: `app/src/main/java/ir/jaroo/ui/category/CategoryViewModel.kt`
- Modify: `app/src/main/java/ir/jaroo/ui/category/CategoryScreen.kt`
- Test: `app/src/test/java/ir/jaroo/ui/category/CategoryFilterTest.kt`

**Interfaces:**
- Produces: `CategoryUiState.kindFilter: FileKind? = null`
- Produces: `CategoryUiState.visibleFiles: List<ScannedFile>`
- Produces: `CategoryViewModel.setKindFilter(kind: FileKind?)`

- [ ] **Step 1: Write the failing filter test**

```kotlin
class CategoryFilterTest {
    @Test fun visibleFilesFollowTheKindFilter() {
        val photo = ScannedFile(path="/a.jpg", name="a.jpg", sizeBytes=10, lastModifiedEpochMs=1, mimeType=null, kind="PHOTO", width=null, height=null, durationMs=null, scanSessionId=1)
        val doc = photo.copy(id=2, path="/b.pdf", name="b.pdf", kind="DOCUMENT")
        val state = CategoryUiState(tag="LARGE_FILE", files=listOf(photo, doc), kindFilter=FileKind.PHOTO)
        assertEquals(listOf(photo), state.visibleFiles)
    }
}
```

- [ ] **Step 2: Implement**

`visibleFiles` filters by `kindFilter?.name`. `setKindFilter` updates the filter and clears `selectedIds`. `toggleAll` and `selectSuggested` use `visibleFiles`. `CategoryScreen` shows a kind chip row above the grid when the category contains more than one kind; the header count/size and the grid use `visibleFiles`.

- [ ] **Step 3: Run test and compile**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.ui.category.CategoryFilterTest" --no-daemon --console=plain`
Then: `./gradlew assembleDebug --no-daemon --console=plain`
Expected: PASS and BUILD SUCCESSFUL.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/ir/jaroo/ui/category app/src/test/java/ir/jaroo/ui/category/CategoryFilterTest.kt
git commit -m "feat(category): filter the file list by kind"
```

---

### Task 6: Full verification and beta 12

**Files:**
- Create: `docs/releases/v1.1.0-beta.12.md`
- Modify: `docs/stabilization/progress.md`
- Modify: `app/build.gradle.kts` (`versionCode = 13`)

- [ ] **Step 1: Run the whole suite**

Run: `./gradlew testDebugUnitTest --no-daemon --console=plain`
Expected: BUILD SUCCESSFUL, 230 baseline + new tests, 0 failures.

- [ ] **Step 2: Write Persian release notes and update the ledger.**

- [ ] **Step 3: Bump and build the signed release**

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 \
       SSL_CERT_FILE=/etc/ssl/certs/ca-certificates.crt \
       KEYSTORE_PASSWORD=jaroo-pass KEY_PASSWORD=jaroo-pass
./gradlew assembleRelease --no-daemon --console=plain
sha256sum app/build/outputs/apk/release/app-release.apk
```

- [ ] **Step 4: Commit, push, publish, verify**

```bash
git add -A && git commit -m "chore(release): jaroo 1.1.0-beta.12"
git push origin master
gh release create v1.1.0-beta.12 --prerelease \
  --title "جارو ۱.۱ — پیش‌نمایش (بتا ۱۲)" \
  --notes-file docs/releases/v1.1.0-beta.12.md \
  app/build/outputs/apk/release/app-release.apk
cd /tmp && gh release download v1.1.0-beta.12 -R Hajsharifi/jaroo -p app-release.apk -O jaroo-beta12.apk --clobber
sha256sum jaroo-beta12.apk
/usr/lib/android-sdk/build-tools/36.0.0/apksigner verify --print-certs /tmp/jaroo-beta12.apk | head -2
```
