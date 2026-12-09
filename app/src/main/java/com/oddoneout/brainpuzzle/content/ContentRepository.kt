package com.oddoneout.brainpuzzle.content

import android.content.Context
import android.util.Log
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Loads content packs from two places:
 *
 *  1. `assets/content/packs/` (shipped inside the app; add a JSON file and it is
 *     picked up automatically, no code changes).
 *  2. `files/content/packs/` (packs downloaded over the air by [refreshRemote],
 *     only when a manifest URL is configured; disabled by default).
 *
 * Downloaded packs only become active on the next launch, so the level list
 * never changes under a player mid-session.
 */
class ContentRepository(private val context: Context) {

    private val downloadedDir: File get() = File(context.filesDir, "content/packs")

    fun load(): ContentCatalog {
        val packs = mutableListOf<ContentPack>()
        val issues = mutableListOf<String>()

        val assetNames = context.assets.list(ASSET_PACK_DIR).orEmpty().filter { it.endsWith(".json") }.sorted()
        for (name in assetNames) {
            val text = context.assets.open("$ASSET_PACK_DIR/$name").bufferedReader().use { it.readText() }
            val result = ContentParser.parse(text, "assets/$name")
            result.pack?.let(packs::add)
            issues += result.issues
        }

        downloadedDir.listFiles { f -> f.extension == "json" }?.sortedBy { it.name }?.forEach { file ->
            val result = ContentParser.parse(file.readText(), "downloaded/${file.name}")
            // Downloaded packs may only reference bundled images; anything else is skipped at render time.
            result.pack?.let(packs::add)
            issues += result.issues
        }

        issues.forEach { Log.w(TAG, it) }
        return ContentCatalog.build(packs, issues)
    }

    /**
     * Optional over-the-air content. Fetches a manifest of the form:
     *
     * ```json
     * { "packs": [ { "id": "winter-2027", "version": 2, "url": "https://.../winter-2027.json" } ] }
     * ```
     *
     * and stores any pack that is newer than what is installed, after validating it.
     * Blocking; call from a background dispatcher. Safe to call when offline.
     */
    fun refreshRemote(manifestUrl: String, installed: ContentCatalog) {
        if (manifestUrl.isBlank() || !manifestUrl.startsWith("https://")) return
        try {
            val manifest = Json.parseToJsonElement(httpGet(manifestUrl)).jsonObject
            downloadedDir.mkdirs()
            for (entry in manifest["packs"]?.jsonArray.orEmpty()) {
                val obj = entry as? JsonObject ?: continue
                val id = obj["id"]?.jsonPrimitive?.content ?: continue
                val version = obj["version"]?.jsonPrimitive?.int ?: continue
                val url = obj["url"]?.jsonPrimitive?.content ?: continue
                if (!url.startsWith("https://")) continue
                if ((installed.pack(id)?.version ?: 0) >= version) continue

                val body = httpGet(url)
                val parsed = ContentParser.parse(body, "remote/$id")
                val pack = parsed.pack
                if (pack == null || pack.id != id) {
                    Log.w(TAG, "Rejected remote pack $id: ${parsed.issues}")
                    continue
                }
                val tmp = File(downloadedDir, "$id.json.tmp")
                tmp.writeText(body)
                tmp.renameTo(File(downloadedDir, "$id.json"))
                Log.i(TAG, "Downloaded content pack $id v${pack.version}")
            }
        } catch (e: Exception) {
            Log.i(TAG, "Remote content refresh skipped: ${e.message}")
        }
    }

    private fun httpGet(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 8_000
        conn.readTimeout = 8_000
        conn.instanceFollowRedirects = true
        try {
            if (conn.responseCode != 200) error("HTTP ${conn.responseCode}")
            if (conn.contentLengthLong > MAX_PACK_BYTES) error("pack too large")
            return conn.inputStream.bufferedReader().use { it.readText() }
                .also { if (it.length > MAX_PACK_BYTES) error("pack too large") }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val ASSET_PACK_DIR = "content/packs"
        private const val MAX_PACK_BYTES = 2L * 1024 * 1024
        private const val TAG = "ContentRepository"
    }
}
