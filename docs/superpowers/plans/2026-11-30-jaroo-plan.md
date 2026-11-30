# نقشهٔ اجرای «جارو»

> **برای اجراکننده‌ها:** زیرمهارت الزامی: `subagent-driven-development` یا `executing-plans`. هر قدم با `- [ ]` پیگیری شود.

**هدف:** ساخت اپ اندروید شخصی که حافظه را اسکن می‌کند، با موتور قاعده‌محور فایل‌های قابل حذف را پیدا می‌کند، پیشنهادها را با مدل لوکال توضیح می‌دهد و حذف را فقط با تأیید کاربر و از طریق سبد بازیافت انجام می‌دهد.

**معماری:** یک ماژول `app` با لایه‌های `data` (Room/DataStore)، `scan` (پیمایش، هش، تشخیص)، `trash`، `ai` (llama.cpp + ابزارهای فقط‌خواندنی) و `ui` (Compose). منطق خالص روی JVM تست می‌شود؛ وابستگی‌های اندرویدی پشت اینترفیس می‌روند تا فیک‌پذیر باشند.

**پشته:** Kotlin 2.x، Jetpack Compose (M3)، Hilt، Room + KSP، DataStore، WorkManager، Coil، OkHttp، kotlinx-serialization، llama.cpp (JNI).

**Spec:** `2026-11-30-jaroo-design.md` (کنار همین فایل).

## قیدهای سراسری
- `minSdk 30`، `compileSdk/targetSdk 36`، فقط `arm64-v8a` برای لایهٔ native.
- `namespace/applicationId = ir.jaroo`، نام نمایشی «جارو».
- رابط فارسی RTL، اعداد فارسی، بدون رابط انگلیسی.
- هیچ ترافیک شبکه‌ای جز دانلود مدل؛ هیچ حذف خودکاری؛ بدون روت؛ بدون انتشار در استور.
- مدل فعال تک‌عدد، حجم ≤۱ گیگ، پیش‌فرض Gemma 3 1B Q4_K_M.
- اسکن با Foreground Service، قابل لغو، توقف زیر ۱۵٪ باتری؛ چت هنگام اسکن غیرفعال.
- منطق خالص بدون وابستگی اندروید و با تست JVM؛ هر تسک با کامیت تمام می‌شود.
- قبل از Task 16: نصب NDK 27 و CMake؛ فضای دیسک بررسی شود.

## کانون بازبینی
۱. فایل وسط اسکن توسط اپ دیگری حذف شود → رد شود، بدون کرش، نتیجهٔ ناقص حفظ شود.
۲. مجوز «همهٔ فایل‌ها» وسط اسکن پس گرفته شود → توقف تمیز با پیام قابل اقدام.
۳. مسیرهای عجیب (یونیکد/راست‌به‌چپ/ایموجی/نام خیلی بلند) → هش، سبد، بازگردانی و UI درست.
۴. برخورد نام در سبد و اشغال مسیر مقصد هنگام بازگردانی → پسوند یکتا، بدون بازنویسی.
۵. پر شدن دیسک در مسیر کپی (سبد بین‌ولومی) → توقف ایمن، بدون فایل نیمه‌کاره یا ازدست‌رفته.

---

## ساختار فایل
```
jaroo/
  settings.gradle.kts · build.gradle.kts · gradle/libs.versions.toml
  app/build.gradle.kts · app/src/main/AndroidManifest.xml
  app/src/main/java/ir/jaroo/
    JarooApp.kt · MainActivity.kt
    di/            AppModule, DatabaseModule, ScannerModule, AiModule
    data/db/       JarooDatabase + entity/ (ScannedFile, FileTag, FileTagCrossRef,
                   DuplicateGroup, ScanSession, TrashEntry, ChatMessage, Explanation)
                   dao/ (FileDao, TagDao, DuplicateGroupDao, ScanSessionDao, TrashDao,
                         ChatDao, ExplanationDao)
    data/repo/     FileRepository, TrashRepository, ScanRepository, SettingsRepository
    data/prefs/    SettingsDataStore
    scan/          ScanConfig, ScanProgress, FileEnumerator, ScanCoordinator
    scan/hash/     FileHasher
    scan/metadata/ MediaMetadataReader, StorageStatsProvider
    scan/detect/   ExactDuplicateDetector, PerceptualHash, NearDuplicateDetector,
                   BlurDetector, HeuristicTaggers
    trash/         TrashManager, MediaStoreNotifier
    ai/            LlmEngine, LlamaCppEngine, ModelManager, ModelCatalog, ScanContextBuilder,
                   ReadOnlyTools, ChatRouter, ExplanationGenerator, PromptTemplates
    service/       ScanService, ScanNotifications, WeeklyScanWorker, BatteryGuard
    ui/            theme/, nav/, onboarding/, dashboard/, category/, trash/, chat/,
                   settings/, common/
    util/          PersianNumbers, Formatters, Clock
  app/src/main/cpp/  CMakeLists.txt, llama_jni.cpp
  app/src/test/java/ir/jaroo/...        (JVM/Robolectric)
  app/src/androidTest/java/ir/jaroo/... (Room/MediaStore واقعی)
```

