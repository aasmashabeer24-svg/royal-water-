package com.arshad.royalwatersort.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.royalDataStore: DataStore<Preferences> by preferencesDataStore(name = "royal_progress")

/** Everything we save on the device. */
data class PlayerProgress(
    val currentLevel: Int = 1,          // highest unlocked level
    val stars: String = "",             // one digit (0-3) per level: index 0 = level 1
    val coins: Int = 0,
    val soundOn: Boolean = true,
    val vibrationOn: Boolean = true,
    val tutorialSeen: Boolean = false,
    val dailyLastClaimDay: Long = -1L,  // epoch day of last daily reward
    val dailyStreak: Int = 0,           // 1..7
    val levelsCompleted: Int = 0,       // total wins (used for "interstitial every 3 levels")
) {
    fun starsFor(level: Int): Int = stars.getOrNull(level - 1)?.digitToIntOrNull() ?: 0
    val totalStars: Int get() = stars.sumOf { it.digitToIntOrNull() ?: 0 }

    fun isDailyAvailable(today: Long): Boolean = dailyLastClaimDay != today

    /** The streak day (1..7) the player would claim today. */
    fun dailyDayToClaim(today: Long): Int =
        if (dailyLastClaimDay == today - 1) (dailyStreak % 7) + 1 else 1
}

class GamePrefs private constructor(context: Context) {

    private val ds = context.applicationContext.royalDataStore

    private object Keys {
        val LEVEL = intPreferencesKey("current_level")
        val STARS = stringPreferencesKey("stars")
        val COINS = intPreferencesKey("coins")
        val SOUND = booleanPreferencesKey("sound_on")
        val VIBRATION = booleanPreferencesKey("vibration_on")
        val TUTORIAL = booleanPreferencesKey("tutorial_seen")
        val DAILY_DAY = longPreferencesKey("daily_last_day")
        val DAILY_STREAK = intPreferencesKey("daily_streak")
        val COMPLETED = intPreferencesKey("levels_completed")
    }

    val progress: Flow<PlayerProgress> = ds.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            PlayerProgress(
                currentLevel = p[Keys.LEVEL] ?: 1,
                stars = p[Keys.STARS] ?: "",
                coins = p[Keys.COINS] ?: 0,
                soundOn = p[Keys.SOUND] ?: true,
                vibrationOn = p[Keys.VIBRATION] ?: true,
                tutorialSeen = p[Keys.TUTORIAL] ?: false,
                dailyLastClaimDay = p[Keys.DAILY_DAY] ?: -1L,
                dailyStreak = p[Keys.DAILY_STREAK] ?: 0,
                levelsCompleted = p[Keys.COMPLETED] ?: 0,
            )
        }

    /** Saves a win: best stars, coins, unlocks next level. Returns the new total wins count. */
    suspend fun completeLevel(level: Int, stars: Int, coinsEarned: Int): Int {
        var completed = 0
        ds.edit { p ->
            val current = p[Keys.LEVEL] ?: 1
            if (level >= current) p[Keys.LEVEL] = level + 1

            val sb = StringBuilder(p[Keys.STARS] ?: "")
            while (sb.length < level) sb.append('0')
            val old = sb[level - 1].digitToIntOrNull() ?: 0
            if (stars > old) sb.setCharAt(level - 1, ('0'.code + stars).toChar())
            p[Keys.STARS] = sb.toString()

            p[Keys.COINS] = (p[Keys.COINS] ?: 0) + coinsEarned
            completed = (p[Keys.COMPLETED] ?: 0) + 1
            p[Keys.COMPLETED] = completed
        }
        return completed
    }

    suspend fun setSound(on: Boolean) {
        ds.edit { it[Keys.SOUND] = on }
    }

    suspend fun setVibration(on: Boolean) {
        ds.edit { it[Keys.VIBRATION] = on }
    }

    suspend fun setTutorialSeen() {
        ds.edit { it[Keys.TUTORIAL] = true }
    }

    suspend fun claimDaily(today: Long, streakDay: Int, coins: Int) {
        ds.edit { p ->
            p[Keys.DAILY_DAY] = today
            p[Keys.DAILY_STREAK] = streakDay
            p[Keys.COINS] = (p[Keys.COINS] ?: 0) + coins
        }
    }

    companion object {
        @Volatile
        private var instance: GamePrefs? = null

        fun get(context: Context): GamePrefs =
            instance ?: synchronized(this) {
                instance ?: GamePrefs(context).also { instance = it }
            }
    }
}
