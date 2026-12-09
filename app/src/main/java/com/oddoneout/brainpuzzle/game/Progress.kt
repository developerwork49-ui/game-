package com.oddoneout.brainpuzzle.game

import com.oddoneout.brainpuzzle.content.ContentCatalog
import com.oddoneout.brainpuzzle.content.ContentPack
import com.oddoneout.brainpuzzle.content.Level
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

data class LevelRecord(val bestScore: Int, val bestStars: Int)

/**
 * Everything we persist about the player. Keyed by stable level ids (never by
 * position), so adding, reordering or inserting packs in future updates never
 * corrupts saved progress.
 */
data class Progress(
    val records: Map<String, LevelRecord> = emptyMap(),
    val hints: Int = STARTING_HINTS,
    val timeAttackBest: Int = 0,
) {
    fun isCompleted(levelId: String): Boolean = levelId in records
    fun stars(levelId: String): Int = records[levelId]?.bestStars ?: 0

    companion object {
        const val STARTING_HINTS = 3
        const val MAX_HINTS = 5
    }
}

/** What changed after finishing a level, for the results screen. */
data class LevelReward(
    val progress: Progress,
    val isNewBest: Boolean,
    val firstClear: Boolean,
    val earnedHint: Boolean,
)

object ProgressRules {

    /** Records a solved level. Total score counts each level's *best* run, so replays can't be farmed. */
    fun applyResult(progress: Progress, levelId: String, outcome: Scoring.Outcome): LevelReward {
        val old = progress.records[levelId]
        val record = LevelRecord(
            bestScore = maxOf(old?.bestScore ?: 0, outcome.points),
            bestStars = maxOf(old?.bestStars ?: 0, outcome.stars),
        )
        // Earn a hint the first time a level reaches three stars.
        val earnedHint = outcome.stars == 3 && (old?.bestStars ?: 0) < 3 && progress.hints < Progress.MAX_HINTS
        val updated = progress.copy(
            records = progress.records + (levelId to record),
            hints = if (earnedHint) progress.hints + 1 else progress.hints,
        )
        return LevelReward(
            progress = updated,
            isNewBest = old == null || outcome.points > old.bestScore,
            firstClear = old == null,
            earnedHint = earnedHint,
        )
    }

    fun spendHint(progress: Progress): Progress? =
        if (progress.hints > 0) progress.copy(hints = progress.hints - 1) else null

    fun recordTimeAttack(progress: Progress, solved: Int): Progress =
        if (solved > progress.timeAttackBest) progress.copy(timeAttackBest = solved) else progress

    /** A level is playable if it's first, already completed, or its predecessor is completed. */
    fun isUnlocked(catalog: ContentCatalog, progress: Progress, levelId: String): Boolean {
        val index = catalog.indexOf(levelId)
        if (index < 0) return false
        if (index == 0 || progress.isCompleted(levelId)) return true
        return progress.isCompleted(catalog.levels[index - 1].id)
    }

    /** The level the "Play" button should open: first unlocked, uncompleted level. */
    fun continueLevel(catalog: ContentCatalog, progress: Progress): Level? =
        catalog.levels.firstOrNull { !progress.isCompleted(it.id) && isUnlocked(catalog, progress, it.id) }

    fun totalScore(catalog: ContentCatalog, progress: Progress): Int =
        catalog.levels.sumOf { progress.records[it.id]?.bestScore ?: 0 }

    fun totalStars(catalog: ContentCatalog, progress: Progress): Int =
        catalog.levels.sumOf { progress.stars(it.id) }

    fun completedCount(pack: ContentPack, progress: Progress): Int = pack.levels.count { progress.isCompleted(it.id) }
}

/** JSON codec for [Progress]. Unknown fields are ignored so newer saves never crash older code. */
object ProgressCodec {
    private const val VERSION = 1
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(progress: Progress): String = buildJsonObject {
        put("v", VERSION)
        put("hints", progress.hints)
        put("timeAttackBest", progress.timeAttackBest)
        putJsonObject("levels") {
            progress.records.forEach { (id, r) ->
                putJsonObject(id) {
                    put("score", r.bestScore)
                    put("stars", r.bestStars)
                }
            }
        }
    }.toString()

    fun decode(text: String?): Progress {
        if (text.isNullOrBlank()) return Progress()
        return try {
            val root = json.parseToJsonElement(text).jsonObject
            val levels = (root["levels"] as? JsonObject).orEmpty().mapNotNull { (id, value) ->
                val obj = value as? JsonObject ?: return@mapNotNull null
                val score = (obj["score"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
                val stars = (obj["stars"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
                id to LevelRecord(score.coerceAtLeast(0), stars.coerceIn(0, 3))
            }.toMap()
            Progress(
                records = levels,
                hints = ((root["hints"] as? JsonPrimitive)?.intOrNull ?: Progress.STARTING_HINTS)
                    .coerceIn(0, Progress.MAX_HINTS),
                timeAttackBest = (root["timeAttackBest"] as? JsonPrimitive)?.intOrNull?.coerceAtLeast(0) ?: 0,
            )
        } catch (e: Exception) {
            Progress()
        }
    }
}