---

## تسک‌ها

### Task 1: اسکلت پروژه و ابزارها
**فایل‌ها:** فایل‌های Gradle، مانیفست، `JarooApp`، `MainActivity`، تم RTL، ناوبری با صفحه‌های خالی، `util/PersianNumbers.kt`.
**اینترفیس‌ها:** تولید `fun toPersianDigits(input: String): String`.
- [ ] ۱. `sdkmanager` برای NDK 27 و CMake؛ `local.properties` با `sdk.dir`.
- [ ] ۲. تست ناموفق `PersianNumbersTest.toPersianDigits_convertsAndKeepsSeparators` با ادعای `"1403/09/08" → "۱۴۰۳/۰۹/۰۸"`.
- [ ] ۳. اجرای `./gradlew testDebugUnitTest --tests '*PersianNumbersTest*'` → FAIL.
- [ ] ۴. پیاده‌سازی + اسکلت Compose/Hilt/ناوبری.
- [ ] ۵. تست و `./gradlew assembleDebug` → PASS؛ کامیت `chore: scaffold jaroo app`.

### Task 2: لایهٔ داده
**فایل‌ها:** entityها، DAOها، `JarooDatabase`، `SettingsDataStore`، `FileRepository`، `ScanRepository`.
**اینترفیس‌ها:** تولید `ScannedFile`, `FileTag`, `FileTagCrossRef`, `TrashEntry`, `ScanSession`؛ `FileDao.filesByTag(tag): Flow<List<ScannedFile>>`، `TagDao.unionBytes(tags): Long`، `ScanSessionDao.latest()`.
- [ ] ۱. تست‌های Room در حافظه (Robolectric): درج فایل و کوئری برچسب؛ اتحاد بایت‌ها بدون شمارش دوباره؛ round-trip آستانه‌ها در DataStore.
- [ ] ۲. اجرا → FAIL.
- [ ] ۳. پیاده‌سازی entity/DAO/DB/Repository.
- [ ] ۴. اجرا → PASS؛ کامیت `feat: data layer with room and settings`.

### Task 3: پیمایش فایل و استثناها
**فایل‌ها:** `scan/ScanConfig.kt`، `scan/FileEnumerator.kt`.
**اینترفیس‌ها:** تولید `data class RawFile(path: String, sizeBytes: Long, lastModifiedEpochMs: Long)`؛ `fun enumerate(root: File, config: ScanConfig): Sequence<RawFile>`؛ `ScanConfig(excludedPaths: Set<String>, includeHidden: Boolean, minFileSizeBytes: Long = 262_144)`.
- [ ] ۱. تست با پوشهٔ موقت: رد شدن `Android/data`، `Android/obb`، پوشهٔ خود اپ، پوشه‌های مخفی؛ پوشهٔ بدون مجوز خواندن کرش نکند.
- [ ] ۲. اجرا → FAIL؛ ۳. پیاده‌سازی؛ ۴. PASS؛ ۵. کامیت `feat: file enumeration with exclusions`.

### Task 4: متادیتا و آمار حافظه
**فایل‌ها:** `MediaMetadataReader` (+ پیاده‌سازی MediaStore)، `StorageStatsProvider` (+ پیاده‌سازی StatFs).
**اینترفیس‌ها:** تولید `FileMeta(width, height, durationMs, mimeType)`؛ `suspend fun read(path): FileMeta?`؛ `StorageSummary(totalBytes, freeBytes, usedBytes)`.
- [ ] ۱. تست JVM برای محاسبهٔ `usedBytes = total - free` و فرمت فارسی حجم؛ تست instrumented برای کوئری MediaStore روی دستگاه.
- [ ] ۲. FAIL؛ ۳. پیاده‌سازی؛ ۴. PASS؛ ۵. کامیت `feat: media metadata and storage stats`.

