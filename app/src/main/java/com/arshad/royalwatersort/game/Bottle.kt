package com.arshad.royalwatersort.game

import androidx.compose.ui.graphics.Color

/** Every bottle holds exactly 4 layers of water. */
const val BOTTLE_CAPACITY = 4

/**
 * A single glass bottle.
 * @param id        stable id (used for unlocking exactly ONE bottle per rewarded ad)
 * @param layers    color indices from bottom (index 0) to top (last)
 * @param isLocked  locked empty bottle (Hard / Hardest levels) - needs a rewarded ad
 * @param isExtra   the +Bottle bottle earned from a rewarded ad
 */
data class Bottle(
    val id: Int,
    val layers: List<Int> = emptyList(),
    val isLocked: Boolean = false,
    val isExtra: Boolean = false,
) {
    val isEmpty: Boolean get() = layers.isEmpty()
    val isFull: Boolean get() = layers.size >= BOTTLE_CAPACITY
    val freeSpace: Int get() = BOTTLE_CAPACITY - layers.size
    val topColor: Int? get() = layers.lastOrNull()

    /** 4 layers of one color = sorted. Shows a crown and can no longer be selected. */
    val isComplete: Boolean
        get() = layers.size == BOTTLE_CAPACITY && layers.all { it == layers[0] }

    val isSingleColor: Boolean
        get() = layers.isNotEmpty() && layers.all { it == layers[0] }

    /** How many layers of the top color are stacked together on top. */
    val topRun: Int
        get() {
            if (layers.isEmpty()) return 0
            val c = layers.last()
            var n = 0
            for (i in layers.indices.reversed()) {
                if (layers[i] == c) n++ else break
            }
            return n
        }

    /** A bottle can be picked up only if it is unlocked, has water and is not finished. */
    val canBeSelected: Boolean get() = !isLocked && !isEmpty && !isComplete
}

/** Result of one pour, used for the pour animation. */
data class PourMove(val fromId: Int, val toId: Int, val color: Int, val amount: Int)

object PourRules {

    /** Pour is legal if target has space and its top color matches (or it is empty). */
    fun canPour(from: Bottle, to: Bottle): Boolean {
        if (from.id == to.id) return false
        if (!from.canBeSelected) return false
        if (to.isLocked || to.isFull) return false
        return to.isEmpty || to.topColor == from.topColor
    }

    /** All matching top layers move, limited by free space. */
    fun pourAmount(from: Bottle, to: Bottle): Int = minOf(from.topRun, to.freeSpace)

    /** Returns the new bottle list and the move, or null if the pour is not legal. */
    fun applyPour(bottles: List<Bottle>, fromId: Int, toId: Int): Pair<List<Bottle>, PourMove>? {
        val from = bottles.firstOrNull { it.id == fromId } ?: return null
        val to = bottles.firstOrNull { it.id == toId } ?: return null
        if (!canPour(from, to)) return null
        val amount = pourAmount(from, to)
        val color = from.topColor ?: return null
        val newFrom = from.copy(layers = from.layers.dropLast(amount))
        val newTo = to.copy(layers = to.layers + List(amount) { color })
        val result = bottles.map {
            when (it.id) {
                fromId -> newFrom
                toId -> newTo
                else -> it
            }
        }
        return result to PourMove(fromId, toId, color, amount)
    }

    /**
     * WIN CHECK: locked bottles are ignored. Every other bottle must be
     * empty or complete (4 of one color). Always checked BEFORE "no moves".
     */
    fun isSolved(bottles: List<Bottle>): Boolean =
        bottles.filter { !it.isLocked }.all { it.isEmpty || it.isComplete }

    /** Pouring a single-color bottle into an empty bottle changes nothing useful. */
    fun isUsefulMove(from: Bottle, to: Bottle): Boolean =
        canPour(from, to) && !(to.isEmpty && from.isSingleColor)

    fun hasUsefulMove(bottles: List<Bottle>): Boolean {
        val open = bottles.filter { !it.isLocked }
        for (a in open) for (b in open) if (isUsefulMove(a, b)) return true
        return false
    }
}

/** A water color with light/dark tones for the gradient and its display name. */
data class WaterColor(val name: String, val main: Color, val light: Color, val dark: Color)

object WaterPalette {
    val colors: List<WaterColor> = listOf(
        WaterColor("Ruby", Color(0xFFE8334A), Color(0xFFFF7A8A), Color(0xFF9E0F25)),
        WaterColor("Sapphire", Color(0xFF2F6BFF), Color(0xFF7EA6FF), Color(0xFF1537A8)),
        WaterColor("Emerald", Color(0xFF1FBF5A), Color(0xFF72E89A), Color(0xFF0B7A35)),
        WaterColor("Gold", Color(0xFFFFCC1F), Color(0xFFFFE88A), Color(0xFFC79200)),
        WaterColor("Amethyst", Color(0xFF9B4DFF), Color(0xFFC79BFF), Color(0xFF5E1FB0)),
        WaterColor("Amber", Color(0xFFFF8A1F), Color(0xFFFFB877), Color(0xFFC2560A)),
        WaterColor("Rose", Color(0xFFFF5FB4), Color(0xFFFFA3D4), Color(0xFFC21F78)),
        WaterColor("Aqua", Color(0xFF1FE0E0), Color(0xFF8FF5F5), Color(0xFF0A9A9E)),
        WaterColor("Lime", Color(0xFFA8E61D), Color(0xFFD6FF7A), Color(0xFF6A9A08)),
        WaterColor("Pearl", Color(0xFFF2F0FA), Color(0xFFFFFFFF), Color(0xFFB4AFC8)),
        WaterColor("Bronze", Color(0xFFA0582A), Color(0xFFD08B5B), Color(0xFF63300F)),
        WaterColor("Steel", Color(0xFF6E7F9E), Color(0xFFA6B4CF), Color(0xFF3E4B66)),
    )

    fun of(index: Int): WaterColor = colors[index.mod(colors.size)]
}
