package dev.supersudoku.app.state

import android.content.Context
import dev.supersudoku.core.GridDef
import dev.supersudoku.core.MapDifficulty
import dev.supersudoku.core.Pos
import dev.supersudoku.core.PuzzleLoader
import dev.supersudoku.core.SuperPuzzle
import dev.supersudoku.core.isGridComplete
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/**
 * Super puzzle library (OpenSudoku-style level browser backing store).
 * Lists the bundled Carykh puzzle plus every imported custom super puzzle,
 * each with user-only progress (givens excluded).
 */
object SuperStore {
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class BoardSave(val values: List<Int>, val notes: List<Int>)

    data class GridStat(
        val grid: GridDef,
        val userFilled: Int,
        val fillable: Int,
        val solved: Boolean,
    )

    data class PuzzleDetail(
        val puzzle: SuperPuzzle,
        val saveName: String,
        val grids: List<GridStat>,
        val userFilled: Int,
        val fillable: Int,
    )

    private fun saveFile(context: Context, saveName: String) = File(context.filesDir, saveName)

    /** Bundled template, parsed once per operation instead of once per map. */
    private fun loadTemplate(context: Context): SuperPuzzle {
        val text = context.assets.open("puzzle.json").bufferedReader().use { it.readText() }
        return PuzzleLoader.load(text)
    }

    private fun loadSolutionAsset(context: Context): Map<Pos, Int>? = runCatching {
        PuzzleLoader.loadSolution(
            context.assets.open("solution.json").bufferedReader().use { it.readText() }
        )
    }.getOrNull()

    private fun readSaveValues(context: Context, saveName: String): IntArray? {
        val f = saveFile(context, saveName)
        if (!f.exists()) return null
        return runCatching {
            val s = json.decodeFromString<BoardSave>(f.readText())
            val values = s.values.toIntArray()
            values.takeIf { vals -> vals.all { it in 0..9 } }
        }.getOrNull()
    }

    /** Compute user-only stats for a puzzle + optional saved values. */
    private fun statsFor(puzzle: SuperPuzzle, values: IntArray?): PuzzleDetail {
        val (w, h) = puzzle.boardSize()
        // Union of grid cells (overlaps counted once).
        val cells = puzzle.grids.flatMap { it.cells() }.toSet()
        // Given positions per board index.
        val givenIdx = HashSet<Int>()
        for (g in puzzle.grids) for ((pos, _) in g.givens) {
            if (pos.x in 0 until w && pos.y in 0 until h) givenIdx.add(pos.y * w + pos.x)
        }
        fun valueAt(x: Int, y: Int): Int {
            if (x !in 0 until w || y !in 0 until h) return 0
            return values?.getOrNull(y * w + x) ?: 0
        }
        var fillable = 0
        var filled = 0
        for (c in cells) {
            if (c.x !in 0 until w || c.y !in 0 until h) continue
            if (c.y * w + c.x in givenIdx) continue
            fillable++
            if (valueAt(c.x, c.y) != 0) filled++
        }
        val gridStats = puzzle.grids.map { g ->
            var gFillable = 0
            var gFilled = 0
            for (dy in 0 until 9) for (dx in 0 until 9) {
                val x = g.x + dx
                val y = g.y + dy
                if (x !in 0 until w || y !in 0 until h) continue
                if (y * w + x in givenIdx) continue
                gFillable++
                if (valueAt(x, y) != 0) gFilled++
            }
            val solved = if (values != null) {
                isGridComplete(g) { p -> valueAt(p.x, p.y) }
            } else false
            GridStat(g, gFilled, gFillable, solved)
        }
        return PuzzleDetail(puzzle, "", gridStats, filled, fillable)
    }

    /** Full per-grid detail for one library key (for the level rows + random). */
    suspend fun detail(context: Context, key: String): PuzzleDetail? = withContext(Dispatchers.IO) {
        if (key == "bundled") {
            runCatching {
                val puzzle = loadTemplate(context)
                val values = readSaveValues(context, "super_save.json")
                statsFor(puzzle, values).copy(saveName = "super_save.json")
            }.getOrNull()
        } else if (key.startsWith("map:")) {
            runCatching {
                val loaded = loadMap(context, key.removePrefix("map:")) ?: return@runCatching null
                val (puzzle, _, saveName) = loaded
                statsFor(puzzle, readSaveValues(context, saveName)).copy(saveName = saveName)
            }.getOrNull()
        } else null
    }

