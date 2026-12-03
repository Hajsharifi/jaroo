# ارتقای AGP/Gradle/Kotlin — راهنمای آماده (نیازمند شبکه)

این ارتقا در محیط فعلی **قابل اجرا نیست**، چون:

- AGP 8.12.1 و 8.13.2 در کش موجودند، ولی **Gradle 8.13** (حداقل نسخهٔ لازم برای
  AGP 8.12) در `~/.gradle/wrapper/dists` نیست.
- همهٔ میزبان‌های دانلود Gradle از این محیط کد 000 برمی‌گردانند (شبکه بسته است).
- KSP برای Kotlin 2.1/2.2 هم در کش نیست؛ فقط `2.0.0-1.0.24` موجود است.

بنابراین تغییر build بدون داشتن Gradle 8.13 باعث شکستن بیلد می‌شود. مراحل دقیق
برای زمانی که شبکه/فایل Gradle در دسترس بود:

## گام ۱ — Gradle 8.13

`gradle/wrapper/gradle-wrapper.properties`:

```properties
distributionUrl=https\://services.gradle.org/distributions/gradle-8.13-bin.zip
```

یا فایل `gradle-8.13-bin.zip` را دانلود و به‌صورت محلی بده:

```properties
distributionUrl=file\:///path/to/gradle-8.13-bin.zip
```

## گام ۲ — AGP

`build.gradle.kts` (ریشه):

```kotlin
classpath("com.android.tools.build:gradle:8.12.1")
```

سپس از `gradle.properties` حذف کن:

```properties
android.suppressUnsupportedCompileSdk=36
```

AGP 8.12 خودش compileSdk 36 را پشتیبانی می‌کند.

## گام ۳ — Kotlin/KSP (اختیاری، بعد از سبز شدن گام ۲)

`app/build.gradle.kts`:

```kotlin
id("org.jetbrains.kotlin.android") version "2.2.0"
id("org.jetbrains.kotlin.plugin.compose") version "2.2.0"
id("org.jetbrains.kotlin.plugin.serialization") version "2.2.0"
id("com.google.devtools.ksp") version "2.2.0-2.0.2"
```

سپس این‌ها را یکی‌یکی حذف/تست کن:

- `-Xskip-metadata-version-check` (اگر litertlm با Kotlin 2.2 سازگار شد)
- `force` روی coroutines/stdlib (اگر Room/KSP جدید بدون آن کار کرد)
- `kotlin.compiler.execution.strategy=in-process` (روی ماشین با RAM بیشتر)

## گام ۴ — تأیید

```bash
./gradlew testDebugUnitTest --no-daemon --console=plain
./gradlew assembleRelease --no-daemon --console=plain
```

اگر هر گام شکست خورد، همان را برگردان؛ ارتقای AGP و Kotlin را با هم انجام نده.

## چرا الان انجام نشد

بدون Gradle 8.13، AGP 8.12 در همان مرحلهٔ پیکربندی با
«Minimum supported Gradle version is 8.13» شکست می‌خورد. تغییر build بدون
امکان تست، بیلد فعلی را خراب می‌کرد؛ بنابراین `master` روی AGP 8.5.2/Gradle 8.7
پایدار نگه داشته شد.