### Task 5: هش و تکراری دقیق
**فایل‌ها:** `scan/hash/FileHasher.kt`، `scan/detect/ExactDuplicateDetector.kt`.
**اینترفیس‌ها:** تولید `suspend fun partialHash(file, 65536): String`، `suspend fun fullHash(file): String`، `suspend fun find(files, config): List<DuplicateGroup>`.
- [ ] ۱. تست با سه فایل موقت: دو تای یکسان گروه می‌شوند؛ هم‌اندازه با محتوای متفاوت نه؛ کوچک‌تر از آستانه نادیده.
- [ ] ۲. FAIL؛ ۳. پیاده‌سازی (استریم بافر ۶۴KB، هش گروهی)؛ ۴. PASS؛ ۵. کامیت `feat: exact duplicate detection`.

### Task 6: هش ادراکی و تقریباً تکراری
**فایل‌ها:** `PerceptualHash.kt`، `NearDuplicateDetector.kt`.
**اینترفیس‌ها:** تولید `fun dHash(pixels: IntArray, width: Int, height: Int): Long`، `fun distance(a: Long, b: Long): Int`، `fun group(hashes: Map<String, Long>, maxDistance: Int = 5): List<List<String>>`.
- [ ] ۱. تست: تصویر یکنواخت با خودش فاصلهٔ ۰؛ دو گرادیان مختلف فاصلهٔ >۵؛ گروه‌بندی زنجیره‌ای درست.
- [ ] ۲. FAIL؛ ۳. پیاده‌سازی؛ ۴. PASS؛ ۵. کامیت `feat: perceptual hash and near duplicates`.

### Task 7: تشخیص تاری
**فایل‌ها:** `BlurDetector.kt`.
**اینترفیس‌ها:** تولید `fun score(pixels: IntArray, w: Int, h: Int): Double`، `fun isBlurry(score: Double, threshold: Double): Boolean`.
- [ ] ۱. تست: شطرنجی تیز امتیاز بالا؛ خاکستری یکنواخت امتیاز پایین؛ آستانه قابل تنظیم.
- [ ] ۲. FAIL؛ ۳. پیاده‌سازی لاپلاسین روی تصویر کوچک‌شده؛ ۴. PASS؛ ۵. کامیت `feat: blur detection`.

### Task 8: برچسب‌زن‌های قاعده‌محور
**فایل‌ها:** `HeuristicTaggers.kt`.
**اینترفیس‌ها:** تولید `fun tags(file: RawFile, meta: FileMeta?, now: Instant, config: ScanConfig, installed: Set<String>): Set<FileTag>`.
- [ ] ۱. تست برای هر قاعده با ساعت/مسیر جعلی: اسکرین‌شات قدیمی، دانلود قدیمی، فایل بزرگ، APK نصب‌شده، ویدیوی بزرگ، و رسانهٔ اپ دیگر (با پرچم هشدار).
- [ ] ۲. FAIL؛ ۳. پیاده‌سازی؛ ۴. PASS؛ ۵. کامیت `feat: heuristic taggers`.

### Task 9: هماهنگ‌کنندهٔ اسکن، کش افزایشی و ادامه
**فایل‌ها:** `ScanCoordinator.kt`، `ScanProgress.kt`، `ScanResult.kt`.
**اینترفیس‌ها:** مصرف Task 3–8؛ تولید `suspend fun scan(sessionId: Long, onProgress: (ScanProgress) -> Unit): ScanResult`؛ `ScanResult(completed: Boolean, filesSeen: Int, bytesScanned: Long)`.
- [ ] ۱. تست با فیک‌ها + Room در حافظه: لغو، نتیجهٔ ناقص را حفظ می‌کند؛ اسکن دوباره فایل بدون تغییر (path+size+mtime) را دوباره هش نمی‌کند؛ فایل حذف‌شده mark می‌شود؛ خطای مجوز اسکن را متوقف می‌کند.
- [ ] ۲. FAIL؛ ۳. پیاده‌سازی؛ ۴. PASS؛ ۵. کامیت `feat: resumable incremental scan coordinator`.

### Task 10: سرویس اسکن، لغو و باتری
**فایل‌ها:** `ScanService.kt`، `ScanNotifications.kt`، `BatteryGuard.kt`.
**اینترفیس‌ها:** تولید `fun shouldPause(levelPercent: Int, charging: Boolean): Boolean`.
- [ ] ۱. تست `BatteryGuardTest`: زیر ۱۵ و بدون شارژ → توقف؛ زیر ۱۵ با شارژ → ادامه؛ بالای ۱۵ → ادامه.
- [ ] ۲. FAIL؛ ۳. پیاده‌سازی سرویس `dataSync`، اکشن لغو، نوتیفیکیشن پیشرفت.
- [ ] ۴. PASS؛ ۵. چک‌لیست دستی روی گوشی (لغو/ادامه/نوتیفیکیشن)؛ کامیت `feat: foreground scan service`.

