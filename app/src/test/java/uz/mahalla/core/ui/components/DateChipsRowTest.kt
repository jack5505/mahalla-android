package uz.mahalla.core.ui.components

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.mahalla.R
import uz.mahalla.core.format.DateTimeFormatters
import uz.mahalla.core.ui.text.shortLabelRes
import uz.mahalla.ui.theme.MahallaTheme
import java.time.LocalDate

/**
 * Кит для ряда чипов дат (issue #451), заменивший четыре приватные копии в
 * экранах записи на время, к врачу, в кино и к мастеру.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w393dp-h852dp-mdpi")
class DateChipsRowTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val dates = listOf(
        LocalDate.of(2026, 9, 7),
        LocalDate.of(2026, 9, 8),
        LocalDate.of(2026, 9, 9),
        LocalDate.of(2026, 9, 10),
    )

    @Test
    fun `Today, Tomorrow and the short-weekday chip each report their own date`() {
        assertEquals(listOf(dates[0], dates[1], dates[2]), clickTodayTomorrowAndThirdDay())
    }

    @Test
    @Config(qualifiers = "ru-w393dp-h852dp-mdpi")
    fun `the same three labels, in the same order, hold in russian`() {
        assertEquals(listOf(dates[0], dates[1], dates[2]), clickTodayTomorrowAndThirdDay())
    }

    /**
     * Кликает по чипам «Сегодня», «Завтра» и третьему (короткий день недели +
     * dd.MM) в порядке макета, а не находит их по дате. Так тест ловит и
     * перепутанные местами подписи «Сегодня»/«Завтра» (issue #451): они
     * остались бы в дереве composable при перестановке веток, но клик по
     * найденной по тексту подписи отдал бы не ту дату.
     */
    private fun clickTodayTomorrowAndThirdDay(): List<LocalDate> {
        val reported = mutableListOf<LocalDate>()
        compose.setContent {
            MahallaTheme {
                DateChipsRow(dates = dates, selected = null, onSelect = { reported += it })
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText(todayLabel()).performClick()
        compose.onNodeWithText(tomorrowLabel()).performClick()
        compose.onNodeWithText(thirdDayLabel()).performClick()

        return reported
    }

    @Test
    fun `selecting a date highlights its own chip, not a neighbour`() {
        compose.setContent {
            MahallaTheme {
                DateChipsRow(dates = dates, selected = dates[2], onSelect = {})
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText(thirdDayLabel()).assertIsSelected()
        compose.onNodeWithText(todayLabel()).assertIsNotSelected()
        compose.onNodeWithText(tomorrowLabel()).assertIsNotSelected()
    }

    private fun todayLabel() = compose.activity.getString(R.string.booking_date_today)
    private fun tomorrowLabel() = compose.activity.getString(R.string.booking_date_tomorrow)

    private fun thirdDayLabel(): String {
        val date = dates[2]
        val weekday = compose.activity.getString(date.dayOfWeek.shortLabelRes())
        return compose.activity.getString(
            R.string.booking_date_weekday,
            weekday,
            DateTimeFormatters.dayMonth(date),
        )
    }
}
