// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox

import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.core.view.WindowCompat
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.activity.compose.LocalActivity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.butchecassidy.pocketbox.domain.eggs.Egg
import io.github.butchecassidy.pocketbox.domain.eggs.EggFade
import io.github.butchecassidy.pocketbox.ui.LocalAppContainer
import io.github.butchecassidy.pocketbox.ui.eggs.EggViewModel
import io.github.butchecassidy.pocketbox.ui.eggs.PrismOverlay
import io.github.butchecassidy.pocketbox.ui.eggs.prismProfileFor
import io.github.butchecassidy.pocketbox.ui.eggs.rememberPowerSave
import io.github.butchecassidy.pocketbox.ui.navigation.PocketBoxRoot
import io.github.butchecassidy.pocketbox.ui.navigation.Routes
import io.github.butchecassidy.pocketbox.ui.nowplaying.rememberPositionMs
import io.github.butchecassidy.pocketbox.ui.pocketViewModel
import io.github.butchecassidy.pocketbox.ui.theme.LocalReduceMotion
import io.github.butchecassidy.pocketbox.ui.theme.PocketBoxTheme

/** The single activity hosting all Compose screens, edge to edge. */
class MainActivity : ComponentActivity() {
    companion object {
        /** Set by the playback notification: open straight onto Now Playing. */
        const val EXTRA_OPEN_NOW_PLAYING = "io.github.butchecassidy.pocketbox.OPEN_NOW_PLAYING"
    }

    private val container get() = (application as PocketBoxApp).container
    private val viewModel: MainViewModel by viewModels { viewModelFactory { initializer { MainViewModel(container) } } }
    private var openNowPlaying by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Keep the splash until settings are read, so the first frame already has the right theme and screen.
        splash.setKeepOnScreenCondition { viewModel.theme.value == null || viewModel.settings.value == null }
        openNowPlaying = intent?.getBooleanExtra(EXTRA_OPEN_NOW_PLAYING, false) == true

        setContent {
            val theme by viewModel.theme.collectAsStateWithLifecycle()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val config = theme ?: return@setContent
            val current = settings ?: return@setContent
            val start = if (current.onboardingDone) Routes.LIBRARY else Routes.ONBOARDING
            CompositionLocalProvider(LocalAppContainer provides container) {
                val blackFade = rememberEggFade()
                PocketBoxTheme(config.copy(blackFade = blackFade.value)) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        PocketBoxRoot(
                            startDestination = start,
                            openNowPlayingRequest = openNowPlaying,
                            onNowPlayingRequestHandled = { openNowPlaying = false },
                        )
                        PinkFloydPrism(blackFade)
                    }
                    FadeSystemBars(blackFade.value >= 0.5f)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        container.player.acquire()
    }

    override fun onStop() {
        container.player.release()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_NOW_PLAYING, false)) openNowPlaying = true
    }
}

/**
 * The Pink Floyd fade: 0f for the chosen colour, 1f for black, animated over [EggFade.FADE_MS]. A retarget
 * starts from wherever the fade is, so a track change mid-fade reverses smoothly. Call inside [LocalAppContainer].
 */
@Composable
private fun rememberEggFade(): State<Float> {
    val container = LocalAppContainer.current
    val eggs = pocketViewModel { EggViewModel(it) }
    val egg by eggs.activeEgg.collectAsStateWithLifecycle()
    val nextIsPinkFloyd by eggs.nextIsPinkFloyd.collectAsStateWithLifecycle()
    val state by container.player.state.collectAsStateWithLifecycle()
    val floyd = egg == Egg.PINK_FLOYD
    // The per-frame position is only followed while a Pink Floyd track is current.
    val position by if (floyd) rememberPositionMs(container.player, state) else remember { mutableLongStateOf(0L) }
    // A sleep-timer ending fades the look out (a plain pause holds it); playing again brings it back.
    val ends by container.sleepTimerEnds.collectAsStateWithLifecycle()
    val endsAtStart = remember { ends }
    var sleptOut by remember { mutableStateOf(false) }
    LaunchedEffect(ends) { if (ends != endsAtStart) sleptOut = true }
    LaunchedEffect(state.isPlaying) { if (state.isPlaying) sleptOut = false }
    // Position changes every frame while playing; the target only flips at fade boundaries.
    val target by remember {
        derivedStateOf {
            EggFade.blackTarget(
                active = floyd && state.hasMedia && !state.isIdle && !sleptOut,
                positionMs = position,
                durationMs = state.durationMs,
                nextIsPinkFloyd = nextIsPinkFloyd,
            )
        }
    }
    return animateFloatAsState(targetValue = target, animationSpec = tween(EggFade.FADE_MS.toInt()))
}

/**
 * The prism over every screen at the fade's strength. The shader already peaks at 30% alpha, so [fade] is the
 * overlay alpha itself. Draws nothing at 0f. It has no pointer input, so touches pass through to the screens.
 */
@Composable
private fun PinkFloydPrism(fade: State<Float>) {
    if (fade.value <= 0f) return
    val playing = LocalAppContainer.current.player.state.collectAsStateWithLifecycle().value.isPlaying
    // Paused: the prism holds its current frame, as the rest of the look does.
    PrismOverlay(prismProfileFor(rememberPowerSave().value, LocalReduceMotion.current), alpha = fade.value, playing = playing)
}

/**
 * While the app is mostly black for the Pink Floyd look, the status and navigation bar icons turn light so they
 * stay readable; afterwards they go back to what edge-to-edge chose (dark icons on a light system theme).
 */
@Composable
private fun FadeSystemBars(black: Boolean) {
    val window = LocalActivity.current?.window ?: return
    val systemDark = isSystemInDarkTheme()
    var changed by remember { mutableStateOf(false) }
    LaunchedEffect(black, systemDark) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        if (black) {
            bars.isAppearanceLightStatusBars = false
            bars.isAppearanceLightNavigationBars = false
            changed = true
        } else if (changed) {
            bars.isAppearanceLightStatusBars = !systemDark
            bars.isAppearanceLightNavigationBars = !systemDark
            changed = false
        }
    }
}
