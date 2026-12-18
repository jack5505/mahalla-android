package uz.mahalla.core.ui.text

import androidx.annotation.StringRes
import uz.mahalla.R
import java.time.DayOfWeek

/**
 * Полное название дня недели из ресурсов, а не из `DayOfWeek.getDisplayName`:
 * там имя зависит от локали устройства, а язык приложение выбирает своё, и
 * узбекский интерфейс на русском телефоне показывал бы русские дни.
 *
 * Один список на все экраны (часы работы места, мета шапки главной).
 */
@StringRes
fun DayOfWeek.fullLabelRes(): Int = when (this) {
    DayOfWeek.MONDAY -> R.string.day_monday
    DayOfWeek.TUESDAY -> R.string.day_tuesday
    DayOfWeek.WEDNESDAY -> R.string.day_wednesday
    DayOfWeek.THURSDAY -> R.string.day_thursday
    DayOfWeek.FRIDAY -> R.string.day_friday
    DayOfWeek.SATURDAY -> R.string.day_saturday
    DayOfWeek.SUNDAY -> R.string.day_sunday
}

/**
 * Короткое название дня недели («чт») — для ряда чипов дат (issue #451).
 * Та же причина, что у [fullLabelRes]: имя из ресурсов приложения, а не из
 * локали устройства.
 */
@StringRes
fun DayOfWeek.shortLabelRes(): Int = when (this) {
    DayOfWeek.MONDAY -> R.string.weekday_short_mon
    DayOfWeek.TUESDAY -> R.string.weekday_short_tue
    DayOfWeek.WEDNESDAY -> R.string.weekday_short_wed
    DayOfWeek.THURSDAY -> R.string.weekday_short_thu
    DayOfWeek.FRIDAY -> R.string.weekday_short_fri
    DayOfWeek.SATURDAY -> R.string.weekday_short_sat
    DayOfWeek.SUNDAY -> R.string.weekday_short_sun
}
