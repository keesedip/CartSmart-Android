package com.keesedip.cartsmart.domain.classifier

import com.keesedip.cartsmart.domain.model.CustomCategory
import com.keesedip.cartsmart.domain.model.FALLBACK_CATEGORY
import com.keesedip.cartsmart.domain.model.ParsedItem
import java.util.Locale

object ItemClassifier {

    private const val UNIT_PATTERN =
        "(?:x|kg|g|mg|ml|cl|l|liter|stk\\.?|stück|st\\.?|pck\\.?|pkg\\.?|pack|packung(?:en)?|dose(?:n)?|flasche(?:n)?|fl\\.?|becher|glas|gläser|bund|netz(?:e)?|tafel(?:n)?|rolle(?:n)?|tüte(?:n)?|beutel|kasten|kästen|kopf|köpfe|scheibe(?:n)?|schale(?:n)?|kiste(?:n)?|tube(?:n)?)"

    private val LEADING_QTY_REGEX = Regex(
        "^(\\d+(?:[.,/]\\d+)?)\\s*(?:($UNIT_PATTERN)(?=\\s|$)|(?=\\s))",
        RegexOption.IGNORE_CASE,
    )

    private val TRAILING_QTY_REGEX = Regex(
        "\\s+(\\d+(?:[.,/]\\d+)?\\s*$UNIT_PATTERN)$",
        RegexOption.IGNORE_CASE,
    )

    private val FROZEN_PREFIX_REGEX = Regex("^tk[ -]|tiefkühl|tiefgekühl")
    private val WORD_SPLIT_REGEX = Regex("[\\s,()/+.-]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val GERMAN_SUFFIXES = listOf("", "n", "en", "e", "s")

    fun parseQuantity(summary: String): ParsedItem {
        val raw = summary.trim()
        if (raw.isEmpty()) return ParsedItem("", "")

        val lead = LEADING_QTY_REGEX.find(raw)
        if (lead != null) {
            val qty = lead.value.trim()
            val rest = raw.substring(lead.range.last + 1).trim()
            if (rest.isNotEmpty() && !rest.startsWith("%")) {
                return ParsedItem(qty, rest)
            }
        }

        val trail = TRAILING_QTY_REGEX.find(raw)
        if (trail != null) {
            val qty = trail.groupValues[1].trim()
            val rest = raw.substring(0, trail.range.first).trim()
            if (rest.isNotEmpty()) {
                return ParsedItem(qty, rest)
            }
        }

        return ParsedItem("", raw)
    }

    fun normalizeKey(summary: String): String {
        val parsed = parseQuantity(summary)
        return parsed.name.lowercase(Locale.GERMAN).replace(MULTI_SPACE_REGEX, " ").trim()
    }

    fun guessCategory(input: String): String {
        val name = input.lowercase(Locale.GERMAN).trim()
        if (name.isEmpty()) return FALLBACK_CATEGORY
        if (FROZEN_PREFIX_REGEX.containsMatchIn(name)) return "TK-Waren"

        val words = name.split(WORD_SPLIT_REGEX).filter { it.isNotEmpty() }
        var best = FALLBACK_CATEGORY
        var bestScore = 0

        for (cat in DefaultCategories.ALL) {
            for (rawKw in cat.keywords) {
                val exactOnly = rawKw.startsWith("=")
                val keyword = if (exactOnly) rawKw.substring(1) else rawKw

                val rank = when {
                    words.contains(keyword) || (keyword.contains(" ") && name.contains(keyword)) -> 3
                    !exactOnly && words.any { word ->
                        GERMAN_SUFFIXES.any { suffix -> word.endsWith(keyword + suffix) }
                    } -> 2
                    !exactOnly && name.contains(keyword) -> 1
                    else -> 0
                }

                val score = if (rank > 0) rank * 100 + keyword.length else 0
                if (score > bestScore) {
                    best = cat.id
                    bestScore = score
                }
            }
        }
        return best
    }

    fun guessCustomCategory(
        input: String,
        customCategories: List<CustomCategory>,
    ): String? {
        val name = input.lowercase(Locale.GERMAN).trim()
        if (name.isEmpty() || customCategories.isEmpty()) return null

        val words = name.split(WORD_SPLIT_REGEX).filter { it.isNotEmpty() }
        var bestId: String? = null
        var bestScore = 0

        for (cat in customCategories) {
            val tokens = cat.name
                .lowercase(Locale.GERMAN)
                .split(WORD_SPLIT_REGEX)
                .filter { it.length >= 3 }
            for (token in tokens) {
                val rank = when {
                    words.contains(token) -> 3
                    words.any { word ->
                        GERMAN_SUFFIXES.any { suffix -> word.endsWith(token + suffix) }
                    } -> 2
                    name.contains(token) -> 1
                    else -> 0
                }
                val score = if (rank > 0) rank * 100 + token.length else 0
                if (score > bestScore) {
                    bestId = cat.id
                    bestScore = score
                }
            }
        }
        return bestId
    }

    fun resolveCategory(
        summary: String,
        learned: Map<String, String>,
        orderedCategories: List<String>,
        useDefaultCategories: Boolean = true,
        customCategories: List<CustomCategory> = emptyList(),
    ): String {
        val key = normalizeKey(summary)
        val own = learned[key]
        if (own != null && own in orderedCategories) return own
        if (useDefaultCategories) {
            val guessed = guessCategory(key)
            if (guessed != FALLBACK_CATEGORY && guessed in orderedCategories) return guessed
        }
        val customMatch = guessCustomCategory(key, customCategories)
        if (customMatch != null && customMatch in orderedCategories) return customMatch
        return FALLBACK_CATEGORY
    }

    /**
     * Resolves an item's effective category, honoring its explicit `explicitCategoryId` when present
     * and still available in `orderedCategories`, otherwise falling back to learned/automatic resolution.
     */
    fun resolveItemCategory(
        summary: String,
        explicitCategoryId: String?,
        learned: Map<String, String>,
        orderedCategories: List<String>,
        useDefaultCategories: Boolean = true,
        customCategories: List<CustomCategory> = emptyList(),
    ): String {
        val explicit = explicitCategoryId?.trim()?.takeIf { it.isNotEmpty() && it in orderedCategories }
        if (explicit != null) return explicit
        return resolveCategory(
            summary = summary,
            learned = learned,
            orderedCategories = orderedCategories,
            useDefaultCategories = useDefaultCategories,
            customCategories = customCategories,
        )
    }

    fun computeOrderedCategories(
        customIds: List<String>,
        hiddenIds: Set<String>,
        savedOrder: List<String>,
        useDefaultCategories: Boolean = true,
    ): List<String> {
        val builtins = if (useDefaultCategories) {
            DefaultCategories.ALL.map { it.id }.filter { it != FALLBACK_CATEGORY }
        } else {
            emptyList()
        }
        val allVisible = (builtins + customIds + FALLBACK_CATEGORY)
            .distinct()
            .filter { it == FALLBACK_CATEGORY || it !in hiddenIds }

        val ordered = savedOrder.filter { it in allVisible }.distinct().toMutableList()
        for (id in allVisible) {
            if (id !in ordered) {
                val fallbackIdx = ordered.indexOf(FALLBACK_CATEGORY)
                if (fallbackIdx < 0) ordered.add(id) else ordered.add(fallbackIdx, id)
            }
        }
        return ordered
    }
}
