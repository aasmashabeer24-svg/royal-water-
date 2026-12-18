package com.arshad.royalwatersort.game

import kotlin.random.Random

enum class LevelType(val label: String) {
    NORMAL("Normal"),
    HARD("Hard"),
    HARDEST("Hardest"),
}

data class LevelSpec(
    val number: Int,
    val type: LevelType,
    val colorCount: Int,
    val openEmpty: Int,
    val lockedEmpty: Int,
)

/** A ready-to-play level. [par] = length of a known solution (used for stars). */
data class Level(val spec: LevelSpec, val bottles: List<Bottle>, val par: Int)

/**
 * Generates solvable levels with REVERSE POURING:
 *
 * 1. Start from the solved state (every color in its own full bottle + empty bottles).
 * 2. Make random "un-pours". An un-pour moves the top layer from X to Y only when the
 *    matching forward pour Y -> X is legal and moves exactly that one layer
 *    (X's next layer is the same color or X becomes empty, Y's top is a different color).
 *    So every state on the walk can be poured back to the solved state.
 * 3. Keep the most mixed state that looks like a real start position
 *    (full bottles + the open empty bottles, no bottle already sorted).
 * 4. Double-check it with [PuzzleSolver] using only the OPEN bottles.
 *    Locked bottles are never needed to win. They are just a helping hand.
 *
 * Levels are deterministic (seeded by level number), so level 37 is always the same level.
 */
object LevelGenerator {

    /** Levels shown on the map. Generation itself works for any level number. */
    const val TOTAL_LEVELS = 300

    private val MAX_COLORS = WaterPalette.colors.size // 12

    /** Hardest every 5th level, Hard every 3rd level, the rest Normal. */
    fun typeOf(level: Int): LevelType = when {
        level % 5 == 0 -> LevelType.HARDEST
        level % 3 == 0 -> LevelType.HARD
        else -> LevelType.NORMAL
    }

    /** Difficulty rises slowly: +1 color every 12 levels (3 colors at start, up to 12). */
    fun specOf(level: Int): LevelSpec {
        val n = level.coerceAtLeast(1)
        val type = typeOf(n)
        val base = minOf(3 + (n - 1) / 12, 10)
        return when (type) {
            // Normal: 2 open empty bottles, 0 locked
            LevelType.NORMAL -> LevelSpec(n, type, base, openEmpty = 2, lockedEmpty = 0)
            // Hard / Hardest: 1 open empty + 2 locked empty bottles (unlock with rewarded ad)
            LevelType.HARD -> LevelSpec(n, type, minOf(base + 1, MAX_COLORS - 1), openEmpty = 1, lockedEmpty = 2)
            LevelType.HARDEST -> LevelSpec(n, type, minOf(base + 2, MAX_COLORS), openEmpty = 1, lockedEmpty = 2)
        }
    }

    fun generate(level: Int): Level {
        val spec = specOf(level)
        val rng = Random(level * 7919L + 2026L)
        val tutorial = level == 1

        // Hardest levels after level 10: impossible with the 1 open empty bottle,
        // solvable only after the player unlocks one locked bottle (rewarded ad).
        if (spec.type == LevelType.HARDEST && level > UNLOCK_REQUIRED_AFTER) {
            generateUnlockRequired(spec, rng)?.let { return it }
        }

        // More walks -> pick a more mixed (harder) board.
        val wantedHits = if (tutorial) 1 else when (spec.type) {
            LevelType.NORMAL -> 3
            LevelType.HARD -> 6
            LevelType.HARDEST -> 10
        }
        val steps = if (tutorial) 60 else 1200

        var best: List<List<Int>>? = null
        var bestMix = -1f
        var bestPar = 0
        var hits = 0
        var attempts = 0
        while ((hits < wantedHits || best == null) && attempts < 150) {
            attempts++
            val walk = reverseWalk(spec.colorCount, spec.openEmpty, rng, steps, stopAtFirstHit = tutorial)
                ?: continue
            hits++
            if (walk.mix > bestMix) {
                val solution = PuzzleSolver.solve(walk.layers, budget = 60_000)
                if (solution != null) {
                    best = walk.layers
                    bestMix = walk.mix
                    bestPar = solution.size
                }
            }
        }

        if (best == null) {
            // Safety net (practically never used): rotated layout, always solvable with 1 empty.
            val fb = fallback(spec.colorCount, spec.openEmpty)
            best = fb
            bestPar = PuzzleSolver.solve(fb)?.size ?: (spec.colorCount * 2)
        }

        // Pick real palette colors for this level and shuffle the bottle order.
        val poolSize = minOf(MAX_COLORS, maxOf(spec.colorCount + 2, 6))
        val colorMap = (0 until poolSize).shuffled(rng).take(spec.colorCount)
        val openLayers = best.map { layers -> layers.map { colorMap[it] } }.shuffled(rng)

        val bottles = ArrayList<Bottle>(openLayers.size + spec.lockedEmpty)
        openLayers.forEachIndexed { i, layers -> bottles += Bottle(id = i, layers = layers) }
        repeat(spec.lockedEmpty) { k ->
            bottles += Bottle(id = openLayers.size + k, isLocked = true)
        }
        return Level(spec, bottles, maxOf(bestPar, spec.colorCount))
    }

