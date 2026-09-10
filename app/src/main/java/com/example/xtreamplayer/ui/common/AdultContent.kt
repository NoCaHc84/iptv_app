package com.example.xtreamplayer.ui.common

/**
 * Xtream panels don't expose an "is adult" flag on categories — this is
 * purely a naming-convention heuristic (works for how most panels label
 * these folders: "ADULTOS", "XXX", "+18", "FOR ADULTS", etc). Not
 * foolproof, but covers the overwhelmingly common cases.
 */
private val ADULT_KEYWORDS = listOf(
    "adult", "adulto", "xxx", "+18", "18+", "porn", "erotic", "erótic", "hot", "playboy"
)

fun isAdultCategory(categoryName: String): Boolean {
    val lower = categoryName.lowercase()
    return ADULT_KEYWORDS.any { lower.contains(it) }
}
