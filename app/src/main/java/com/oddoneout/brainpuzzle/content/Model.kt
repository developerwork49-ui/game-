package com.oddoneout.brainpuzzle.content

/**
 * Content model. Everything in this package is plain Kotlin (no Android
 * dependencies) so it can be unit-tested on the JVM and validated at build time.
 *
 * Levels are *data*, not code: they live in JSON "content packs" under
 * `assets/content/packs/`, or are downloaded later (see [ContentRepository]).
 * See docs/CONTENT_GUIDE.md for the authoring format.
 */

/** The highest content-pack schema this version of the app understands. */
const val SUPPORTED_SCHEMA = 1

enum class Difficulty(val key: String) {
    EASY("easy"), MEDIUM("medium"), HARD("hard");

    companion object {
        fun fromKey(key: String): Difficulty? = entries.firstOrNull { it.key == key.lowercase() }
    }
}

/** Text that may be provided in several languages, e.g. {"en": "...", "es": "..."}. */
data class LocalizedText(val values: Map<String, String>) {
    /** Picks the best match for [language] (ISO 639-1), falling back to English, then anything. */
    fun resolve(language: String): String =
        values[language] ?: values["en"] ?: values.values.firstOrNull().orEmpty()

    val isBlank: Boolean get() = values.values.all { it.isBlank() }

    companion object {
        fun of(text: String) = LocalizedText(mapOf("en" to text))
    }
}

/** Visual modifiers that can be applied to any tile, used for observation puzzles. */
data class TileStyle(
    val rotation: Float = 0f,
    val flipX: Boolean = false,
    val flipY: Boolean = false,
    val scale: Float = 1f,
    val alpha: Float = 1f,
    /** Optional ARGB colour behind the tile content. */
    val background: Long? = null,
)

enum class ShapeKind(val key: String) {
    CIRCLE("circle"), SQUARE("square"), TRIANGLE("triangle"), STAR("star"),
    HEART("heart"), DIAMOND("diamond"), HEXAGON("hexagon"), PENTAGON("pentagon"),
    ARROW("arrow"), RING("ring"), CROSS("cross"), MOON("moon");

    companion object {
        fun fromKey(key: String): ShapeKind? = entries.firstOrNull { it.key == key.lowercase() }
    }
}

/** What a single tile on the board shows. */
sealed interface TileSpec {
    val style: TileStyle

    /** A system emoji glyph. Lightweight: no image files needed. */
    data class Emoji(val glyph: String, override val style: TileStyle = TileStyle()) : TileSpec

    /** A vector shape drawn by the app; [count] copies are laid out inside the tile. */
    data class Shape(
        val shape: ShapeKind,
        val color: Long,
        val count: Int = 1,
        override val style: TileStyle = TileStyle(),
    ) : TileSpec

    /** A short text label: a number, letter or word. */
    data class Text(
        val text: String,
        val color: Long? = null,
        override val style: TileStyle = TileStyle(),
    ) : TileSpec

    /** A bundled image, path relative to `assets/content/` (e.g. "images/cat.webp"). */
    data class Image(val path: String, override val style: TileStyle = TileStyle()) : TileSpec
}

data class Level(
    /** Globally unique, stable id. Player progress is keyed by it; never reuse or rename. */
    val id: String,
    val packId: String,
    val difficulty: Difficulty,
    /** The tiles that share a property. */
    val common: List<TileSpec>,
    /** The tile that does not belong. */
    val odd: TileSpec,
    /** Optional question; when null the UI shows a generic "Find the odd one out". */
    val prompt: LocalizedText?,
    /** Shown after solving: why the odd one is different. */
    val explanation: LocalizedText,
    /** Seconds allowed; null means use the difficulty default, 0 means no limit. */
    val timeLimitSeconds: Int?,
) {
    val tileCount: Int get() = common.size + 1
}

data class ContentPack(
    val id: String,
    val schema: Int,
    val version: Int,
    /** Packs are shown in ascending order. Leave gaps (10, 20, 30...) so new packs can be inserted. */
    val order: Int,
    val title: LocalizedText,
    val subtitle: LocalizedText?,
    val icon: String,
    val accent: Long,
    val levels: List<Level>,
)