    /** Hardest levels above this number need an unlocked bottle to be solved. */
    const val UNLOCK_REQUIRED_AFTER = 10

    /**
     * Builds a board that has NO solution with its 1 open empty bottle, but IS solvable
     * once a second empty bottle (= one unlocked bottle) is available.
     * Returns null if nothing suitable is found (caller then uses the normal generator).
     */
    private fun generateUnlockRequired(spec: LevelSpec, rng: Random): Level? {
        var bestProven: List<List<Int>>? = null
        var bestProvenMix = -1f
        var bestProvenPar = 0
        var provenCount = 0
        var attempts = 0
        while (attempts < 800 && provenCount < 3) {
            attempts++
            // Walk with 2 empty bottles = the state after unlocking one bottle.
            val walk = reverseWalk(spec.colorCount, 2, rng, 1200, stopAtFirstHit = false) ?: continue
            val withUnlock = walk.layers
            val emptyAt = withUnlock.indexOfFirst { it.isEmpty() }
            val openOnly = withUnlock.filterIndexed { i, _ -> i != emptyAt } // exactly 1 empty left

            // Must be provably impossible without the unlock (search exhausted, not just out of budget)...
            if (!PuzzleSolver.provablyUnsolvable(openOnly, budget = 150_000)) continue
            // ...and must be solvable with the unlock.
            val solution = PuzzleSolver.solve(withUnlock, budget = 60_000) ?: continue

            provenCount++
            if (walk.mix > bestProvenMix) {
                bestProven = openOnly
                bestProvenMix = walk.mix
                bestProvenPar = solution.size
            }
        }
        val layers = bestProven ?: return null

        val poolSize = minOf(MAX_COLORS, maxOf(spec.colorCount + 2, 6))
        val colorMap = (0 until poolSize).shuffled(rng).take(spec.colorCount)
        val openLayers = layers.map { l -> l.map { colorMap[it] } }.shuffled(rng)
        val bottles = ArrayList<Bottle>(openLayers.size + spec.lockedEmpty)
        openLayers.forEachIndexed { i, l -> bottles += Bottle(id = i, layers = l) }
        repeat(spec.lockedEmpty) { k -> bottles += Bottle(id = openLayers.size + k, isLocked = true) }
        return Level(spec, bottles, maxOf(bestProvenPar, spec.colorCount))
    }

    // ------------------------------------------------------------------ reverse walk

    private class Walk(val layers: List<List<Int>>, val mix: Float)

    private fun reverseWalk(
        colors: Int,
        openEmpty: Int,
        rng: Random,
        steps: Int,
        stopAtFirstHit: Boolean,
    ): Walk? {
        val total = colors + openEmpty
        val b = Array(total) { i ->
            ArrayList<Int>(BOTTLE_CAPACITY).apply { if (i < colors) repeat(BOTTLE_CAPACITY) { add(i) } }
        }
        val candFrom = IntArray(total * total)
        val candTo = IntArray(total * total)
        val weight = FloatArray(total * total)
        var best: Walk? = null

        for (step in 0 until steps) {
            var n = 0
            var sum = 0f
            for (x in 0 until total) {
                val a = b[x]
                if (a.isEmpty()) continue
                val c = a[a.size - 1]
                // Forward pour Y->X must be legal: X's next layer is c, or X ends up empty.
                if (a.size >= 2 && a[a.size - 2] != c) continue
                for (y in 0 until total) {
                    if (y == x) continue
                    val t = b[y]
                    if (t.size >= BOTTLE_CAPACITY) continue
                    // Forward pour must move exactly 1 layer: Y's top must be another color.
                    if (t.isNotEmpty() && t[t.size - 1] == c) continue
                    candFrom[n] = x
                    candTo[n] = y
                    val w = if (t.isNotEmpty()) 4f else 1f // prefer mixing onto other colors
                    weight[n] = w
                    sum += w
                    n++
                }
            }
            if (n == 0) break

            var r = rng.nextFloat() * sum
            var pick = n - 1
            for (i in 0 until n) {
                r -= weight[i]
                if (r <= 0f) {
                    pick = i
                    break
                }
            }
            val x = candFrom[pick]
            val y = candTo[pick]
            b[y].add(b[x].removeAt(b[x].size - 1))

            if (isStartLayout(b, openEmpty)) {
                val mix = mixScore(b, colors)
                if (best == null || mix > best.mix) best = Walk(b.map { it.toList() }, mix)
                if (stopAtFirstHit && step >= 6) break
            }
        }
        return best
    }

