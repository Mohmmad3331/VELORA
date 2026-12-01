# VELORA — Feel Every Frequency.

موزیک‌پلیر اندرویدی (Kotlin + Jetpack Compose، minSdk 29، `com.velora.musicplayer`).

> **وضعیت صادقانه:** این کد در محیط توسعه **build نشده** (SDK اندروید و Maven در دسترس نبود). اولین build واقعی را GitHub Actions انجام می‌دهد؛ اگر خطای کامپایل داد، لاگ را بفرست تا رفع شود. هیچ APK ای هنوز ساخته یا تست نشده است.

## چه چیزی کار می‌کند (پیاده‌سازی‌شده در کد)
- اسکن واقعی کتابخانه از MediaStore → Room (اسکن خودکار با تغییر رسانه + دستی + لغو)
- پخش پس‌زمینه با Media3 / MediaSession، اعلان و کنترل قفل‌صفحه/هدست، Audio Focus، قطع هدفون
- Home، Library (آهنگ/آلبوم/هنرمند/پوشه)، Search محلی با تاریخچه، Playlist (ساخت/تغییر نام/حذف/افزودن/حذف آهنگ)، Favorites
- Now Playing: seek، shuffle، repeat، صف پخش (پرش/حذف/خالی‌کردن)، Sleep Timer (با fade)، علاقه‌مندی
- آمار شنیدن محلی (اخیراً/پرپخش) با کلید خاموش‌کردن و پاک‌کردن
- بازیابی صف و موقعیت بعد از بسته‌شدن برنامه
- فارسی/انگلیسی با RTL/LTR واقعی، تم تیره/روشن
- مجوز فقط با کلیک کاربر؛ رد مجوز برنامه را از کار نمی‌اندازد

## هنوز ساخته نشده (در UI با برچسب «به‌زودی» غیرفعال است یا اصلاً نیست)
Lyrics، Audio Studio/EQ، AI، Music DNA، Backup، Widgets، Smart Playlist، drag & drop پلی‌لیست،
انتخاب پوشه با SAF، ویرایش متادیتا، Onboarding چندمرحله‌ای، جست‌وجوی آنلاین (منبع هنوز تعیین نشده).

## ساختار ماژول‌ها
`app` · `core:{common, designsystem, database, datastore, media, data, playback, ui}` · `feature:{home, library, search, playlists, nowplaying, settings}`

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
