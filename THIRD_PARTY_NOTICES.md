# Third-party libraries
All licensed under Apache License 2.0: AndroidX (Compose, Material3, Navigation, Lifecycle, Room, DataStore, AppCompat, Core, Activity), AndroidX Media3, Kotlin stdlib, kotlinx.coroutines.

# TinyASR (speech recognition) — GPL-3.0-or-later
Lyrics generation can use **tinyasr** by Telegram (https://github.com/dkaraush/tinyasr) and its models
(https://huggingface.co/TelegramMessenger/TinyASR). The library and models are licensed under the
GNU General Public License v3.0 or later, with an additional permission for distribution through app stores
(LICENSE-EXCEPTION.md upstream). Because VELORA links tinyasr, VELORA as a whole is distributed under the
GPL-3.0-or-later (see `LICENSE`); the complete source is this repository. The voice detector it uses
(Silero VAD) is MIT licensed. The models were trained on YODAS v3 (CC BY 3.0).
The library is built from a pinned upstream commit by `.github/workflows/android.yml`; the model files are
downloaded by the user inside the app and are not part of the APK.

# Other
whisper.cpp (MIT) for the optional Whisper engine.