### Task 11: داشبورد
**فایل‌ها:** `ui/dashboard/DashboardScreen.kt`, `DashboardViewModel.kt`, `ui/common/…`.
**اینترفیس‌ها:** تولید `DashboardState(totalBytes, freeBytes, usedBytes, freedBytes, trashBytes, categories: List<CategorySummary>)`؛ «آزادشده» = مجموع بایت‌های حذف‌شدهٔ دائمی از سبد.
- [ ] ۱. تست `DashboardStateTest` با ریپازیتوری جعلی: سبد خالی → freed=0 و pending>0؛ پس از خالی‌کردن → freed افزایش و pending صفر.
- [ ] ۲. تست Compose: اعداد فارسی نمایش داده شوند.
- [ ] ۳. FAIL؛ ۴. پیاده‌سازی؛ ۵. PASS؛ کامیت `feat: dashboard with freed vs pending bytes`.

### Task 12: مرور دسته و انتخاب
**فایل‌ها:** `ui/category/CategoryScreen.kt`, `CategoryViewModel.kt`, `SelectionCalculator.kt`.
**اینترفیس‌ها:** تولید `fun selectedBytes(selectedIds: Set<Long>, files: List<ScannedFile>): Long` (اجتماع بدون شمارش دوباره)؛ `CategoryViewModel` با برچسب هشدار برای رسانهٔ اپ دیگر.
- [ ] ۱. تست: فایل مشترک بین دو دسته یک‌بار شمرده شود؛ انتخاب/لغو مجموع را درست به‌روز کند؛ Compose: دکمهٔ «انتقال به سبد» با انتخاب صفر غیرفعال.
- [ ] ۲. FAIL؛ ۳. پیاده‌سازی؛ ۴. PASS؛ ۵. کامیت `feat: category review and selection math`.

### Task 13: سبد بازیافت و رابط آن
**فایل‌ها:** `trash/TrashManager.kt`, `trash/MediaStoreNotifier.kt`, `ui/trash/TrashScreen.kt`, `TrashViewModel.kt`.
**اینترفیس‌ها:** تولید `suspend fun moveToTrash(paths: List<String>): MoveResult`، `restore(ids: List<Long>)`، `empty()`؛ مسیر سبد `Android/media/ir.jaroo/trash`.
- [ ] ۱. تست JVM با پوشهٔ موقت: رفت‌وبرگشت کامل؛ برخورد نام → پسوند ` (1)`؛ مقصد اشغال هنگام بازگردانی بازنویسی نشود؛ فایل ناپدید → رد شود؛ کپی نیمه‌کاره پاک شود.
- [ ] ۲. FAIL؛ ۳. پیاده‌سازی + نوتیفایر جعلی MediaStore.
- [ ] ۴. تست Compose: «خالی‌کردن» بدون تأیید اجرا نشود.
- [ ] ۵. PASS؛ کامیت `feat: safe trash with restore and confirmation`.

### Task 14: تنظیمات و فیلتر مجدد از کش
**فایل‌ها:** `ui/settings/SettingsScreen.kt`, `SettingsViewModel.kt`؛ گسترش `SettingsDataStore` و `FileRepository`.
**اینترفیس‌ها:** تولید `suspend fun requeryTags(config: ScanConfig): Map<FileTag, Int>` (بدون اسکن مجدد).
- [ ] ۱. تست: تغییر آستانهٔ فایل بزرگ از ۱۰۰ به ۵۰ مگ، تعداد برچسب‌ها را از کش عوض کند و اسکنر صدا زده نشود.
- [ ] ۲. FAIL؛ ۳. پیاده‌سازی؛ ۴. PASS؛ ۵. کامیت `feat: settings with instant cache refilter`.

### Task 15: مدیریت مدل
**فایل‌ها:** `ai/ModelManager.kt`, `ModelCatalog.kt`, `ModelInfo.kt`, `ui/settings/ModelSection.kt`.
**اینترفیس‌ها:** تولید `fun download(url: String, sha256: String, dest: File): Flow<DownloadState>`، `importFrom(uri)`، `delete()`، `activeModel(): ModelInfo?`.
- [ ] ۱. تست با MockWebServer: دانلود موفق + تطبیق checksum؛ عدم تطبیق → فایل حذف شود؛ ترتیب پیشرفت؛ لغو؛ فضای ناکافی → خطای روشن.
- [ ] ۲. FAIL؛ ۳. پیاده‌سازی (فقط Wi-Fi، checksum اجباری)؛ ۴. PASS؛ ۵. کامیت `feat: verified model download and sideload`.

