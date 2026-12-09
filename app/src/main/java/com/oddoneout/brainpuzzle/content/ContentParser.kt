package com.oddoneout.brainpuzzle.content

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Parses content-pack JSON into [ContentPack].
 *
 * Design goals:
 *  - Strict enough to catch authoring mistakes (unit tests fail on any issue
 *    in bundled packs, so broken content never ships).
 *  - Tolerant at runtime: a bad or newer-format *level* is skipped with an
 *    issue recorded instead of crashing the game. Only a broken pack header
 *    rejects the whole pack.
 */
object ContentParser {

    /** Board sizes the UI lays out nicely: 2x2, 2x3, 3x3, 3x4. */
    val ALLOWED_TILE_COUNTS = setOf(4, 6, 9, 12)

    private val ID_PATTERN = Regex("^[a-z0-9][a-z0-9-]{0,63}$")
    private val json = Json { isLenient = false }

    data class Result(val pack: ContentPack?, val issues: List<String>) {
        val isClean: Boolean get() = pack != null && issues.isEmpty()
    }

    private class ParseException(message: String) : Exception(message)

    fun parse(text: String, source: String = "pack"): Result {
        val issues = mutableListOf<String>()
        val root = try {
            json.parseToJsonElement(text) as? JsonObject
                ?: return Result(null, listOf("$source: root must be a JSON object"))
        } catch (e: Exception) {
            return Result(null, listOf("$source: invalid JSON (${e.message?.lineSequence()?.firstOrNull()})"))
        }

        return try {
            val schema = root.int("schema") ?: throw ParseException("missing \"schema\"")
            if (schema > SUPPORTED_SCHEMA) {
                throw ParseException("schema $schema needs a newer app (supports $SUPPORTED_SCHEMA)")
            }
            val id = root.string("id") ?: throw ParseException("missing \"id\"")
            if (!ID_PATTERN.matches(id)) throw ParseException("pack id \"$id\" must match ${ID_PATTERN.pattern}")
            val title = root.localized("title") ?: throw ParseException("missing \"title\"")
            val levelsJson = root["levels"] as? JsonArray ?: throw ParseException("missing \"levels\" array")

            val levels = mutableListOf<Level>()
            val seenIds = mutableSetOf<String>()
            levelsJson.forEachIndexed { index, element ->
                val where = "$source › level[$index]"
                try {
                    val obj = element as? JsonObject ?: throw ParseException("must be an object")
                    val level = parseLevel(obj, id)
                    if (!seenIds.add(level.id)) throw ParseException("duplicate level id \"${level.id}\"")
                    levels += level
                } catch (e: ParseException) {
                    issues += "$where: ${e.message}"
                }
            }
            if (levels.isEmpty()) issues += "$source: pack has no valid levels"

            val pack = ContentPack(
                id = id,
                schema = schema,
                version = root.int("version") ?: 1,
                order = root.int("order") ?: 1000,
                title = title,
                subtitle = root.localized("subtitle"),
                icon = root.string("icon") ?: "🧩",
                accent = root.string("accent")?.let { parseColor(it) } ?: 0xFF6C4DF6,
                levels = levels,
            )
            Result(pack, issues)
        } catch (e: ParseException) {
            Result(null, issues + "$source: ${e.message}")
        }
    }

    private fun parseLevel(obj: JsonObject, packId: String): Level {
        val id = obj.string("id") ?: throw ParseException("missing \"id\"")
        if (!ID_PATTERN.matches(id)) throw ParseException("level id \"$id\" must match ${ID_PATTERN.pattern}")
        val difficultyKey = obj.string("difficulty") ?: throw ParseException("$id: missing \"difficulty\"")
        val difficulty = Difficulty.fromKey(difficultyKey)
            ?: throw ParseException("$id: unknown difficulty \"$difficultyKey\"")

        val common: List<TileSpec> = when {
            obj["common"] is JsonArray -> (obj["common"] as JsonArray).map { parseTile(it, id) }
            obj["repeat"] is JsonObject -> {
                val rep = obj["repeat"] as JsonObject
                val tile = parseTile(rep["tile"] ?: throw ParseException("$id: repeat needs \"tile\""), id)
                val count = rep.int("count") ?: throw ParseException("$id: repeat needs \"count\"")
                List(count) { tile }
            }
            else -> throw ParseException("$id: needs \"common\" array or \"repeat\" object")
        }
        val odd = parseTile(obj["odd"] ?: throw ParseException("$id: missing \"odd\""), id)

        val total = common.size + 1
        if (total !in ALLOWED_TILE_COUNTS) {
            throw ParseException("$id: has $total tiles; allowed totals are $ALLOWED_TILE_COUNTS")
        }
        if (common.any { it == odd }) throw ParseException("$id: odd tile is identical to a common tile")

        val explanation = obj.localized("explain") ?: throw ParseException("$id: missing \"explain\"")
        if (explanation.isBlank) throw ParseException("$id: \"explain\" is blank")
        val timeLimit = obj["timeLimit"]?.let {
            (it as? JsonPrimitive)?.intOrNull?.takeIf { v -> v >= 0 }
                ?: throw ParseException("$id: timeLimit must be a non-negative integer")
        }

        return Level(
            id = id,
            packId = packId,
            difficulty = difficulty,
            common = common,
            odd = odd,
            prompt = obj.localized("prompt"),
            explanation = explanation,
            timeLimitSeconds = timeLimit,
        )
    }

