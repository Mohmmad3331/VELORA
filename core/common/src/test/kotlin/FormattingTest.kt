import com.velora.musicplayer.core.common.GreetingPeriod
import com.velora.musicplayer.core.common.escapeLike
import com.velora.musicplayer.core.common.formatDuration
import com.velora.musicplayer.core.common.greetingPeriod
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattingTest {
    @Test fun durationUnderHour() = assertEquals("4:03", formatDuration(243_000, Locale.US))
    @Test fun durationOverHour() = assertEquals("1:02:05", formatDuration(3_725_000, Locale.US))
    @Test fun negativeDurationClamps() = assertEquals("0:00", formatDuration(-5, Locale.US))
    @Test fun greeting() {
        assertEquals(GreetingPeriod.Morning, greetingPeriod(8))
        assertEquals(GreetingPeriod.Evening, greetingPeriod(19))
        assertEquals(GreetingPeriod.Night, greetingPeriod(2))
    }
    @Test fun likeEscaping() = assertEquals("50\\% a\\_b", escapeLike("50% a_b"))
}
