package com.phoneproof.report.pdf

/** [text], cut short with an ellipsis if [measure] says it is wider than [maxWidth]. */
internal fun fitToWidth(text: String, maxWidth: Float, measure: (String) -> Float): String {
    if (measure(text) <= maxWidth) return text
    var end = text.length
    while (end > 0 && measure(text.take(end).trimEnd() + ELLIPSIS) > maxWidth) end--
    return text.take(end).trimEnd() + ELLIPSIS
}

private const val ELLIPSIS = "…"
