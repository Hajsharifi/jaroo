# App Storage Cleanup Hand-off Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** From the «سهم اپ‌ها از حافظه» list, the user can reach the official Android app-info page of any app in one tap, see the whole list (not 40), and filter it by name.

**Architecture:** Three pure, JVM-testable pieces carry the behaviour: an intent builder (action + `package:` URI), a search filter, and the existing ranking helper without its 40-app cap. The Compose screen wires them together and only *launches* the intent; if launching fails the user stays on the screen with a message.

**Tech Stack:** Kotlin 2.0, Jetpack Compose Material3, Android `Settings.ACTION_APPLICATION_DETAILS_SETTINGS`, JUnit4 unit tests (no Robolectric needed).

**Spec:** `docs/superpowers/specs/2026-12-04-app-storage-cleanup-design.md`

## Global Constraints

- The app never deletes, moves or writes any file. No trash, no uninstall button, no bulk action.
- All UI copy is Persian with Persian digits; no English words except package names and model names.
- Every behaviour change needs a regression test; the suite must stay green (currently 458 tests, 0 failures).
- No new dependencies, no native dependencies, no database migration, no R8.
- `versionCode` 34 / `versionName "1.1.0"` for this release; signing key unchanged.
- Release rule: publish **without** `--prerelease`; verify with `gh api repos/Hajsharifi/jaroo/releases/latest`.
- Build box is memory-constrained: never run two Gradle builds concurrently; use `--no-daemon --max-workers=1`.

## Review Focus

- A package that was uninstalled between the query and the tap: the intent must not crash the app.
- A package name with unusual characters: the `package:` URI must be built exactly, never URL-encoded away.
- An app with no launchable settings page (some system packages): launching may throw `ActivityNotFoundException` — the screen must survive it.
- Search input in Persian with a trailing space, or an empty box: the list must not empty itself by accident.
- An app whose display label is identical to its package name: search must still match it.

---

### Task 1: Intent builder for the app-info page

**Files:**
- Create: `app/src/main/java/ir/jaroo/ui/apps/AppSettingsIntent.kt`
- Test: `app/src/test/java/ir/jaroo/ui/apps/AppSettingsIntentTest.kt`

**Interfaces:**
- Consumes: nothing.
- Produces: `object AppSettingsIntent { fun appDetails(packageName: String): Intent }` — an intent with action `Settings.ACTION_APPLICATION_DETAILS_SETTINGS` and data `Uri.parse("package:$packageName")`. Throws `IllegalArgumentException` only if `packageName` is blank (caller must filter those out).

- [ ] **Step 1: Write the failing test**

`android.net.Uri.parse` is a stub in plain JVM tests, so this test runs on Robolectric (already used by the project; the SDK 34 jar is cached offline).

```kotlin
package ir.jaroo.ui.apps

import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppSettingsIntentTest {

    @Test
    fun theIntentOpensTheAppInfoPageOfThatPackage() {
        val intent = AppSettingsIntent.appDetails("com.android.camera")

        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals("package:com.android.camera", intent.data.toString())
    }

    @Test
    fun aPackageNameWithDigitsAndDotsIsKeptExactly() {
        val intent = AppSettingsIntent.appDetails("com.foo.bar2")

        assertEquals("package:com.foo.bar2", intent.data.toString())
    }

    @Test
    fun aBlankPackageNameIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            AppSettingsIntent.appDetails("  ")
        }
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.ui.apps.AppSettingsIntentTest" --no-daemon --max-workers=1 --console=plain`
Expected: FAIL with "Unresolved reference 'AppSettingsIntent'".

- [ ] **Step 3: Implement `AppSettingsIntent`**

Create `app/src/main/java/ir/jaroo/ui/apps/AppSettingsIntent.kt`:

```kotlin
package ir.jaroo.ui.apps

import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * The one way a normal app can hand the user over to Android's own storage
 * controls: the official app-info page of a package.
 */
object AppSettingsIntent {

    fun appDetails(packageName: String): Intent {
        require(packageName.isNotBlank()) { "package name must not be blank" }
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName")
        )
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.ui.apps.AppSettingsIntentTest" --no-daemon --max-workers=1 --console=plain`
Expected: PASS (2 tests).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/ir/jaroo/ui/apps/AppSettingsIntent.kt app/src/test/java/ir/jaroo/ui/apps/AppSettingsIntentTest.kt
git commit -m "feat: build the intent that opens an app's Android settings page"
```

---

### Task 2: Search filter for the app list

**Files:**
- Create: `app/src/main/java/ir/jaroo/ui/apps/AppStorageSearch.kt`
- Test: `app/src/test/java/ir/jaroo/ui/apps/AppStorageSearchTest.kt`

**Interfaces:**
- Consumes: `ir.jaroo.util.AppStorageEntry` (fields `packageName`, `label`).
- Produces: `object AppStorageSearch { fun filter(entries: List<AppStorageEntry>, query: String): List<AppStorageEntry> }` — keeps the original order; a blank query returns the input unchanged; matching is case-insensitive and trims the query.

- [ ] **Step 1: Write the failing test**

```kotlin
package ir.jaroo.ui.apps

