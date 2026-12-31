package com.velora.musicplayer.core.common

import android.graphics.Bitmap

/** Value MediaStore uses for missing artist/album tags. UI maps it to a localized label. */
const val UNKNOWN = "<unknown>"

data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val folder: String,
    val dateAddedSec: Long,
    val mimeType: String,
    val displayName: String,
    val trackNumber: Int,
)

data class AlbumSummary(
    val albumId: Long,
    val name: String,
    val artist: String,
    val trackCount: Int,
    val artTrackId: Long,
)

data class ArtistSummary(
    val name: String,
    val trackCount: Int,
    val albumCount: Int,
    val artTrackId: Long,
)

data class FolderSummary(
    val path: String,
    val trackCount: Int,
    val artTrackId: Long,
)

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val trackCount: Int,
    val totalDurationMs: Long,
    val artTrackId: Long?,
)

enum class SongSort { Title, Artist, DateAdded, Album, Duration }

enum class ThemeMode(val key: String) {
    Dark("dark"), Light("light"), System("system");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: Dark
    }
}

/**
 * Accent colour themes. Colours are stored as ARGB longs so :core:common stays free of Compose.
 * [primary] = accent on dark, [lightPrimary] = accent on light, [bloom]/[violet]/[glow] = aurora lights.
 */
data class AccentTheme(
    val key: String,
    val primary: Long,
    val lightPrimary: Long,
    val secondary: Long,
    val bloom: Long,
    val violet: Long,
    val glow: Long,
) {
    val isCustom: Boolean get() = key.startsWith("custom:")

    companion object {
        // Default: gold accent over a mix of blues (no purple).
        val Gold = AccentTheme("gold", 0xFFE8C468, 0xFF8A6A1F, 0xFF8FB8FF, 0xFF2563EB, 0xFF0E3A8C, 0xFFD9A441)
        val Rose = AccentTheme("rose", 0xFFF48FB1, 0xFFB0345F, 0xFFFFB4D1, 0xFFC2185B, 0xFF6A1040, 0xFFFF7EB6)
        val Ocean = AccentTheme("ocean", 0xFF64B5F6, 0xFF1F5FA8, 0xFF80DEEA, 0xFF1E66D0, 0xFF0B2E6B, 0xFF22A6C9)
        val Emerald = AccentTheme("emerald", 0xFF5FD6A0, 0xFF1D7A52, 0xFFA5E8C8, 0xFF0E9F6E, 0xFF064E3B, 0xFF34D399)
        val Crimson = AccentTheme("crimson", 0xFFFF7A7A, 0xFFB3261E, 0xFFFFB4A8, 0xFFD32F2F, 0xFF7F1D1D, 0xFFF97316)
        val Violet = AccentTheme("violet", 0xFFC4A7FF, 0xFF6B3FD1, 0xFFF0A8FF, 0xFF8B5CF6, 0xFF4C1D95, 0xFFE879F9)
        val Teal = AccentTheme("teal", 0xFF4DD0C8, 0xFF0F766E, 0xFF9BE7E0, 0xFF0D9488, 0xFF134E4A, 0xFF2DD4BF)
        val Sunset = AccentTheme("sunset", 0xFFFFA45C, 0xFFB45309, 0xFFFFC9A0, 0xFFEA580C, 0xFF7C2D12, 0xFFFB923C)
        val Fuchsia = AccentTheme("fuchsia", 0xFFE88CF0, 0xFF9D2BAA, 0xFFF5B8FA, 0xFFC026D3, 0xFF701A75, 0xFFF472B6)
        val Mint = AccentTheme("mint", 0xFF9BE8B8, 0xFF2F7D4F, 0xFFC8F2D8, 0xFF16A34A, 0xFF14532D, 0xFF86EFAC)
        val Indigo = AccentTheme("indigo", 0xFF8FA3FF, 0xFF3F4FB5, 0xFFB8C4FF, 0xFF4F46E5, 0xFF1E1B6B, 0xFF818CF8)
        val Silver = AccentTheme("silver", 0xFFCBD5E1, 0xFF475569, 0xFFE2E8F0, 0xFF64748B, 0xFF1E293B, 0xFF94A3B8)

        val entries: List<AccentTheme> = listOf(Gold, Rose, Ocean, Emerald, Crimson, Violet, Teal, Sunset, Fuchsia, Mint, Indigo, Silver)

        fun fromKey(key: String?): AccentTheme {
            if (key != null && key.startsWith("custom:")) {
                key.removePrefix("custom:").toLongOrNull(16)?.let { return custom(it) }
            }
            return entries.firstOrNull { it.key == key } ?: Gold
        }

        /** Builds a full accent (dark/light variants + aurora lights) from one picked colour (0xAARRGGBB). */
        fun custom(argb: Long): AccentTheme {
            val r = ((argb shr 16) and 0xFF) / 255f
            val g = ((argb shr 8) and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f
            val mx = maxOf(r, g, b)
            val mn = minOf(r, g, b)
            val d = mx - mn
            var h = when {
                d == 0f -> 0f
                mx == r -> 60f * (((g - b) / d) % 6f)
                mx == g -> 60f * ((b - r) / d + 2f)
                else -> 60f * ((r - g) / d + 4f)
            }
            if (h < 0f) h += 360f
            val s = if (mx == 0f) 0f else d / mx
            fun hsv(hh: Float, ss: Float, vv: Float): Long {
                val hn = ((hh % 360f) + 360f) % 360f
                val c = vv * ss
                val x = c * (1f - kotlin.math.abs((hn / 60f) % 2f - 1f))
                val m = vv - c
                val (rr, gg, bb) = when ((hn / 60f).toInt()) {
                    0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x)
                    3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x)
                }
                fun ch(v: Float) = ((v + m) * 255f + 0.5f).toInt().coerceIn(0, 255).toLong()
                return 0xFF000000L or (ch(rr) shl 16) or (ch(gg) shl 8) or ch(bb)
            }
            val key = "custom:" + (argb and 0xFFFFFFL or 0xFF000000L).toString(16).uppercase()
            return AccentTheme(
                key = key,
                primary = hsv(h, s, maxOf(mx, 0.78f)),
                lightPrimary = hsv(h, minOf(1f, s + 0.1f), minOf(mx, 0.55f)),
                secondary = hsv(h + 30f, s * 0.5f, 1f),
                bloom = hsv(h, maxOf(s, 0.65f), 0.85f),
                violet = hsv(h - 15f, maxOf(s, 0.6f), 0.35f),
                glow = hsv(h + 15f, maxOf(s, 0.6f), 1f),
            )
        }
    }
}

