# Release process / فرآیند انتشار

هدف: **هر بار، تازه‌ترین نسخه همان چیزی باشد که به‌عنوان «Latest» دیده می‌شود.**

## قاعدهٔ طلایی

هر ریلیز تازه را **بدون** `--prerelease` منتشر کن. GitHub فقط جدیدترین
non-prerelease را «Latest release» می‌کند؛ اگر یک ریلیز قدیمی non-prerelease
باقی بماند، لینک «Latest» به همان قدیمی می‌رود و کاربر APK قدیمی می‌گیرد.

## مراحل

```bash
cd /root/jaroo

# ۱) versionCode را یکی زیاد کن و کامیت کن
sed -i 's/versionCode = N/versionCode = N+1/' app/build.gradle.kts
git add -A && git commit -q -m "chore(release): jaroo 1.1.0-beta.N"

# ۲) بیلد امضاشده
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
export SSL_CERT_FILE=/etc/ssl/certs/ca-certificates.crt
export KEYSTORE_PASSWORD=... KEY_PASSWORD=...
./gradlew assembleRelease --no-daemon --max-workers=1 --console=plain

# ۳) تأیید APK
sha256sum app/build/outputs/apk/release/app-release.apk
aapt2 dump badging app/build/outputs/apk/release/app-release.apk | head -1   # versionCode باید TAZE باشد
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk | head -2

# ۴) publish بدون --prerelease تا «latest» همین شود
git push -q origin master
gh release create v1.1.0-beta.N --title "جارو ۱.۱ — پیش‌نمایش (بتا N)" \
  --notes-file docs/releases/v1.1.0-beta.30.md \
  app/build/outputs/apk/release/app-release.apk

# ۵) تأیید نهایی که latest همان نسخهٔ تازه است
gh api repos/Hajsharifi/jaroo/releases/latest --jq '.tag_name + " " + .name'
```

## کلید امضا — تعویض در بتا ۴۰

کلید قبلی (fingerprint `bd1d6913…`) در پاک‌سازی ناخواستهٔ محیط از بین رفت.
از **بتا ۴۰** به بعد امضا با کلید تازه انجام می‌شود:

```
SHA-256: 1D236290E061DDEB1633B927F97A85EF148D17A89FE1989EE92019B61CF8B4FE
DN:      CN=Jaroo, OU=Personal, O=Jaroo, L=Tehran, ST=Tehran, C=IR
```

کاربران باید نسخهٔ قبلی را **حذف و دوباره نصب** کنند؛ اندروید امضای متفاوت را
قبول نمی‌کند. بتا ۱ تا ۳۹ با کلید قدیمی امضا شده‌اند.

**کلید جدید باید فوراً بکاپ گرفته شود** (`keystore/release.keystore` در `.gitignore` است).

## یادداشت‌ها

- هرگز `--prerelease` استفاده نکن؛ «beta» بودن فقط در نام و تگ می‌ماند.
- پس از انتشار، `gh api .../releases/latest` باید تگ تازه را برگرداند.
- اگر ریلیز قدیمی non-prerelease پیدا شد (مثل v1.0.0 اولیه)، با
  `gh api -X PATCH repos/Hajsharifi/jaroo/releases/<id> -F prerelease=true`
  از حالت latest خارجش کن.
- اپ همیشه `versionCode` یکتای صعودی دارد؛ APK را قبل از انتشار بررسی کن.