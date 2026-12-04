**Jaroo (جارو) — on-device Android storage advisor.** Everything runs locally; the
app never uploads your files and never deletes anything without your explicit
confirmation.

**جارو — مشاور حافظهٔ اندروید که همه‌چیز روی همان گوشی پردازش می‌شود.** بدون آپلود،
بدون حذف خودکار؛ هر حذف از طریق سبد بازیافت و با تأیید خودتان انجام می‌شود.

---

## Features / امکانات

- **Storage scan** of shared storage, resumable and incremental; hashes of
  unchanged files are reused from the previous scan.
  اسکن کامل/افزایشی و قابل ادامه؛ هش فایل‌های بدون تغییر از اسکن قبلی بازاستفاده می‌شود.
- **Rule-based cleanup suggestions**: exact duplicates (3-pass hashing),
  near-duplicates (dHash clustering), blurry photos, old screenshots, large
  files/videos, old downloads and archives, installed APKs, other-app media and
  empty folders.
  دسته‌های قابل حذف با قواعد قابل‌اتکا: تکراری دقیق، تقریباً تکراری، تار، قدیمی، بزرگ، APK و پوشهٔ خالی.
- **Trash with restore** — files move to trash first, never straight to deletion;
  emptying the trash needs an explicit confirmation.
  سبد بازیافت با بازگردانی؛ خالی‌کردن فقط با تأیید صریح.
- **Semantic photo search** (EmbeddingGemma 2, on-device) — search by description
  or by another photo.
  جست‌وجوی معنایی عکس با مدال روی گوشی؛ با توصیف یا با عکس.
- **Tools tab** — storage treemap, photo insights (dominant colour, EXIF
  location, camera/screenshot class, quality score), colour search, location
  search, zero-shot auto-tags, face clustering, and Persian/English OCR.
  ابزارها: نقشهٔ حافظه، تحلیل عکس، جست‌وجو با رنگ و مکان، برچسب خودکار، خوشه‌بندی چهره و OCR.
- **Local AI assistant** — chat and ask questions about a photo using local
  LiteRT-LM models (Gemma 4, Qwen3/Qwen3.5, LFM3) with resumable downloads and
  SHA-256 verification.
  دستیار لوکال: چت و پرسش از عکس با مدل‌های روی گوشی؛ دانلود قابل‌ادامه با تأیید امضا.
- **Home-screen widget** and quick-settings tile, local crash reporter,
  database backup/restore, CSV export.
  ویجت و کاشی تنظیمات سریع، گزارش کرش محلی، پشتیبان‌گیری/بازیابی و خروجی CSV.

## Install / نصب

Sideload the `app-release.apk` from the
[Releases](https://github.com/Hajsharifi/jaroo/releases) page, then grant the
"All files access" permission on first launch. Signing key:

```
CN=Jaroo, OU=Personal, O=Jaroo, L=Tehran, ST=Tehran, C=IR
SHA-256: bd1d691398641f059d4a29fdb258d1502fdd5e708a4d9cdc9f62a4137310cfa0
```

## Build / ساخت

```bash
./gradlew assembleDebug       # unsigned-to-debug APK, no key needed

KEYSTORE_PASSWORD=... KEY_PASSWORD=... ./gradlew assembleRelease   # signed release APK
```

Requirements: JDK 17, Android SDK 36, minSdk 31 (Android 12+). The signing key
never lives in the repository (`keystore/release.keystore` is git-ignored);
passwords are read from the environment only.

## Models / مدل‌ها

Models are downloaded on demand from the **Models** tab, verified by SHA-256, and
stored in the app's private storage. Wording-tuned Persian prompts, a resumable
downloader and a free-space guard are included. Nothing is fetched at runtime
except a model the user explicitly downloads.

## Privacy / حریم خصوصی

- No network use except downloading a model the user explicitly asks for.
- No analytics, no telemetry, no accounts, no cloud sync.
- All scans, tags, face samples and OCR text stay in the local database.
- Nothing is deleted without an explicit confirmation; the trash is always the
  first stop.

## Limitations of 1.1 (beta)

- True Persian OCR (Tesseract) and speech transcription are not included; the
  current OCR uses the local vision model and works best on short text.
- R8 is off for reliable sideload builds on low-memory machines.

## License / مجوز

Apache License 2.0 — see [LICENSE](LICENSE).

Copyright 2026 Hajsharifi.