### Task 16: موتور LLM (llama.cpp JNI)
**فایل‌ها:** `ai/LlmEngine.kt`, `LlamaCppEngine.kt`, `app/src/main/cpp/CMakeLists.txt`, `llama_jni.cpp`, `FakeLlmEngine.kt`.
**اینترفیس‌ها:** تولید `interface LlmEngine { suspend fun load(path: String); fun generate(prompt: String, maxTokens: Int): Flow<String>; fun close() }`.
- [ ] ۱. تست JVM با `FakeLlmEngine`: استریم توکن‌ها به ترتیب و بستن تمیز هنگام لغو.
- [ ] ۲. FAIL؛ ۳. پیاده‌سازی JNI + CMake با پشتیبانی صفحهٔ ۱۶KB؛ ۴. PASS.
- [ ] ۵. تست دستی روی گوشی: لود GGUF و تولید متن فارسی؛ کامیت `feat: llama.cpp engine`.

### Task 17: زمینهٔ اسکن، ابزارها، مسیریاب و توضیح‌ها
**فایل‌ها:** `ScanContextBuilder.kt`, `ReadOnlyTools.kt`, `ChatRouter.kt`, `ExplanationGenerator.kt`, `PromptTemplates.kt`.
**اینترفیس‌ها:** تولید `build(scanId, tokenBudget = 1200): String`؛ `get_storage_summary()`، `list_category_items(tag, limit)`، `get_file_details(fileId)`؛ `route(question): RoutedQuestion`؛ `explain(tag): String` با کش بر اساس scanId+tag+modelId.
- [ ] ۱. تست‌ها: خلاصه شامل تعداد/حجم دسته‌ها؛ کوتاه‌سازی تا سقف توکن؛ مسیریابی «چی بیشترین فضا رو گرفته؟» به خلاصه و «عکس‌های تکراری» به لیست؛ نام فایل حاوی نقل‌قول/خط جدید/متن تزریقی به‌درستی escape شود؛ بدون مدل، متن قالبی برگردد.
- [ ] ۲. FAIL؛ ۳. پیاده‌سازی؛ ۴. PASS؛ ۵. کامیت `feat: grounded ai context, tools, router`.

### Task 18: رابط چت
**فایل‌ها:** `ui/chat/ChatScreen.kt`, `ChatViewModel.kt`؛ گسترش `ChatDao`.
**اینترفیس‌ها:** تولید `ChatUiState(messages, streaming, modelReady, scanRunning, error)`.
- [ ] ۱. تست Compose با موتور جعلی: ارسال پیام → نمایش تدریجی متن؛ هنگام اسکن ورودی غیرفعال؛ بدون مدل پیام راهنما.
- [ ] ۲. FAIL؛ ۳. پیاده‌سازی؛ ۴. PASS؛ ۵. کامیت `feat: streaming chat ui`.

### Task 19: سیم‌کشی نهایی، تست دستگاه و خروجی
**فایل‌ها:** `OnboardingScreen.kt`، `JarooNavHost.kt`، DI نهایی، `README.md`، تنظیم امضای release.
- [ ] ۱. خوش‌آمد + راهنمای مجوز + دانلود اختیاری مدل؛ هشدار «با حذف اپ سبد پاک می‌شود».
- [ ] ۲. چک‌لیست روی 11T Pro: اسکن واقعی، لغو/ادامه، نمونهٔ تکراری‌ها، تاری، سبد/بازگردانی/خالی‌کردن، هماهنگی گالری، چت فارسی، حالت بدون مدل، توقف باتری.
- [ ] ۳. کالیبراسیون آستانهٔ تاری و بنچمارک مدل روی دستگاه.
- [ ] ۴. `./gradlew assembleRelease` و نصب APK با adb.
- [ ] ۵. کامیت `chore: onboarding, release build, device qa`.

---

## اجرا
روش پیشنهادی: **Native** — تسک‌ها به‌شدت به اینترفیس‌های هم وابسته‌اند و تست نهایی فقط روی گوشی واقعی ممکن است؛ یک نفر با دید کامل کمتر اشتباه سیم‌کشی می‌کند. پس از پایان، یک بازبین تازه کل شاخه را بررسی کند.