/** Identifiers of the track collections that can be opened as a list. */
object CollectionKind {
    const val FAVORITES = "favorites"
    const val RECENTLY_PLAYED = "recent"
    const val MOST_PLAYED = "most"
    const val RECENTLY_ADDED = "added"
    const val ALBUM = "album"
    const val ARTIST = "artist"
    const val FOLDER = "folder"
}

sealed interface ScanState {
    data object Idle : ScanState
    data object Scanning : ScanState
    data class Done(val count: Int) : ScanState
    data object PermissionDenied : ScanState
    data class Failed(val message: String?) : ScanState
}

/** Loads album art for a track. Implemented in :core:media, consumed by the design system. */
interface ArtworkSource {
    suspend fun load(trackId: Long, sizePx: Int): Bitmap?
}

/** Whole-app visual language (Settings > Appearance). Accent colours apply on top of every style. */
enum class UiStyle(
    val key: String,
    val en: String = "",
    val fa: String = "",
    val descEn: String = "",
    val descFa: String = "",
) {
    Glass("glass"), Liquid("liquid"), Pixel("pixel"), Neon("neon"), Classic("classic1900"), Art("art"),
    PixelArt("pixelart", "Pixel Art", "پیکسل‌آرت", "Chunky 8-bit sprites, big colour blocks and a drifting checker sky.", "اسپرایت‌های ۸ بیتی، بلوک‌های رنگی درشت و آسمان شطرنجی متحرک."),
    Cyberpunk("cyberpunk", "Cyberpunk", "سایبرپانک", "Cut-corner panels, scanlines and glitching neon bars.", "پنل‌های گوشه‌بریده، خطوط اسکن و نوارهای نئونی گلیچ."),
    MinimalLuxury("minimalluxury", "Minimal Luxury", "لوکس مینیمال", "Near-black, hairline gold rules and a lot of quiet space.", "مشکی عمیق، خطوط نازک و فضای خالی آرام."),
    Glassmorphism("glassmorphism", "Glassmorphism", "گلس‌مورفیسم", "Big frosted cards floating over vivid colour orbs.", "کارت‌های بزرگ یخ‌زده روی گوی‌های رنگی زنده."),
    Synthwave("synthwave", "Synthwave", "سینت‌ویو", "Striped retro sun, magenta haze and a rolling grid.", "خورشید راه‌راه رترو، مه سرخابی و شبکه‌ی متحرک."),
    Neumorphism("neumorphism", "Neumorphism", "نئومورفیسم", "Soft extruded shapes on a single matte surface.", "فرم‌های نرم برجسته روی یک سطح مات."),
    Editorial("editorial", "Editorial", "ادیتوریال", "Magazine layout: serif italics, column rules, sharp corners.", "چیدمان مجله: سریف ایتالیک، خطوط ستون و گوشه‌های تیز."),
    Holographic("holographic", "Holographic", "هولوگرافیک", "Iridescent foil that shifts colour as it moves.", "فویل رنگین‌کمانی که با حرکت رنگ عوض می‌کند."),
    RetroAnalog("retroanalog", "Retro Analog", "رترو آنالوگ", "Warm film grain, tape-deck bevels and faded colour bars.", "دانه‌ی فیلم گرم، لبه‌های ضبط‌صوت و نوارهای رنگی رنگ‌پریده."),
    Fluid("fluid", "Fluid Design", "طراحی سیال", "Blobby asymmetric shapes riding slow liquid waves.", "شکل‌های نامتقارن و نرم روی موج‌های آرام."),
    PixelModern("pixelmodern", "Pixel + Modern", "پیکسل + مدرن", "Fine pixel corners with a modern frosted body.", "گوشه‌های پیکسلی ظریف با بدنه‌ی یخ‌زده‌ی مدرن."),
    LuxuryGlass("luxuryglass", "Luxury + Glass", "لوکس + شیشه", "Smoked glass with thin gold edges.", "شیشه‌ی دودی با لبه‌های طلایی نازک."),
    CyberFluid("cyberfluid", "Cyberpunk + Fluid", "سایبرپانک + سیال", "Neon-rimmed liquid cards over glowing waves.", "کارت‌های سیال با لبه‌ی نئونی روی موج‌های درخشان."),
    Brutalism("brutalism", "Brutalism", "بروتالیسم", "Raw boxes, thick black borders and hard offset shadows.", "جعبه‌های خام، قاب‌های ضخیم مشکی و سایه‌های سخت."),
    Y2K("y2k", "Y2K", "وای‌تو‌کی", "Chrome bubbles, glossy pills and pastel sparkle.", "حباب‌های کروم، قرص‌های براق و جرقه‌های پاستلی."),
    CityPop("citypop", "Japanese City Pop", "سیتی‌پاپ ژاپنی", "Pink dusk, skyline silhouettes and 80s Tokyo neon.", "غروب صورتی، سیلوئت شهر و نئون توکیوی دهه‌ی ۸۰."),
    Industrial("industrial", "Industrial", "صنعتی", "Steel plate, rivets and hazard-stripe accents.", "ورق فولاد، پرچ و نوارهای هشدار."),
    Swiss("swiss", "Swiss Design", "طراحی سوئیسی", "Strict grid, bold sans type and one sharp colour.", "شبکه‌ی دقیق، فونت درشت بدون سریف و یک رنگ تند."),
    Gothic("gothic", "Gothic", "گوتیک", "Pointed arches, candle-dark surfaces and ornate frames.", "طاق‌های تیز، سطوح تیره و قاب‌های پرنقش."),
    LiquidChrome("liquidchrome", "Liquid Chrome", "کروم مایع", "Mirror-metal panels with sliding highlights.", "پنل‌های فلزی آینه‌ای با بازتاب متحرک."),
    Cosmic("cosmic", "Cosmic", "کیهانی", "Twinkling stars and nebula clouds behind glass.", "ستاره‌های چشمک‌زن و ابرهای سحابی پشت شیشه."),
    Blueprint("blueprint", "Blueprint", "نقشه‌ی فنی", "White technical lines on blueprint blue graph paper.", "خطوط فنی سفید روی کاغذ شطرنجی آبی."),
    Voxel("voxel", "Voxel", "وکسل", "Isometric cube field and chunky bevelled blocks.", "میدان مکعب‌های ایزومتریک و بلوک‌های برجسته."),
    Skeuomorphic("skeuomorphic", "Skeuomorphic", "اسکیومورفیک", "Leather, brushed metal and real-object depth.", "چرم، فلز مات و عمق شبیه اشیای واقعی."),
    Memphis("memphis", "Memphis", "ممفیس", "Confetti shapes, loud colour and thick outlines.", "شکل‌های کنفتی، رنگ‌های پرسروصدا و خطوط ضخیم."),
    ArtDeco("artdeco", "Art Deco", "آرت دکو", "Gold sunburst fans, stepped corners and symmetry.", "بادبزن‌های طلایی، گوشه‌های پله‌ای و تقارن."),
    Terminal("terminal", "Terminal", "ترمینال", "Phosphor green text on black with a blinking cursor.", "متن سبز فسفری روی مشکی با مکان‌نمای چشمک‌زن."),
    Biomorphic("biomorphic", "Biomorphic", "بایومورفیک", "Organic cells, soft membranes and living curves.", "سلول‌های ارگانیک، غشاهای نرم و منحنی‌های زنده.");

    companion object {
        /** The styles offered in Settings. Any other saved style (from older versions) falls back to [Glassmorphism]. */
        val selectable: List<UiStyle> = listOf(Glassmorphism, Pixel)

        fun fromKey(key: String?): UiStyle = selectable.firstOrNull { it.key == key } ?: Glassmorphism
    }
}
