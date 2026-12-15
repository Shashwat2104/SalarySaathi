package com.example.ui.components

import java.math.BigDecimal
import java.math.RoundingMode

/** A count without needless decimals: 26.0 -> "26", 1.5 -> "1.5", 1.25 -> "1.25". */
fun plainNumber(value: Double): String =
  BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

/** "1 payable day", "1.5 payable days", "26 payable days". Only exactly 1 is singular. */
fun countLabel(value: Double, singular: String, plural: String = singular + "s"): String =
  "${plainNumber(value)} ${if (value == 1.0) singular else plural}"