    // ---------- Generated maps ("new maps out of it") ----------

    @Serializable
    private data class MapFile(
        val templateKey: String,
        /** Givens as [x, y, value]; always a subset of the template solution. */
        val givens: List<List<Int>>,
        val removed: Int,
        val createdAt: Long,
        /** Stable display number (Map #n), assigned at creation. */
        val number: Int = 0,
        /** Generation difficulty name ([MapDifficulty]). */
        val difficulty: String = "MEDIUM",
    )

    data class MapEntry(
        val id: String,
        val name: String,
        val templateKey: String,
        val removed: Int,
        val userFilled: Int,
        val fillable: Int,
        val doneGrids: Int,
        val gridCount: Int,
        val solved: Boolean,
        val hasSave: Boolean,
        val createdAt: Long,
        val difficultyLabel: String,
    )

    private fun mapsDir(context: Context) = File(context.filesDir, "supermaps").also { it.mkdirs() }
    private fun mapFile(context: Context, id: String) = File(mapsDir(context), "$id.json")
    private fun currentFile(context: Context) = File(context.filesDir, "super_current_map.txt")

    fun mapSaveName(id: String) = "supermap_$id.json"

    /** Display name for one map ("Map #n"), or null when missing. */
    fun mapName(context: Context, id: String): String? = runCatching {
        if (!StoreIds.isValid(id)) return@runCatching null
        val m = json.decodeFromString<MapFile>(mapFile(context, id).readText())
        val n = if (m.number > 0) m.number else 1
        "Map #$n"
    }.getOrNull()

    /** Id of the current map, or null for the original bundled givens. */
    fun currentMapId(context: Context): String? = runCatching {
        val f = currentFile(context)
        if (!f.exists()) return@runCatching null
        val id = f.readText().trim()
        if (!StoreIds.isValid(id)) null else id
    }.getOrNull()

    fun setCurrentMapId(context: Context, id: String?) {
        val f = currentFile(context)
        if (id == null || !StoreIds.isValid(id)) f.delete()
        else f.writeText(id)
    }

    private fun mapGivens(m: MapFile): Map<Pos, Int> =
        m.givens.associate { g ->
            require(g.size >= 3) { "map given needs [x,y,value], got $g" }
            require(g[2] in 1..9) { "map given value out of range 1..9: $g" }
            Pos(g[0], g[1]) to g[2]
        }

    private fun puzzleWithGivens(template: SuperPuzzle, givens: Map<Pos, Int>): SuperPuzzle =
        template.copy(grids = template.grids.map { g ->
            g.copy(givens = g.givens.mapNotNull { (p, _) ->
                givens[p]?.let { p to it }
            }.toMap())
        })

    /**
     * Load a generated map: puzzle with the map's givens, the template's
     * known solution (shared by all maps of a template), and its save name.
     */
    suspend fun loadMap(context: Context, id: String): Triple<SuperPuzzle, Map<Pos, Int>?, String>? =
        withContext(Dispatchers.IO) {
            if (!StoreIds.isValid(id)) return@withContext null
            runCatching {
                val m = json.decodeFromString<MapFile>(mapFile(context, id).readText())
                if (m.templateKey != "bundled") return@runCatching null
                val template = loadTemplate(context)
                Triple(
                    puzzleWithGivens(template, mapGivens(m)),
                    loadSolutionAsset(context),
                    mapSaveName(id),
                )
            }.getOrNull()
        }

