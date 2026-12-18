package com.arshad.royalwatersort.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arshad.royalwatersort.audio.Haptic
import com.arshad.royalwatersort.audio.Sfx
import com.arshad.royalwatersort.audio.SoundManager
import com.arshad.royalwatersort.data.GamePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

data class PourAnimation(
    val fromId: Int,
    val toId: Int,
    val color: Int,
    val amount: Int,
    val token: Long,
    val filled: Boolean = false,
)

data class ShakeEvent(val bottleId: Int, val token: Long)
data class UiToast(val text: String, val id: Long)

data class GameUiState(
    val loading: Boolean = true,
    val level: Int = 1,
    val type: LevelType = LevelType.NORMAL,
    val bottles: List<Bottle> = emptyList(),
    val selectedId: Int? = null,
    val moves: Int = 0,
    val par: Int = 0,
    val freeUndoLeft: Int = 2,
    val freeHintLeft: Int = 2,
    val historySize: Int = 0,
    val extraBottleUsed: Boolean = false,
    val hint: Pair<Int, Int>? = null,          // (fromId, toId)
    val pour: PourAnimation? = null,
    val isWon: Boolean = false,
    val stars: Int = 0,
    val coinsEarned: Int = 0,
    val interstitialDue: Boolean = false,
    val noMoves: Boolean = false,
    val lockedPopupId: Int? = null,
    val showTutorial: Boolean = false,
    val toast: UiToast? = null,
    val shake: ShakeEvent? = null,
) {
    val lockedCount: Int get() = bottles.count { it.isLocked }
    val canUndo: Boolean get() = historySize > 0
    val busy: Boolean get() = loading || pour != null || isWon
}

class GameViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = GamePrefs.get(app)

    private val _state = MutableStateFlow(GameUiState())
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    private var levelData: Level? = null
    private val history = ArrayList<Map<Int, List<Int>>>()
    private val unlockedIds = HashSet<Int>()   // bottles unlocked by ad stay unlocked on Restart
    private var extraAdded = false
    private var token = 0L
    private var loadJob: Job? = null
    private var hintJob: Job? = null

    // ------------------------------------------------------------------ level lifecycle

    fun loadLevel(level: Int) {
        loadJob?.cancel()
        hintJob?.cancel()
        _state.value = GameUiState(loading = true, level = level, type = LevelGenerator.typeOf(level))
        loadJob = viewModelScope.launch {
            val lvl = withContext(Dispatchers.Default) { LevelGenerator.generate(level) }
            val tutorialSeen = prefs.progress.first().tutorialSeen
            levelData = lvl
            unlockedIds.clear()
            extraAdded = false
            startAttempt(lvl, showTutorial = level == 1 && !tutorialSeen)
        }
    }

    fun restart() {
        val lvl = levelData ?: return
        if (_state.value.loading) return
        hintJob?.cancel()
        startAttempt(lvl, showTutorial = false)
        SoundManager.play(Sfx.TAP)
    }

    fun nextLevel() = loadLevel(_state.value.level + 1)

    fun replay() = loadLevel(_state.value.level)

    private fun startAttempt(lvl: Level, showTutorial: Boolean) {
        var bottles = lvl.bottles.map { if (it.id in unlockedIds) it.copy(isLocked = false) else it }
        if (extraAdded) bottles = bottles + Bottle(id = EXTRA_BOTTLE_ID, isExtra = true)
        history.clear()
        _state.value = GameUiState(
            loading = false,
            level = lvl.spec.number,
            type = lvl.spec.type,
            bottles = bottles,
            par = lvl.par,
            freeUndoLeft = 2,
            freeHintLeft = 2,
            extraBottleUsed = extraAdded,
            showTutorial = showTutorial,
        )
        if (lvl.spec.number == 1) autoHint()
    }

    // ------------------------------------------------------------------ taps & pouring

    fun onBottleTap(id: Int) {
        val s = _state.value
        if (s.busy || s.showTutorial) return
        val bottle = s.bottles.firstOrNull { it.id == id } ?: return

        // Locked bottle -> "Watch Ad to Unlock Bottle" popup for THIS bottle only
        if (bottle.isLocked) {
            _state.update { it.copy(lockedPopupId = id, selectedId = null) }
            SoundManager.play(Sfx.TAP)
            return
        }

        val selected = s.selectedId
        when {
            selected == null -> {
                if (bottle.canBeSelected) {
                    _state.update { it.copy(selectedId = id) }
                    SoundManager.play(Sfx.TAP)
                    SoundManager.haptic(Haptic.LIGHT)
                } else {
                    shake(id) // empty or completed (crowned) bottles cannot be picked up
                }
            }

            selected == id -> {
                _state.update { it.copy(selectedId = null) }
                SoundManager.play(Sfx.TAP, volume = 0.6f, rate = 0.85f)
            }

            else -> {
                val from = s.bottles.firstOrNull { it.id == selected }
                if (from != null && PourRules.canPour(from, bottle)) {
                    doPour(from.id, bottle.id)
                } else if (bottle.canBeSelected) {
                    // Can't pour here: switch selection to the tapped bottle
                    _state.update { it.copy(selectedId = id) }
                    SoundManager.play(Sfx.TAP)
                    SoundManager.haptic(Haptic.LIGHT)
                } else {
                    _state.update { it.copy(selectedId = null) }
                    shake(id)
                }
            }
        }
    }

    private fun shake(id: Int) {
        _state.update { it.copy(shake = ShakeEvent(id, ++token)) }
        SoundManager.play(Sfx.ERROR, volume = 0.7f)
        SoundManager.haptic(Haptic.ERROR)
    }

    private fun doPour(fromId: Int, toId: Int) {
        val s = _state.value
        val (newBottles, move) = PourRules.applyPour(s.bottles, fromId, toId) ?: return
        history.add(s.bottles.associate { it.id to it.layers })
        val t = ++token
        _state.update {
            it.copy(
                bottles = newBottles,
                selectedId = null,
                hint = null,
                moves = it.moves + 1,
                historySize = history.size,
                noMoves = false,
                pour = PourAnimation(move.fromId, move.toId, move.color, move.amount, t),
            )
        }
        SoundManager.play(Sfx.POUR, rate = 0.9f + Random.nextFloat() * 0.2f)
        SoundManager.haptic(Haptic.LIGHT)
        // Safety: finish the move even if the animation never reports back (e.g. app went to background).
        viewModelScope.launch {
            delay(3000)
            if (_state.value.pour?.token == t) onPourFinished(t)
        }
    }

    /** Called by the UI when the water has finished flowing into the target. */
    fun onPourFilled(t: Long) {
        val p = _state.value.pour ?: return
        if (p.token != t || p.filled) return
        _state.update { it.copy(pour = p.copy(filled = true)) }
        val target = _state.value.bottles.firstOrNull { it.id == p.toId }
        if (target?.isComplete == true) {
            SoundManager.play(Sfx.COMPLETE)
            SoundManager.haptic(Haptic.MEDIUM)
        }
    }

    /** Called by the UI when the bottle has returned to its place. */
    fun onPourFinished(t: Long) {
        val p = _state.value.pour ?: return
        if (p.token != t) return
        if (!p.filled) onPourFilled(t)
        _state.update { it.copy(pour = null) }
        evaluate()
    }

    /** WIN CHECK FIRST (locked bottles ignored). Only if not won do we look for "no moves". */
    private fun evaluate() {
        val s = _state.value
        if (PourRules.isSolved(s.bottles)) {
            win()
            return
        }
        if (!PourRules.hasUsefulMove(s.bottles)) {
            _state.update { it.copy(noMoves = true, selectedId = null) }
            SoundManager.play(Sfx.ERROR)
            SoundManager.haptic(Haptic.ERROR)
        } else if (s.level == 1) {
            autoHint()
        }
    }

    private fun win() {
        val s = _state.value
        val stars = when {
            s.moves <= s.par -> 3
            s.moves <= s.par + maxOf(3, s.par / 3) -> 2
            else -> 1
        }
        val coins = 10 + stars * 5 + when (s.type) {
            LevelType.NORMAL -> 0
            LevelType.HARD -> 10
            LevelType.HARDEST -> 20
        }
        _state.update {
            it.copy(isWon = true, noMoves = false, stars = stars, coinsEarned = coins, selectedId = null, hint = null)
        }
        SoundManager.play(Sfx.WIN)
        SoundManager.haptic(Haptic.SUCCESS)
        viewModelScope.launch {
            val totalWins = prefs.completeLevel(s.level, stars, coins)
            _state.update { it.copy(interstitialDue = totalWins % 3 == 0) }
        }
    }

    fun consumeInterstitial() {
        _state.update { it.copy(interstitialDue = false) }
    }

    // ------------------------------------------------------------------ tools

    /** Undo the last pour. [paidWithAd] = true when a rewarded ad was watched. */
    fun undo(paidWithAd: Boolean) {
        val s = _state.value
        if (history.isEmpty() || s.loading || s.pour != null || s.isWon) return
        val snap = history.removeAt(history.lastIndex)
        _state.update { st ->
            st.copy(
                bottles = st.bottles.map { b -> b.copy(layers = snap[b.id] ?: emptyList()) },
                selectedId = null,
                hint = null,
                noMoves = false,
                historySize = history.size,
                freeUndoLeft = if (paidWithAd) st.freeUndoLeft else (st.freeUndoLeft - 1).coerceAtLeast(0),
            )
        }
        SoundManager.play(Sfx.TAP, rate = 0.8f)
        if (s.level == 1) autoHint()
    }

    /** Unlock EXACTLY the bottle with this id (one rewarded ad = one bottle). */
    fun unlockBottle(id: Int) {
        unlockedIds.add(id)
        _state.update { s ->
            s.copy(
                bottles = s.bottles.map { if (it.id == id) it.copy(isLocked = false) else it },
                lockedPopupId = null,
                noMoves = false,
            )
        }
        SoundManager.play(Sfx.UNLOCK)
        SoundManager.haptic(Haptic.MEDIUM)
    }

    /** +Bottle: one extra empty bottle, max 1 per level. */
    fun addExtraBottle() {
        if (extraAdded) return
        extraAdded = true
        _state.update { s ->
            s.copy(
                bottles = s.bottles + Bottle(id = EXTRA_BOTTLE_ID, isExtra = true),
                extraBottleUsed = true,
                noMoves = false,
            )
        }
        SoundManager.play(Sfx.UNLOCK)
        SoundManager.haptic(Haptic.MEDIUM)
    }

    /** Hint: first 2 per level are free; after that a rewarded ad is needed ([paidWithAd] = true). */
    fun requestHint(paidWithAd: Boolean = false) {
        val s = _state.value
        if (s.busy) return
        hintJob?.cancel()
        val snapshot = s.bottles
        hintJob = viewModelScope.launch {
            val move = findHint(snapshot)
            if (_state.value.bottles !== snapshot) return@launch
            if (move == null) {
                val msg = if (snapshot.any { it.isLocked }) "No path from here. Undo, Restart or unlock a bottle."
                else "No path from here. Try Undo or Restart."
                toast(msg)
                SoundManager.play(Sfx.ERROR, volume = 0.7f)
            } else {
                _state.update {
                    it.copy(
                        hint = move,
                        selectedId = null,
                        freeHintLeft = if (paidWithAd) it.freeHintLeft else (it.freeHintLeft - 1).coerceAtLeast(0),
                    )
                }
                SoundManager.play(Sfx.COIN, volume = 0.6f)
            }
        }
    }

    /** Level 1 tutorial: always show the next good move. */
    private fun autoHint() {
        val snapshot = _state.value.bottles
        hintJob?.cancel()
        hintJob = viewModelScope.launch {
            val move = findHint(snapshot) ?: return@launch
            if (_state.value.bottles === snapshot) _state.update { it.copy(hint = move) }
        }
    }

    private suspend fun findHint(bottles: List<Bottle>): Pair<Int, Int>? = withContext(Dispatchers.Default) {
        val open = bottles.filter { !it.isLocked }
        val solution = PuzzleSolver.solve(open.map { it.layers }, budget = 80_000)
        val first = solution?.firstOrNull() ?: return@withContext null
        open[first.first].id to open[first.second].id
    }

    // ------------------------------------------------------------------ popups

    fun openLockedPopup(id: Int) = _state.update { it.copy(lockedPopupId = id, noMoves = false) }
    fun dismissLockedPopup() = _state.update { it.copy(lockedPopupId = null) }
    fun dismissNoMoves() = _state.update { it.copy(noMoves = false) }

    fun dismissTutorial() {
        _state.update { it.copy(showTutorial = false) }
        viewModelScope.launch { prefs.setTutorialSeen() }
    }

    fun toast(text: String) {
        _state.update { it.copy(toast = UiToast(text, ++token)) }
    }

    fun clearToast(id: Long) {
        _state.update { if (it.toast?.id == id) it.copy(toast = null) else it }
    }

    companion object {
        const val EXTRA_BOTTLE_ID = 1000
    }
}
