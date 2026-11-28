package de.tiktak.cookbook.ui.common

import androidx.annotation.StringRes
import de.tiktak.cookbook.R
import de.tiktak.cookbook.data.api.IngredientDto
import de.tiktak.cookbook.data.api.MealSlot
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Locale-aware formatting of values shown in the UI. */
object Formatting {

    private const val MAX_QUANTITY_DECIMALS = 2

    fun quantity(value: Double, locale: Locale): String =
        NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = MAX_QUANTITY_DECIMALS }.format(value)

    /** Shown (possibly scaled) amount, unit and name, e.g. "0,5 TL Kurkuma". The note is shown separately. */
    fun ingredient(ingredient: IngredientDto, locale: Locale): String =
        listOfNotNull(ingredient.shownQuantity?.let { quantity(it, locale) }, ingredient.unit, ingredient.name)
            .joinToString(" ")

    fun day(isoDate: String, locale: Locale): String {
        val date = LocalDate.parse(isoDate)
        val weekday = DateTimeFormatter.ofPattern("EEEE", locale).format(date)
        val dateText = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(date)
        return "$weekday, $dateText"
    }

    fun timestamp(isoInstant: String, locale: Locale): String =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
            .withLocale(locale)
            .withZone(ZoneId.systemDefault())
            .format(Instant.parse(isoInstant))

    @StringRes
    fun slotName(slot: MealSlot): Int = when (slot) {
        MealSlot.BREAKFAST -> R.string.slot_breakfast
        MealSlot.LUNCH -> R.string.slot_lunch
        MealSlot.SNACK -> R.string.slot_snack
        MealSlot.DINNER -> R.string.slot_dinner
    }
}