    suspend fun listMaps(context: Context): List<MapEntry> = withContext(Dispatchers.IO) {
        val template = runCatching { loadTemplate(context) }.getOrNull()
            ?: return@withContext emptyList()
        mapsDir(context).listFiles { f -> f.name.endsWith(".json") }
            ?.sortedBy { it.lastModified() }
            ?.mapNotNull { f ->
                val id = f.nameWithoutExtension
                if (!StoreIds.isValid(id)) return@mapNotNull null
                runCatching {
                    val m = json.decodeFromString<MapFile>(f.readText())
                    if (m.templateKey != "bundled") return@runCatching null
                    val puzzle = puzzleWithGivens(template, mapGivens(m))
                    val values = readSaveValues(context, mapSaveName(id))
                    val detail = statsFor(puzzle, values)
                    val done = detail.grids.count { it.solved }
                    MapEntry(
                        id = id,
                        name = "Map #${if (m.number > 0) m.number else 1}",
                        templateKey = m.templateKey,
                        removed = m.removed,
                        userFilled = detail.userFilled,
                        fillable = detail.fillable,
                        doneGrids = done,
                        gridCount = puzzle.grids.size,
                        solved = done == puzzle.grids.size && puzzle.grids.isNotEmpty(),
                        hasSave = values != null,
                        createdAt = m.createdAt,
                        difficultyLabel = runCatching {
                            MapDifficulty.valueOf(m.difficulty).label
                        }.getOrDefault("Medium"),
                    )
                }.getOrNull()
            } ?: emptyList()
    }

    /**
     * Mint a fresh map out of the bundled template (slow: call off the main
     * thread). Returns null when digging fails to reach the difficulty's
     * minimum novelty (caller should offer Restart instead of a duplicate
     * map). Removal yield is shuffle-order dependent and slow devices may
     * time out early, so the best of up to 3 attempts is kept.
     */
    suspend fun createMap(
        context: Context,
        difficulty: MapDifficulty = MapDifficulty.MEDIUM,
    ): MapEntry? = withContext(Dispatchers.Default) {
        val template = runCatching { loadTemplate(context) }.getOrNull()
            ?: return@withContext null
        val sol = loadSolutionAsset(context) ?: return@withContext null
        // Attempts draw from the shared non-deterministic RNG: seeding from
        // the clock made same-millisecond taps mint byte-identical maps.
        fun dig() = dev.supersudoku.core.SuperGenerator.generate(
            template = template,
            solution = sol,
            random = kotlin.random.Random.Default,
            maxRemove = difficulty.maxRemove,
            timeBudgetMs = difficulty.timeBudgetMs,
        )
        var out = dig()
        var attempt = 1
        while (attempt < 3 && out.removedCount < difficulty.minRemove) {
            attempt++
            val alt = dig()
            if (alt.removedCount > out.removedCount) out = alt
        }
        if (out.removedCount < difficulty.minRemove) return@withContext null
        val now = System.currentTimeMillis()
        // UUIDs, not clock-derived ids: two taps in the same millisecond must
        // never share a file (same-ms creations used to overwrite each other).
        // Stable display number: max(existing) + 1, so deleting a map never
        // reuses a visible "Map #n".
        val id = "m${UUID.randomUUID()}"
        val number = withContext(Dispatchers.IO) {
            val n = (
                mapsDir(context).listFiles { f -> f.name.endsWith(".json") }
                    ?.mapNotNull { f ->
                        runCatching { json.decodeFromString<MapFile>(f.readText()).number }.getOrNull()
                    }?.maxOrNull() ?: 0
                ) + 1
            mapFile(context, id).writeText(
                json.encodeToString(
                    MapFile(
                        templateKey = "bundled",
                        givens = out.givens.map { (p, v) -> listOf(p.x, p.y, v) },
                        removed = out.removedCount,
                        createdAt = now,
                        number = n,
                        difficulty = difficulty.name,
                    )
                )
            )
            setCurrentMapId(context, id)
            n
        }
        val puzzle = puzzleWithGivens(template, out.givens)
        val detail = statsFor(puzzle, null)
        MapEntry(
            id = id,
            name = "Map #$number",
            templateKey = "bundled",
            removed = out.removedCount,
            userFilled = 0,
            fillable = detail.fillable,
            doneGrids = 0,
            gridCount = puzzle.grids.size,
            solved = false,
            hasSave = false,
            createdAt = now,
            difficultyLabel = difficulty.label,
        )
    }

    suspend fun deleteMap(context: Context, id: String) = withContext(Dispatchers.IO) {
        if (!StoreIds.isValid(id)) return@withContext
        mapFile(context, id).delete()
        File(context.filesDir, mapSaveName(id)).delete()
        if (currentMapId(context) == id) setCurrentMapId(context, null)
    }
}
