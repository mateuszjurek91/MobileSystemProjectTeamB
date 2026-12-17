package com.example.focushydrate.data

import java.util.Locale

private val spaces = Regex("""[\p{Zs}\t]+""")
private val streetPattern = Regex("""[\p{L}0-9][\p{L}0-9 .’'\-]*""")
private val cityPattern = Regex("""\p{L}+(?:(?:\. ?|[-’' ])\p{L}+)*""")
private val numberPattern = Regex("""[1-9][0-9]*[A-Z]?(?:[/-][1-9][0-9]*[A-Z]?)?""")

private fun normalize(value: String) = value.trim().replace(spaces, " ")

// 80 + 16 + 60 + three separators fits the existing 160-character address field.
class SpotAddress(streetInput: String, numberInput: String, cityInput: String) {
    val street = normalize(streetInput)
    val number = numberInput.trim().uppercase(Locale.ROOT)
    val city = normalize(cityInput)
    val streetValid = street.length in 2..80 && street.any { it.isLetter() } &&
        streetPattern.matches(street) && street.last() !in "-'’"
    val numberValid = number.length in 1..16 && numberPattern.matches(number)
    val cityValid = city.length in 2..60 && cityPattern.matches(city)
    val formatted: String? = if (streetValid && numberValid && cityValid) {
        "$street $number, $city"
    } else null
}
