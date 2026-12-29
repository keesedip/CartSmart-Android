package com.keesedip.cartsmart.domain.classifier

import org.junit.Assert.assertEquals
import org.junit.Test

class ProductIconResolverTest {

    @Test
    fun resolvesSpecificProductIconsWithFallback() {
        val cases = mapOf(
            "3 Äpfel" to "🍎",
            "Rispentomaten" to "🍅",
            "Vollkornbrot" to "🍞",
            "500g Hackfleisch" to "🥩",
            "2 l Milch" to "🥛",
            "Spülmaschinentabs" to "🫧",
            "Bananen" to "🍌",
            "Lachs" to "🐟",
            "Kaffee" to "☕",
            "Gouda" to "🧀",
            "6 Eier" to "🥚",
            "Orangensaft" to "🧃",
            "TK-Pizza" to "🍕",
            "Katzenfutter" to "🐱",
            "Unbekanntes Spezialteil" to "📦",
        )

        for ((item, wantIcon) in cases) {
            assertEquals("Icon for '$item'", wantIcon, ProductIconResolver.resolveIcon(item, "📦"))
        }
    }
}
