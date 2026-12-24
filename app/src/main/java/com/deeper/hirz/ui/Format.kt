package com.deeper.hirz.ui

import java.text.NumberFormat
import java.util.Locale

/**
 * Counts follow the device locale, so Arabic gets Arabic-Indic digits and
 * English gets Western ones, without hardcoding either.
 */
fun formatCount(value: Int): String =
    NumberFormat.getIntegerInstance(Locale.getDefault()).format(value.toLong())
