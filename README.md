# VELORA — Feel Every Frequency.

موزیک‌پلیر اندرویدی (Kotlin + Jetpack Compose، minSdk 29، `com.velora.musicplayer`).

> **وضعیت صادقانه:** این کد در محیط توسعه **build نشده** (SDK اندروید و Maven در دسترس نبود). اولین build واقعی را GitHub Actions انجام می‌دهد؛ اگر خطای کامپایل داد، لاگ را بفرست تا رفع شود. هیچ APK ای هنوز ساخته یا تست نشده است.

## چه چیزی پیاده‌سازی شده (در کد)
- اسکن واقعی MediaStore → Room (خودکار با تغییر رسانه + دستی + لغو) و پوشه‌های مستثنی‌شده
- پخش پس‌زمینه Media3/MediaSession، اعلان، Audio Focus، قطع هدفون، بازیابی صف و موقعیت
- Home، Library (آهنگ/آلبوم/هنرمند/پوشه)، Search محلی با تاریخچه، Playlist، Favorites
- Now Playing: seek، shuffle، repeat، صف (پرش/حذف/جابه‌جایی بالا-پایین/خالی‌کردن)، Sleep Timer با fade
- Lyrics محلی: وارد کردن .lrc/.txt یا چسباندن، هایلایت همگام، پرش با لمس، تنظیم آفست
- Audio Studio: EQ، Bass Boost، Virtualizer روی `android.media.audiofx` (تعداد باند را خود دستگاه تعیین می‌کند)
- Smart Playlist با قوانین (هنرمند، آلبوم، علاقه‌مندی، تعداد پخش، تازگی، طول، سقف تعداد)
- Music DNA و پیشنهاد «برای تو» فقط از آمار شنیدن روی همین دستگاه
- Backup/Restore (فایل JSON نسخه‌دار، پیش‌نمایش و ادغام‌کننده، بدون حذف داده)
- Onboarding قابل‌رد، نمایش خروجی صدا، ویجت ساده (قبلی/پخش/بعدی)
- فارسی/انگلیسی با RTL/LTR واقعی، تم تیره/روشن

## ساخته نشده (عمداً)
AI (تولید/ترجمه متن آهنگ)، جست‌وجو و دانلود آنلاین متن (سرویس/مجوز نیاز به تصمیم مالک دارد)،
EQ پارامتریک و ۱۰ باند ثابت (API پلتفرم پشتیبانی نمی‌کند)، ویرایش تگ‌ها، drag & drop، رنگ پویا از کاور.

## ساختار ماژول‌ها
`app` · `core:{common, designsystem, database, datastore, media, data, playback, ui}` · `feature:{home, library, search, playlists, nowplaying, settings, onboarding, lyrics, audiostudio, musicdna}`

DI دستی (`AppContainer`) به‌جای Hilt: گراف کوچک است و ریسک build را کم می‌کند؛ بعداً قابل جایگزینی است.

## Build
نیازمندی: JDK 17، Android SDK 35، Gradle 8.9+.
```
gradle :app:assembleDebug      # یا ./gradlew بعد از تولید wrapper با: gradle wrapper
gradle testDebugUnitTest
```
GitHub Actions (`.github/workflows/android.yml`) APK دیباگ را به‌عنوان artifact می‌سازد.

## تست
فقط unit test منطق خالص (`core:common`) نوشته شده؛ تست پخش روی دستگاه، فرمت‌ها، Audio Focus و UI هنوز انجام نشده.

## لایسنس
VELORA زیر **GPL-3.0-or-later** منتشر می‌شود (فایل `LICENSE`) چون موتور تبدیل گفتار به متن TinyASR تلگرام (GPL-3.0) را به خود لینک می‌کند. جزئیات در `THIRD_PARTY_NOTICES.md`.
