package com.oddoneout.brainpuzzle.content

/**
 * The full, ordered set of playable content, merged from every source
 * (bundled packs + any downloaded packs).
 *
 * Merge rules (important for long-term updates):
 *  - Packs with the same id: the highest `version` wins.
 *  - Packs are sorted by `order`, then id, so a new pack can be slotted
 *    anywhere in the sequence by picking an order value.
 *  - A level id that already appeared in an earlier pack is dropped
 *    (progress is keyed by level id, so ids must stay unique forever).
 */
class ContentCatalog private constructor(
    val packs: List<ContentPack>,
    val issues: List<String>,
) {
    /** Every level in play order. */
    val levels: List<Level> = packs.flatMap { it.levels }

    private val indexById: Map<String, Int> = levels.withIndex().associate { it.value.id to it.index }
    private val packById: Map<String, ContentPack> = packs.associateBy { it.id }

    fun level(id: String): Level? = indexById[id]?.let { levels[it] }
    fun indexOf(levelId: String): Int = indexById[levelId] ?: -1
    fun pack(id: String): ContentPack? = packById[id]

    /** 1-based number shown to the player, e.g. "Level 12". */
    fun displayNumber(levelId: String): Int = indexOf(levelId) + 1

    fun next(levelId: String): Level? = indexOf(levelId).takeIf { it >= 0 }?.let { levels.getOrNull(it + 1) }
    fun previous(levelId: String): Level? = indexOf(levelId).takeIf { it > 0 }?.let { levels[it - 1] }

    companion object {
        val EMPTY = ContentCatalog(emptyList(), emptyList())

        fun build(candidates: List<ContentPack>, priorIssues: List<String> = emptyList()): ContentCatalog {
            val issues = priorIssues.toMutableList()
            val newest = candidates
                .groupBy { it.id }
                .map { (_, versions) -> versions.maxBy { it.version } }
                .sortedWith(compareBy<ContentPack> { it.order }.thenBy { it.id })

            val seenLevelIds = mutableSetOf<String>()
            val packs = newest.mapNotNull { pack ->
                val unique = pack.levels.filter { level ->
                    seenLevelIds.add(level.id).also { added ->
                        if (!added) issues += "pack ${pack.id}: level id \"${level.id}\" already used; skipped"
                    }
                }
                if (unique.isEmpty()) null else pack.copy(levels = unique)
            }
            return ContentCatalog(packs, issues)
        }
    }
}
