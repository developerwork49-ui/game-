# Content Guide: adding levels, chapters and puzzles

All puzzles are **data**, not code. A chapter is one JSON file (a *content pack*)
in `app/src/main/assets/content/packs/`. The app finds every `.json` file in that
folder automatically, so adding content never requires touching Kotlin code.

```
app/src/main/assets/content/
├── packs/
│   ├── 010-warm-up.json          ← chapter 1 (order 10)
│   ├── 020-sharp-eyes.json       ← chapter 2 (order 20)
│   ├── 030-clever-thinking.json
│   └── 040-master-mind.json
└── images/                       ← optional pictures for "image" tiles
```

## Quick start: add a new chapter

1. Copy an existing pack, e.g. `040-master-mind.json` → `050-winter-fun.json`.
2. Change `id` to `winter-fun`. The file name must end with `-<id>.json`.
3. Set `order` to `50`, plus a new `title`, `subtitle`, `icon` (an emoji) and `accent` colour.
4. Write the levels. Every level `id` must start with the pack id: `winter-fun-01`, `winter-fun-02`, …
5. Run the checks: `./gradlew testDebugUnitTest`. This validates **every** level. It
   reports issues such as a wrong tile count, a duplicate id, an odd tile identical to the others, a missing
   explanation, a bad colour, or an emoji too new for older phones.
6. Bump `versionCode` and `versionName` in `app/build.gradle.kts`, build, and publish (see `RELEASE.md`).

Players keep all their progress. Progress is stored by level **id**, so new
chapters, reordered chapters and inserted chapters never disturb saved stars.
When a player has finished everything, the first new level unlocks automatically.

> **Golden rule:** never rename or reuse a level id after it has shipped.
> To retire a level, delete it. Its stored progress is simply ignored.

## Pack format

```jsonc
{
  "schema": 1,                 // format version; keep at 1 (see "Future-proofing")
  "id": "winter-fun",          // lowercase letters, digits and dashes
  "version": 1,                // bump when you change an existing pack
  "order": 50,                 // position among chapters; leave gaps (10, 20, 30...)
  "title": "Winter Fun",       // or {"en": "Winter Fun", "es": "Diversión de invierno"}
  "subtitle": "Frosty puzzles",
  "icon": "⛄",
  "accent": "#3FA7F5",
  "levels": [ /* ... */ ]
}
```

## Level format

```jsonc
{
  "id": "winter-fun-01",
  "difficulty": "easy",                     // easy | medium | hard
  "prompt": "Which one is not cold?",       // optional; default "Find the odd one out!"
  "common": ["⛄", "❄️", "🌨️"],            // the tiles that belong together
  "odd": "🔥",                              // the one that doesn't belong
  "explain": "Fire is hot. The others are cold.",   // shown after solving
  "timeLimit": 40                           // optional, seconds; 0 = no timer
}
```

Use `repeat` instead of `common` when all the matching tiles are identical
(typical for observation puzzles):

```jsonc
"repeat": { "tile": { "shape": "star", "color": "#FFC845" }, "count": 8 },
"odd":    { "shape": "star", "color": "#FFC845", "rotate": 180 }
```

### Board sizes

The number of tiles is `common` + 1. The automated checks enforce these sizes:

| Difficulty | Tiles | Grid | Default timer | Base points |
|-----------|-------|------|---------------|-------------|
| easy      | 4     | 2×2  | none          | 100         |
| medium    | 6     | 2×3  | 30 s          | 200         |
| hard      | 9 or 12 | 3×3 / 3×4 | 45 s (use `"timeLimit": 60` for 12) | 300 |

Scoring rules live in `game/Scoring.kt` if you ever want to rebalance them.

## Tile types