import ir.jaroo.util.AppStorageEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class AppStorageSearchTest {

    private val camera = AppStorageEntry("com.android.camera", "دوربین", dataBytes = 10)
    private val telegram = AppStorageEntry("org.telegram.messenger", "تلگرام", dataBytes = 20)

    @Test
    fun anEmptyQueryKeepsEverything() {
        assertEquals(listOf(camera, telegram), AppStorageSearch.filter(listOf(camera, telegram), ""))
    }

    @Test
    fun theDisplayNameFindsTheApp() {
        assertEquals(listOf(camera), AppStorageSearch.filter(listOf(camera, telegram), "دوربین"))
    }

    @Test
    fun thePackageNameFindsTheApp() {
        assertEquals(listOf(telegram), AppStorageSearch.filter(listOf(camera, telegram), "telegram"))
    }

    @Test
    fun theMatchIgnoresLetterCase() {
        assertEquals(listOf(camera), AppStorageSearch.filter(listOf(camera, telegram), "CAMERA"))
    }

    @Test
    fun surroundingSpacesDoNotChangeTheResult() {
        assertEquals(listOf(camera), AppStorageSearch.filter(listOf(camera, telegram), "  دوربین  "))
    }

    @Test
    fun aQueryWithoutAMatchLeavesTheListEmpty() {
        assertEquals(emptyList<AppStorageEntry>(), AppStorageSearch.filter(listOf(camera, telegram), "zzz"))
    }

    @Test
    fun anAppWhoseLabelEqualsItsPackageNameIsStillFound() {
        val raw = AppStorageEntry("com.raw.app", "com.raw.app", dataBytes = 5)

        assertEquals(listOf(raw), AppStorageSearch.filter(listOf(raw), "raw.app"))
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.ui.apps.AppStorageSearchTest" --no-daemon --max-workers=1 --console=plain`
Expected: FAIL with "Unresolved reference 'AppStorageSearch'".

- [ ] **Step 3: Implement `AppStorageSearch`**

Create `app/src/main/java/ir/jaroo/ui/apps/AppStorageSearch.kt`:

```kotlin
package ir.jaroo.ui.apps

import ir.jaroo.util.AppStorageEntry

/** Filters the app-storage list by display name or package name. */
object AppStorageSearch {

    fun filter(entries: List<AppStorageEntry>, query: String): List<AppStorageEntry> {
        val needle = query.trim()
        if (needle.isEmpty()) return entries
        return entries.filter { entry ->
            entry.label.contains(needle, ignoreCase = true) ||
                entry.packageName.contains(needle, ignoreCase = true)
        }
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.ui.apps.AppStorageSearchTest" --no-daemon --max-workers=1 --console=plain`
Expected: PASS (7 tests).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/ir/jaroo/ui/apps/AppStorageSearch.kt app/src/test/java/ir/jaroo/ui/apps/AppStorageSearchTest.kt
git commit -m "feat: filter the app-storage list by name or package"
```

---

### Task 3: The whole list, not the first 40

**Files:**
- Modify: `app/src/main/java/ir/jaroo/util/AppStorageRanking.kt`
- Modify: `app/src/main/java/ir/jaroo/ui/apps/AppStorageUi.kt`
- Test: `app/src/test/java/ir/jaroo/util/AppStorageRankingTest.kt`

**Interfaces:**
- Consumes: nothing new.
- Produces: `AppStorageRanking.rank(entries: List<AppStorageEntry>, limit: Int = Int.MAX_VALUE): List<AppStorageEntry>` — the default no longer truncates. `AppStorageUi.loaded(...)` keeps calling `rank(entries)` and therefore returns every app.

- [ ] **Step 1: Write the failing test**

Append to `app/src/test/java/ir/jaroo/util/AppStorageRankingTest.kt`:

```kotlin
    @Test
    fun byDefaultEveryAppIsKept() {
        val entries = (1..120).map { entry("com.app$it", it.toLong()) }

        assertEquals(120, AppStorageRanking.rank(entries).size)
    }

    @Test
    fun anExplicitLimitStillTruncates() {
        val entries = (1..120).map { entry("com.app$it", it.toLong()) }

        assertEquals(10, AppStorageRanking.rank(entries, limit = 10).size)
    }
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.util.AppStorageRankingTest" --no-daemon --max-workers=1 --console=plain`
Expected: FAIL — `byDefaultEveryAppIsKept` sees 40 apps instead of 120.

- [ ] **Step 3: Remove the default cap**

In `app/src/main/java/ir/jaroo/util/AppStorageRanking.kt` change the signature of `rank` from `limit: Int = 40` to `limit: Int = Int.MAX_VALUE`. Keep `limit.coerceAtLeast(1)` and everything else unchanged.

- [ ] **Step 4: Run the test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.util.AppStorageRankingTest" --no-daemon --max-workers=1 --console=plain`
Expected: PASS (all tests in the file).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/ir/jaroo/util/AppStorageRanking.kt app/src/test/java/ir/jaroo/util/AppStorageRankingTest.kt
git commit -m "feat: show every app in the app-storage list"
```

---

### Task 4: The screen — settings button, guide card and search field

**Files:**
- Modify: `app/src/main/java/ir/jaroo/ui/apps/AppStorageScreen.kt`
- Modify: `app/src/main/java/ir/jaroo/ui/apps/AppStorageUi.kt`
- Test: `app/src/test/java/ir/jaroo/ui/apps/AppStorageUiTest.kt`

**Interfaces:**
- Consumes: `AppSettingsIntent.appDetails(packageName: String): Intent` (Task 1), `AppStorageSearch.filter(entries: List<AppStorageEntry>, query: String): List<AppStorageEntry>` (Task 2).
- Produces: `AppStorageUi.guideText(): String` — Persian sentence that names both taps («تنظیمات» then «حافظه»). `AppStorageUi.emptySearchText(): String` — Persian sentence shown when a search hides every app.

- [ ] **Step 1: Write the failing test**

Append to `app/src/test/java/ir/jaroo/ui/apps/AppStorageUiTest.kt`:

```kotlin
    @Test
    fun theGuideTextNamesBothTaps() {
        val guide = AppStorageUi.guideText()

        assertTrue(guide.contains("تنظیمات"))
        assertTrue(guide.contains("حافظه"))
    }

    @Test
    fun theEmptySearchTextSaysNothingMatched() {
        assertTrue(AppStorageUi.emptySearchText().contains("نتیجه"))
    }
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.ui.apps.AppStorageUiTest" --no-daemon --max-workers=1 --console=plain`
Expected: FAIL with "Unresolved reference 'guideText'".

- [ ] **Step 3: Add the two strings to `AppStorageUi`**

Add to `app/src/main/java/ir/jaroo/ui/apps/AppStorageUi.kt`:

```kotlin
    /** Tells the user where the clear buttons live in Android's own screen. */
    fun guideText(): String =
        "برای آزادسازی حافظه: «تنظیمات» هر اپ را بزن، بعد «حافظه» و بعد " +
            "«پاک کردن حافظهٔ نهان» یا «حذف داده‌ها»."

    /** Shown when the search box hides every app. */
    fun emptySearchText(): String = "برای این عبارت نتیجه‌ای پیدا نشد."
```

- [ ] **Step 4: Wire the screen**

In `app/src/main/java/ir/jaroo/ui/apps/AppStorageScreen.kt`:

1. Add imports: `android.widget.Toast`, `androidx.compose.material3.OutlinedTextField`, `androidx.compose.material3.TextButton` (already imported), `androidx.compose.runtime.getValue`/`setValue` (already), `ir.jaroo.ui.apps.AppStorageSearch` (same package, no import needed).
2. Add state in `AppStorageScreen`: `var query by remember { mutableStateOf("") }` and `var openError by remember { mutableStateOf(false) }`.
3. Compute the visible list once: `val visibleEntries = AppStorageSearch.filter(state.entries, query)`.
4. Put the guide card above the `LazyColumn` (after the source label / platform note block, before the list), containing `AppStorageUi.guideText()`.
5. Put an `OutlinedTextField` above the `LazyColumn` with `value = query`, `onValueChange = { query = it }`, `label = { Text("جست‌وجوی اپ") }`, `singleLine = true`, `modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)`.
6. Change `items(state.entries, ...)` to `items(visibleEntries, ...)`.
7. Add an item before the list content when `visibleEntries.isEmpty() && state.entries.isNotEmpty()` showing `AppStorageUi.emptySearchText()`.
8. Add a `TextButton("تنظیمات")` inside each row (after the size column) whose click runs:

```kotlin
runCatching {
    context.startActivity(AppSettingsIntent.appDetails(entry.packageName))
}.onFailure {
    Toast.makeText(context, "برنامه باز نشد", Toast.LENGTH_SHORT).show()
}
```

Keep the existing per-row text («اپ / داده / کش») unchanged. Keep the whole screen Persian.

- [ ] **Step 5: Run the tests to verify they pass**

Run: `./gradlew testDebugUnitTest --tests "ir.jaroo.ui.apps.*" --no-daemon --max-workers=1 --console=plain`
Expected: PASS.

- [ ] **Step 6: Compile the release variant**

Run: `./gradlew assembleRelease --no-daemon --max-workers=1 --console=plain` (with `KEYSTORE_PASSWORD=jaroo-pass KEY_PASSWORD=jaroo-pass`).
Expected: BUILD SUCCESSFUL.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/ir/jaroo/ui/apps/AppStorageScreen.kt app/src/main/java/ir/jaroo/ui/apps/AppStorageUi.kt app/src/test/java/ir/jaroo/ui/apps/AppStorageUiTest.kt
git commit -m "feat: open an app's Android settings from the app-storage list"
```

---

### Task 5: Ship as beta 34

**Files:**
- Modify: `app/build.gradle.kts` (`versionCode = 35`)
- Create: `docs/releases/v1.1.0-beta.34.md`
- Modify: `docs/stabilization/progress.md`

**Interfaces:**
- Consumes: everything from Tasks 1–4.
- Produces: the published release.

- [ ] **Step 1: Run the whole suite**

Run: `./gradlew testDebugUnitTest --no-daemon --max-workers=1 --console=plain`
Expected: BUILD SUCCESSFUL, and the XML reports show 0 failures.

- [ ] **Step 2: Bump the version and write the release notes**

Set `versionCode = 35` in `app/build.gradle.kts` (keep `versionName = "1.1.0"`), write `docs/releases/v1.1.0-beta.34.md` in Persian covering: the settings hand-off, the full list, the search field, the guide card, the evidence (test count), and the build values.

- [ ] **Step 3: Build and verify the signed APK**

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 SSL_CERT_FILE=/etc/ssl/certs/ca-certificates.crt KEYSTORE_PASSWORD=jaroo-pass KEY_PASSWORD=jaroo-pass
./gradlew assembleRelease --no-daemon --max-workers=1 --console=plain
/usr/lib/android-sdk/build-tools/36.0.0/aapt2 dump badging app/build/outputs/apk/release/app-release.apk | head -1
/usr/lib/android-sdk/build-tools/36.0.0/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

Expected: `versionCode='35'`, and the certificate SHA-256 is `bd1d691398641f059d4a29fdb258d1502fdd5e708a4d9cdc9f62a4137310cfa0`.

- [ ] **Step 4: Commit and push**

```bash
git add -A
git commit -m "chore(release): jaroo 1.1.0-beta.34"
git push origin master
git tag -a v1.1.0-beta.34 -m "جارو ۱.۱ — پیش‌نمایش (بتا ۳۴)"
git push origin v1.1.0-beta.34
```

- [ ] **Step 5: Publish without `--prerelease`**

```bash
gh release create v1.1.0-beta.34 --title "جارو ۱.۱ — پیش‌نمایش (بتا ۳۴)" --notes-file docs/releases/v1.1.0-beta.34.md app/build/outputs/apk/release/app-release.apk
gh api repos/Hajsharifi/jaroo/releases/latest --jq '{tag: .tag_name, prerelease: .prerelease, sha: .assets[0].digest}'
```

Expected: `tag` is `v1.1.0-beta.34`, `prerelease` is `false`, and the asset digest equals the local `sha256sum` of the APK.

- [ ] **Step 6: Verify the published asset**

```bash
gh release download v1.1.0-beta.34 --repo Hajsharifi/jaroo --pattern "app-release.apk" --dir /tmp/jaroo-beta34
sha256sum /tmp/jaroo-beta34/app-release.apk
```

Expected: the same SHA-256 as the local build.
