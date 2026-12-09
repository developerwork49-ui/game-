package com.oddoneout.brainpuzzle

import com.oddoneout.brainpuzzle.content.ContentPack
import com.oddoneout.brainpuzzle.content.Difficulty
import com.oddoneout.brainpuzzle.content.Level
import com.oddoneout.brainpuzzle.content.LocalizedText
import com.oddoneout.brainpuzzle.content.TileSpec

object TestFixtures {
    fun level(
        id: String,
        difficulty: Difficulty = Difficulty.EASY,
        packId: String = "test",
        commonCount: Int = 3,
        timeLimit: Int? = null,
    ) = Level(
        id = id,
        packId = packId,
        difficulty = difficulty,
        common = List(commonCount) { TileSpec.Emoji("🍎") },
        odd = TileSpec.Emoji("🥕"),
        prompt = null,
        explanation = LocalizedText.of("Carrot is a vegetable."),
        timeLimitSeconds = timeLimit,
    )

    fun pack(id: String, order: Int, version: Int = 1, levelIds: List<String>) = ContentPack(
        id = id,
        schema = 1,
        version = version,
        order = order,
        title = LocalizedText.of(id),
        subtitle = null,
        icon = "🧩",
        accent = 0xFF6C4DF6,
        levels = levelIds.map { level(it, packId = id) },
    )
}