| Type | Example | Notes |
|------|---------|-------|
| Emoji (shorthand) | `"🍎"` | Simplest option. Renders with the phone's emoji font. |
| Emoji (object) | `{"emoji": "🐟", "flipX": true}` | Use the object form to add style modifiers. |
| Shape | `{"shape": "heart", "color": "#EF476F", "count": 3}` | Drawn by the app, so it looks identical on every phone. `count` is 1–9. |
| Text | `{"text": "SAW", "color": "#6C4DF6"}` | Numbers, letters, short words or sums (up to about 6 characters). |
| Image | `{"image": "images/winter/sled.webp"}` | Path inside `assets/content/`. Use WebP, about 256×256, transparent background. |

**Shapes:** `circle`, `ring`, `square`, `triangle`, `star`, `heart`, `diamond`,
`hexagon`, `pentagon`, `arrow` (points up), `cross` (plus sign), `moon`.

**Style modifiers** (any tile type):

| Key | Meaning | Example |
|-----|---------|---------|
| `rotate` | degrees clockwise | `"rotate": 180` (upside down) |
| `flipX` / `flipY` | mirror horizontally / vertically | `"flipX": true` |
| `scale` | size, 0–2 | `"scale": 0.8` |
| `alpha` | opacity, 0.05–1 | `"alpha": 0.5` |
| `bg` | background colour behind the tile | `"bg": "#FFF4D6"` |

Colours are `#RRGGBB` or `#AARRGGBB`.

## Writing good puzzles

* **Exactly one defensible answer.** Ask yourself: could a smart child argue for a different tile?
  If so, change a tile. Avoid "trick" facts such as "a tomato is a fruit".
* **Don't rely on vendor-specific emoji details.** Samsung, Google and others draw emoji
  differently. Rely on *what* the emoji is, or on transformations (rotate, flip, scale, colour, count).
  For pixel-precise puzzles, use shapes.
* **Explain it kindly.** The explanation is the "aha!" moment. Write one or two short sentences ending with punctuation.
* **Family-friendly only.** No alcohol, weapons, scary or adult themes (the app targets children).
* **Ramp the difficulty** within a chapter: start with easy levels and end with medium or hard ones.
* **Emoji age:** the checks reject emoji newer than Emoji 5.0 (2017), because they show as
  empty boxes on older phones.

## Translations

Any text field (`title`, `subtitle`, `prompt`, `explain`) can be a plain string or an object:

```json
"explain": { "en": "Fire is hot.", "es": "El fuego está caliente.", "fr": "Le feu est chaud." }
```

The app picks the phone's language and falls back to English. UI strings live in
`app/src/main/res/values/strings.xml`. Add `values-es/strings.xml` and similar folders to translate the interface.

## Optional: over-the-air content (no app update)

Content packs normally ship inside the app with each Play Store update. That is the
simplest approach and fits a 12–18-month release cycle. If you ever want to deliver
packs without an app update:

1. Host the pack JSON files and a manifest over **HTTPS** (GitHub Pages, Firebase Hosting or any static host):
   ```json
   { "packs": [ { "id": "winter-fun", "version": 1, "url": "https://example.com/packs/winter-fun.json" } ] }
   ```
2. Build with `-Poddoneout.contentManifestUrl=https://example.com/packs/manifest.json`
   (or put that line in `~/.gradle/gradle.properties`).

At startup the app downloads newer packs in the background, validates them with the same
parser, and activates them on the **next** launch. Notes:
* A remote pack with a higher `version` replaces a bundled pack with the same `id`.
* Remote packs can use emoji, shape and text tiles. `image` tiles only work for images that
  are already bundled in the app.
* Invalid or newer-schema packs are ignored safely.
* Update the Data safety form if you enable this. The app sends no personal data, but it does contact your server.

## Future-proofing

* `schema` lets the format evolve. If a future version adds a new tile type, bump the schema to `2`
  for packs that use it. Older app versions skip those packs instead of crashing.
* Inside a pack, a level the app can't understand is skipped and the rest of the pack still loads.
* New tile kinds are added in `content/Model.kt`, `content/ContentParser.kt` and `ui/components/TileArt.kt`.
