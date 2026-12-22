package com.example.focushydrate.ui.screens

import androidx.compose.runtime.compositionLocalOf
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

enum class VolumeUnit(val label: String, private val ml: Double, private val decimals: Int) {
    ML("ml", 1.0, 0), L("L", 1000.0, 3), US_OZ("fl oz", 29.5735295625, 2);

    fun number(amount: Number, locale: Locale = Locale.getDefault()): String =
        NumberFormat.getNumberInstance(locale).apply {
            isGroupingUsed = false
            maximumFractionDigits = decimals
        }.format(amount.toDouble() / ml)

    fun format(amount: Number) = number(amount) + " " + label

    fun parse(input: String): Int? {
        val value = input.replace(',', '.').toDoubleOrNull() ?: return null
        if (!value.isFinite()) return null
        return (value * ml).roundToInt().takeIf { it in 1..5000 }
    }
}

internal val LocalVolume = compositionLocalOf { VolumeUnit.ML }
