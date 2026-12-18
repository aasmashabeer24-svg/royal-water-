package com.arshad.royalwatersort

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arshad.royalwatersort.ads.AdManager
import com.arshad.royalwatersort.audio.Haptic
import com.arshad.royalwatersort.audio.Sfx
import com.arshad.royalwatersort.audio.SoundManager
import com.arshad.royalwatersort.data.GamePrefs
import com.arshad.royalwatersort.data.PlayerProgress
import com.arshad.royalwatersort.game.GameViewModel
import com.arshad.royalwatersort.ui.components.RoyalBackground
import com.arshad.royalwatersort.ui.screens.DailyRewardDialog
import com.arshad.royalwatersort.ui.screens.GameScreen
import com.arshad.royalwatersort.ui.screens.HomeScreen
import com.arshad.royalwatersort.ui.screens.HowToPlayDialog
import com.arshad.royalwatersort.ui.screens.LevelMapScreen
import com.arshad.royalwatersort.ui.screens.SettingsDialog
import com.arshad.royalwatersort.ui.screens.SplashScreen
import com.arshad.royalwatersort.ui.theme.Royal
import com.arshad.royalwatersort.ui.theme.RoyalTheme
import kotlinx.coroutines.launch
import java.util.TimeZone

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        SoundManager.init(this)      // synthesises tiny sound effects once (offline)
        AdManager.initialize(this)   // initialises AdMob in the background + preloads ads

        setContent {
            RoyalTheme {
                RoyalApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AdManager.attach(this)
    }
}

private enum class Screen { SPLASH, HOME, MAP, GAME }

/** Today's date as a local "epoch day" (works on API 24 without java.time). */
private fun epochDayNow(): Long {
    val now = System.currentTimeMillis()
    return (now + TimeZone.getDefault().getOffset(now)) / 86_400_000L
}

@Composable
private fun RoyalApp() {
    val context = LocalContext.current
    val prefs = remember { GamePrefs.get(context) }
    val progress: PlayerProgress? by prefs.progress.collectAsStateWithLifecycle(initialValue = null)
    val gameVm: GameViewModel = viewModel()
    val scope = rememberCoroutineScope()

    var screen by remember { mutableStateOf(Screen.SPLASH) }
    var showSettings by remember { mutableStateOf(false) }
    var showHowTo by remember { mutableStateOf(false) }
    var showDaily by remember { mutableStateOf(false) }
    val today = epochDayNow()

    // Keep sound / vibration switches in sync with saved settings
    LaunchedEffect(progress?.soundOn, progress?.vibrationOn) {
        progress?.let {
            SoundManager.soundOn = it.soundOn
            SoundManager.vibrationOn = it.vibrationOn
        }
    }

    BackHandler(enabled = screen == Screen.MAP) { screen = Screen.HOME }

    Box(
        Modifier
            .fillMaxSize()
            .background(Royal.Night)
    ) {
        val p = progress
        if (screen == Screen.SPLASH) {
            SplashScreen(onFinished = { screen = Screen.HOME })
        } else if (p == null) {
            RoyalBackground { }
        } else {
            when (screen) {
                Screen.HOME -> HomeScreen(
                    progress = p,
                    today = today,
                    onPlay = {
                        gameVm.loadLevel(p.currentLevel)
                        screen = Screen.GAME
                    },
                    onLevelMap = { screen = Screen.MAP },
                    onDailyReward = { showDaily = true },
                    onSettings = { showSettings = true },
                )

                Screen.MAP -> LevelMapScreen(
                    progress = p,
                    onBack = { screen = Screen.HOME },
                    onPlayLevel = { level ->
                        gameVm.loadLevel(level)
                        screen = Screen.GAME
                    },
                )

                Screen.GAME -> GameScreen(
                    vm = gameVm,
                    progress = p,
                    onHome = { screen = Screen.HOME },
                    onSettings = { showSettings = true },
                )

                Screen.SPLASH -> Unit
            }

            if (showSettings) {
                SettingsDialog(
                    soundOn = p.soundOn,
                    vibrationOn = p.vibrationOn,
                    onSound = { on ->
                        SoundManager.soundOn = on
                        scope.launch { prefs.setSound(on) }
                    },
                    onVibration = { on ->
                        SoundManager.vibrationOn = on
                        if (on) SoundManager.haptic(Haptic.MEDIUM)
                        scope.launch { prefs.setVibration(on) }
                    },
                    onHowToPlay = {
                        showSettings = false
                        showHowTo = true
                    },
                    onDismiss = { showSettings = false },
                )
            }

            if (showHowTo) {
                HowToPlayDialog(onDismiss = { showHowTo = false })
            }

            if (showDaily) {
                DailyRewardDialog(
                    progress = p,
                    today = today,
                    onClaim = { day, coins ->
                        SoundManager.play(Sfx.COIN)
                        SoundManager.haptic(Haptic.SUCCESS)
                        scope.launch { prefs.claimDaily(today, day, coins) }
                    },
                    onDismiss = { showDaily = false },
                )
            }
        }
    }
}
