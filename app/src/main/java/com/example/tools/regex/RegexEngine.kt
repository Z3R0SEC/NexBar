package com.example.tools.regex

import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

data class RegexFlags(
    val caseInsensitive: Boolean = false,
    val multiline: Boolean = false,
    val dotAll: Boolean = false
)

data class RegexMatchItem(
    val matchIndex: Int,
    val start: Int,
    val end: Int,
    val value: String,
    val groups: List<Pair<Int, String?>>
)

data class RegexEvaluationResult(
    val isValidPattern: Boolean,
    val errorMessage: String? = null,
    val matches: List<RegexMatchItem> = emptyList(),
    val replacedText: String? = null,
    val elapsedMicros: Long = 0L
)

object RegexEngine {

    fun evaluate(
        pattern: String,
        inputText: String,
        flags: RegexFlags = RegexFlags(),
        replacement: String? = null
    ): RegexEvaluationResult {
        if (pattern.isEmpty()) {
            return RegexEvaluationResult(isValidPattern = true, matches = emptyList(), replacedText = replacement?.let { inputText })
        }

        var bitmask = 0
        if (flags.caseInsensitive) bitmask = bitmask or Pattern.CASE_INSENSITIVE
        if (flags.multiline) bitmask = bitmask or Pattern.MULTILINE
        if (flags.dotAll) bitmask = bitmask or Pattern.DOTALL

        val startNs = System.nanoTime()
        return try {
            val compiled = Pattern.compile(pattern, bitmask)
            val matcher = compiled.matcher(inputText)
            val matches = mutableListOf<RegexMatchItem>()
            var idx = 0
            while (matcher.find()) {
                val groups = (1..matcher.groupCount()).map { g ->
                    g to matcher.group(g)
                }
                matches.add(
                    RegexMatchItem(
                        matchIndex = idx++,
                        start = matcher.start(),
                        end = matcher.end(),
                        value = matcher.group(),
                        groups = groups
                    )
                )
                if (matcher.start() == matcher.end()) {
                    if (matcher.end() >= inputText.length) break
                }
                if (matches.size >= 500) break
            }

            val replaced = replacement?.let {
                try {
                    compiled.matcher(inputText).replaceAll(it)
                } catch (e: Exception) {
                    return RegexEvaluationResult(
                        isValidPattern = false,
                        errorMessage = "Replacement error: ${e.message}",
                        matches = matches
                    )
                }
            }

            val elapsedUs = (System.nanoTime() - startNs) / 1000L
            RegexEvaluationResult(
                isValidPattern = true,
                matches = matches,
                replacedText = replaced,
                elapsedMicros = elapsedUs
            )
        } catch (e: PatternSyntaxException) {
            RegexEvaluationResult(
                isValidPattern = false,
                errorMessage = "Regex syntax error near index ${e.index}: ${e.description}"
            )
        }
    }
}
