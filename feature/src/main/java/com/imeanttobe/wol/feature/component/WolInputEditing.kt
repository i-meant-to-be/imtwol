package com.imeanttobe.wol.feature.component

import com.imeanttobe.wol.domain.model.WolTarget

private const val MAX_MAC_DIGITS = 12
private const val MAX_ALIAS_LENGTH = 30
internal val MAX_PORT_INPUT_LENGTH = WolTarget.MAX_PORT.toString().length

internal data class MacInputEdit(
    val text: String,
    val selectionStart: Int,
    val selectionEnd: Int,
)

internal fun editMacInput(
    previous: String,
    proposed: String,
    selectionStart: Int,
    selectionEnd: Int,
): MacInputEdit? {
    if (previous == proposed) return MacInputEdit(proposed, selectionStart, selectionEnd)
    if (proposed.any { !it.isHexDigit() && it != '-' && it != ':' && !it.isWhitespace() }) {
        return null
    }

    val digits = proposed.filter(Char::isHexDigit)
    if (digits.length > MAX_MAC_DIGITS) return null

    val addTrailingDash =
        digits.isNotEmpty() && digits.length < MAX_MAC_DIGITS &&
            digits.length % 2 == 0 && digits.length > previous.count(Char::isHexDigit) &&
            selectionStart == proposed.length && selectionEnd == proposed.length
    val formatted = digits.chunked(2).joinToString("-") + if (addTrailingDash) "-" else ""
    if (formatted == proposed) return MacInputEdit(formatted, selectionStart, selectionEnd)

    fun mapSelection(offset: Int): Int {
        val digitsBeforeCursor = proposed.take(offset).count(Char::isHexDigit)
        if (digitsBeforeCursor == 0) return 0
        val offsetInFormatted = digitsBeforeCursor + (digitsBeforeCursor - 1) / 2
        // 구분자만 지우면 대시 앞에 커서를 두어 다음 삭제가 앞자리까지 진행되게 함.
        val afterSeparator =
            addTrailingDash ||
                (offset > 0 && !proposed[offset - 1].isHexDigit())
        return if (afterSeparator && formatted.getOrNull(offsetInFormatted) == '-') {
            offsetInFormatted + 1
        } else {
            offsetInFormatted
        }
    }

    return MacInputEdit(formatted, mapSelection(selectionStart), mapSelection(selectionEnd))
}

internal fun canEditAlias(
    previous: String,
    proposed: String,
): Boolean {
    val proposedLength = proposed.codePointCount(0, proposed.length)
    return proposedLength <= MAX_ALIAS_LENGTH ||
        proposedLength < previous.codePointCount(0, previous.length)
}

private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'A'..'F' || this in 'a'..'f'