    /** Full bottles + exactly [openEmpty] empty ones, and no bottle already sorted. */
    private fun isStartLayout(b: Array<ArrayList<Int>>, openEmpty: Int): Boolean {
        var empties = 0
        for (t in b) {
            if (t.isEmpty()) {
                empties++
                continue
            }
            if (t.size != BOTTLE_CAPACITY) return false
            if (t.all { it == t[0] }) return false
        }
        return empties == openEmpty
    }

    /** 0..1 - share of neighbouring layers that are different colors. */
    private fun mixScore(b: Array<ArrayList<Int>>, colors: Int): Float {
        var diff = 0
        for (t in b) for (i in 0 until t.size - 1) if (t[i] != t[i + 1]) diff++
        return diff.toFloat() / (3f * colors)
    }

    private fun fallback(colors: Int, openEmpty: Int): List<List<Int>> {
        val list = ArrayList<List<Int>>()
        for (i in 0 until colors) list += listOf(i, i, i, (i + 1) % colors)
        repeat(openEmpty) { list += emptyList<Int>() }
        return list
    }
}

/**
 * Fast depth-first solver with duplicate-state pruning.
 * Used to (1) verify generated levels and (2) give Hints during play.
 */
object PuzzleSolver {

    private class Move(val from: Int, val to: Int, val score: Int)
    private class Frame(val state: List<List<Int>>, val moves: List<Move>) {
        var next = 0
    }

    /** @return list of (fromIndex, toIndex) into [start], or null if not found within [budget]. */
    fun solve(start: List<List<Int>>, budget: Int = 60_000): List<Pair<Int, Int>>? = search(start, budget).first

    /** true only if the WHOLE search space was explored within [budget] and no solution exists. */
    fun provablyUnsolvable(start: List<List<Int>>, budget: Int = 150_000): Boolean {
        val (solution, exhausted) = search(start, budget)
        return solution == null && exhausted
    }

    /** @return (solution or null, true if the search finished without hitting the budget) */
    private fun search(start: List<List<Int>>, budget: Int): Pair<List<Pair<Int, Int>>?, Boolean> {
        if (solved(start)) return emptyList<Pair<Int, Int>>() to true
        val visited = HashSet<String>()
        visited.add(key(start))
        val stack = ArrayDeque<Frame>()
        stack.addLast(Frame(start, orderedMoves(start)))
        var nodes = 0
        while (stack.isNotEmpty()) {
            val top = stack.last()
            if (top.next >= top.moves.size) {
                stack.removeLast()
                continue
            }
            val mv = top.moves[top.next]
            top.next++
            val nextState = apply(top.state, mv)
            if (solved(nextState)) {
                return stack.map { f -> f.moves[f.next - 1] }.map { it.from to it.to } to true
            }
            if (!visited.add(key(nextState))) continue
            nodes++
            if (nodes > budget) return null to false
            stack.addLast(Frame(nextState, orderedMoves(nextState)))
        }
        return null to true
    }

    private fun complete(t: List<Int>) = t.size == BOTTLE_CAPACITY && t.all { it == t[0] }

    private fun solved(s: List<List<Int>>) = s.all { it.isEmpty() || complete(it) }

    private fun key(s: List<List<Int>>): String {
        val parts = s.map { t ->
            val sb = StringBuilder(t.size)
            for (c in t) sb.append(('A'.code + c).toChar())
            sb.toString()
        }.sorted()
        return parts.joinToString("|")
    }

    private fun topRun(t: List<Int>): Int {
        if (t.isEmpty()) return 0
        val c = t[t.size - 1]
        var n = 0
        for (i in t.indices.reversed()) if (t[i] == c) n++ else break
        return n
    }

    private fun orderedMoves(s: List<List<Int>>): List<Move> {
        val out = ArrayList<Move>()
        for (i in s.indices) {
            val a = s[i]
            if (a.isEmpty() || complete(a)) continue
            val run = topRun(a)
            val mono = run == a.size
            var usedEmptyTarget = false
            for (j in s.indices) {
                if (i == j) continue
                val t = s[j]
                if (t.size >= BOTTLE_CAPACITY) continue
                if (t.isNotEmpty() && t[t.size - 1] != a[a.size - 1]) continue
                if (t.isEmpty()) {
                    if (mono || usedEmptyTarget) continue // pointless / symmetric
                    usedEmptyTarget = true
                }
                val amount = minOf(run, BOTTLE_CAPACITY - t.size)
                val score = (if (t.isNotEmpty()) 100 else 0) + amount + t.size
                out += Move(i, j, score)
            }
        }
        out.sortByDescending { it.score }
        return out
    }

    private fun apply(s: List<List<Int>>, m: Move): List<List<Int>> {
        val from = s[m.from]
        val to = s[m.to]
        val amount = minOf(topRun(from), BOTTLE_CAPACITY - to.size)
        val color = from[from.size - 1]
        val res = ArrayList<List<Int>>(s.size)
        for (k in s.indices) {
            res += when (k) {
                m.from -> from.subList(0, from.size - amount).toList()
                m.to -> to + List(amount) { color }
                else -> s[k]
            }
        }
        return res
    }
}
