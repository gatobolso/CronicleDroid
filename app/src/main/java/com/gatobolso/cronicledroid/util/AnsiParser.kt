package com.gatobolso.cronicledroid.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

object AnsiParser {
    private val ansiRegex = Regex("\u001B\\[([0-9;]*)m")

    fun parse(text: String, defaultColor: Color): AnnotatedString {
        return buildAnnotatedString {
            var currentColor = defaultColor
            var isBold = false
            var lastIdx = 0

            for (match in ansiRegex.findAll(text)) {
                if (match.range.first > lastIdx) {
                    val segment = text.substring(lastIdx, match.range.first)
                    pushStyle(
                        SpanStyle(
                            color = currentColor,
                            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal
                        )
                    )
                    append(segment)
                    pop()
                }
                val codes = match.groupValues[1].split(";").mapNotNull { it.toIntOrNull() }
                if (codes.isEmpty() || codes.contains(0)) {
                    currentColor = defaultColor
                    isBold = false
                }
                for (code in codes) {
                    when (code) {
                        1 -> isBold = true
                        22 -> isBold = false
                        30 -> currentColor = Color(0xFF4A5568)
                        31 -> currentColor = Color(0xFFEF4444)
                        32 -> currentColor = Color(0xFF22C55E)
                        33 -> currentColor = Color(0xFFEAB308)
                        34 -> currentColor = Color(0xFF3B82F6)
                        35 -> currentColor = Color(0xFFA855F7)
                        36 -> currentColor = Color(0xFF06B6D4)
                        37 -> currentColor = Color(0xFFE2E8F0)
                        39 -> currentColor = defaultColor
                        90 -> currentColor = Color(0xFF94A3B8)
                        91 -> currentColor = Color(0xFFF87171)
                        92 -> currentColor = Color(0xFF4ADE80)
                        93 -> currentColor = Color(0xFFFACC15)
                        94 -> currentColor = Color(0xFF60A5FA)
                        95 -> currentColor = Color(0xFFC084FC)
                        96 -> currentColor = Color(0xFF22D3EE)
                        97 -> currentColor = Color(0xFFFFFFFF)
                    }
                }
                lastIdx = match.range.last + 1
            }

            if (lastIdx < text.length) {
                pushStyle(
                    SpanStyle(
                        color = currentColor,
                        fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal
                    )
                )
                append(text.substring(lastIdx))
                pop()
            }
        }
    }

    fun strip(text: String): String = ansiRegex.replace(text, "")
}