    private fun parseTile(element: JsonElement, levelId: String): TileSpec {
        if (element is JsonPrimitive && element.isString) {
            val glyph = element.content
            if (glyph.isBlank()) throw ParseException("$levelId: empty emoji tile")
            return TileSpec.Emoji(glyph)
        }
        val obj = element as? JsonObject ?: throw ParseException("$levelId: tile must be a string or object")
        val style = TileStyle(
            rotation = obj.float("rotate") ?: 0f,
            flipX = obj.bool("flipX") ?: false,
            flipY = obj.bool("flipY") ?: false,
            scale = (obj.float("scale") ?: 1f).also {
                if (it <= 0f || it > 2f) throw ParseException("$levelId: scale must be in (0, 2]")
            },
            alpha = (obj.float("alpha") ?: 1f).also {
                if (it < 0.05f || it > 1f) throw ParseException("$levelId: alpha must be in [0.05, 1]")
            },
            background = obj.string("bg")?.let { parseColorOrThrow(it, levelId) },
        )
        return when {
            obj.containsKey("emoji") -> TileSpec.Emoji(
                obj.string("emoji")?.takeIf { it.isNotBlank() } ?: throw ParseException("$levelId: empty emoji"),
                style,
            )
            obj.containsKey("shape") -> {
                val key = obj.string("shape").orEmpty()
                val shape = ShapeKind.fromKey(key) ?: throw ParseException("$levelId: unknown shape \"$key\"")
                val color = obj.string("color")?.let { parseColorOrThrow(it, levelId) }
                    ?: throw ParseException("$levelId: shape needs \"color\"")
                val count = obj.int("count") ?: 1
                if (count !in 1..9) throw ParseException("$levelId: shape count must be 1..9")
                TileSpec.Shape(shape, color, count, style)
            }
            obj.containsKey("text") -> TileSpec.Text(
                obj.string("text")?.takeIf { it.isNotBlank() } ?: throw ParseException("$levelId: empty text"),
                obj.string("color")?.let { parseColorOrThrow(it, levelId) },
                style,
            )
            obj.containsKey("image") -> {
                val path = obj.string("image").orEmpty()
                if (path.isBlank() || path.contains("..") || path.startsWith("/")) {
                    throw ParseException("$levelId: invalid image path \"$path\"")
                }
                TileSpec.Image(path, style)
            }
            else -> throw ParseException("$levelId: tile needs one of emoji/shape/text/image")
        }
    }

    private fun parseColorOrThrow(value: String, levelId: String): Long =
        parseColor(value) ?: throw ParseException("$levelId: bad colour \"$value\" (use #RRGGBB or #AARRGGBB)")

    /** Parses "#RRGGBB" or "#AARRGGBB" into an ARGB long. */
    fun parseColor(value: String): Long? {
        val hex = value.removePrefix("#")
        val raw = hex.toLongOrNull(16) ?: return null
        return when (hex.length) {
            6 -> 0xFF000000 or raw
            8 -> raw
            else -> null
        }
    }

    // --- small JSON helpers -------------------------------------------------

    private fun JsonObject.prim(key: String): JsonPrimitive? = (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }
    private fun JsonObject.string(key: String): String? = prim(key)?.takeIf { it.isString }?.content
    private fun JsonObject.int(key: String): Int? = prim(key)?.intOrNull
    private fun JsonObject.float(key: String): Float? = prim(key)?.floatOrNull
    private fun JsonObject.bool(key: String): Boolean? = prim(key)?.booleanOrNull

    private fun JsonObject.localized(key: String): LocalizedText? = when (val v = this[key]) {
        is JsonPrimitive -> if (v.isString) LocalizedText.of(v.content) else null
        is JsonObject -> LocalizedText(
            v.mapNotNull { (lang, text) ->
                (text as? JsonPrimitive)?.takeIf { it.isString }?.let { lang to it.content }
            }.toMap(),
        ).takeIf { it.values.isNotEmpty() }
        else -> null
    }
}
