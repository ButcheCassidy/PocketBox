// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.eggs

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Whether Android's battery saver is on, and follows it while the screen is shown.
 * Reads the value once, then updates on [PowerManager.ACTION_POWER_SAVE_MODE_CHANGED].
 */
@Composable
fun rememberPowerSave(): State<Boolean> {
    val context = LocalContext.current
    val powerManager = context.getSystemService(PowerManager::class.java)
    val powerSave = remember(powerManager) { mutableStateOf(powerManager.isPowerSaveMode) }
    DisposableEffect(context, powerManager) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                powerSave.value = powerManager.isPowerSaveMode
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    return powerSave
}

/**
 * Asks the hosting window for [fps] while this composable is in composition, then puts back the
 * previous refresh-rate hint on dispose.
 *
 * Choice: the cached Compose and Activity libraries have no frame-rate API, so this sets
 * `WindowManager.LayoutParams.preferredRefreshRate` on the Activity window. It is only a hint to the
 * system, so the display may still run at another rate. Does nothing when no Activity is present.
 */
@Composable
fun RequestFrameRate(fps: Int) {
    val window = LocalActivity.current?.window
    DisposableEffect(window, fps) {
        if (window == null) return@DisposableEffect onDispose {}
        val params = window.attributes
        val previous = params.preferredRefreshRate
        params.preferredRefreshRate = fps.toFloat()
        window.attributes = params
        onDispose {
            val restored = window.attributes
            restored.preferredRefreshRate = previous
            window.attributes = restored
        }
    }
}
