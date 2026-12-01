# فاز ۰ — گزارش پایه

> تاریخ: ۲۰۲۶-۱۲-۰۲ · کامیت مبنا: `8066232` · شاخه: `master`
> روش: خواندن کد + اجرای بیلد و تست. در این فاز هیچ کدی تغییر نکرد.

## ۱. وضعیت پایهٔ بیلد و تست

| مورد | نتیجه |
|---|---|
| `testDebugUnitTest` | ✅ ۱۷۰ تست در ۳۲ کلاس |
| `assembleRelease` | ✅ APK امضاشده، SHA-256 بتا ۸: `d46d52a1…f8d0279a` |
| `androidTest` | ❌ وجود ندارد |
| تست مهاجرت | ❌ نه زیرساخت، نه `room-testing` |
| شمای Room | ❌ `exportSchema = false` |

`compileSdk = 36` با AGP `8.5.2` فقط به‌خاطر `android.suppressUnsupportedCompileSdk=36` کار می‌کند.

## ۲. نقشهٔ معماری

```
MainActivity → JarooNavHost (۶ تب)
  dashboard / category / chat / search / trash / settings / models / lab
      └─ ViewModel (۷) → Repository → Room DAO
ScanService (Foreground/dataSync) → ScanCoordinator
      ├─ FileEnumerator → فیلتر مسیر/حجم/مخفی
      ├─ AndroidMediaMetadataReader + FileHasher + ImageHashProvider
      ├─ ExactDuplicateDetector / NearDuplicateDetector / HeuristicTaggers
      └─ FileRepository + ScanRepository + ScanProgressStore/Bus
AI: ModelStore → ModelManager (دانلود + SHA-256) → EngineProvider
      ├─ LiteRtLlmEngine (چت/عکس)
      └─ LiteRtEmbeddingEngine (جست‌وجو)   ← هرگز هم‌زمان
Search: SemanticIndexer → AudioSampler/VideoSampler → VectorCodec
      → SemanticDao → SearchRanker (cosine کامل)
Trash: TrashManager → TrashRepository + MediaStoreNotifier
```

هیچ DI واقعی وجود ندارد؛ Hilt فقط در کاتالوگ نسخه‌های بی‌استفاده هست.

## ۳. وابستگی‌ها

| مورد | مقدار | یادداشت |
|---|---|---|
| Kotlin / KSP / Compose | 2.0.0 / 2.0.0-1.0.24 / 1.5.10 | سازگار |
| LiteRT-LM | 0.19.1 | متادیتای Kotlin 2.4؛ با `-Xskip-metadata-version-check` سرکوب‌شده |
| AGP / Gradle | 8.5.2 / 8.7 | SDK 36 پشتیبانی‌نشده و سرکوب‌شده |
| coroutines | force 1.8.1 | Room 2.6.1 متادیتای ۱.۱۱ را نمی‌خواند |
| `gradle/libs.versions.toml` | بی‌استفاده و متناقض | `litertlm 0.18.1`، `minSdk 30`، نسخه‌های تست کهنه |

## ۴. شمای دیتابیس (نسخهٔ ۲)

۱۰ موجودیت: `scanned_files`، `file_tags`، `file_tag_cross_ref`، `duplicate_groups`،
`scan_sessions`، `trash_entries`، `chat_messages`، `explanations`،
`semantic_vectors`، `semantic_meta`.

- تنها FKها در `file_tag_cross_ref` هستند (CASCADE).
- `scanned_files` هیچ ایندکسی روی `path` یا `scanSessionId` ندارد.
- `semantic_vectors` ایندکس یکتای `path` دارد.
- مهاجرت ۱→۲ فقط دو جدول تازه است؛ هیچ ستونی تغییر نکرده.

## ۵. باگ‌های تأییدشده

| # | شدت | مورد | شاهد |
|---|---|---|---|
| B1 | P0 | جابه‌جایی فایل به سبد پیش از ثبت ردیف؛ مرگ پروسه یعنی فایل بی‌رد | `trash/TrashManager.kt` (`moveToTrash`، `restore`) |
| B2 | P0 | مهاجرت مخرب در دو سازنده؛ `exportSchema=false` | `JarooDatabase.kt:41,64`، `DatabaseModule.kt:19` |
| B3 | P1 | هفت نمونهٔ مستقل Room در یک پروسه؛ singleton مرده | ۷ فراخوانی `DatabaseModule.provideDatabase` |
| B4 | P1 | بلعیدن `CancellationException` | `ScanService.kt:141`، `ScanCoordinator.kt:83/136/151/292`، `SemanticIndexer.kt` |
| B5 | P1 | هش کامل غیرقابل‌توقف | `scan/hash/FileHasher.kt:25,33` |
| B6 | P1 | هیچ session قدیمی پاک نمی‌شود | `FileDao.deleteOldSessions` بدون فراخوانی |
| B7 | P1 | بردار جست‌وجو به `fileId` اسکن قدیمی قفل است | `SemanticVector.fileId` + `SearchViewModel` |
| B8 | P2 | رمز امضا در سورس | `app/build.gradle.kts:45,47` |
| B9 | P2 | کاتالوگ نسخه‌های کهنه | `gradle/libs.versions.toml` |
| B10 | P2 | receiver ناموجود در مانیفست | `.service.BootReceiver` |
| B11 | P3 | `blurScore` و `createdAt` در هر اسکن بازنویسی می‌شوند | `ScanCoordinator` |

## ۶. تست‌های موجود

۱۷۰ تست: اسکن/تشخیص ۵۱، جست‌وجو ۱۲، UI ۲۱، دیتا ۱۷، سبد ۷، مدل/AI ۴۹، سرویس ۱۶.
شکاف‌ها: مهاجرت، تزریق خطای سبد، لغو، هم‌زمانی دانلود، هر چیز روی دستگاه.

## ۷. قابل تأیید نیست

بارگذاری مدل جست‌وجو، کیفیت فارسی، سرعت ایندکس روی SD888، رفتار پس‌زمینهٔ HyperOS،
و سناریوهای فاز ۶ — فقط با گوشی.
