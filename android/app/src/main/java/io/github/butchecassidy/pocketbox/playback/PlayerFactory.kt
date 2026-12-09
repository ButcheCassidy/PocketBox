// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.playback

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.datasource.ContentDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory

/** Builds ExoPlayer instances configured for local, offline music playback. */
object PlayerFactory {
    val musicAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    /**
     * @param highResOutput when true, decoders hand over float and 24- and 32-bit audio reaches Android at
     *   full resolution (float carries 24-bit samples exactly) instead of being cut to 16 bits.
     * @param floatProcessing when true (1.2.1, everything but bit-perfect USB and audiobook silence
     *   skipping), every song goes to Android as 32-bit float through [FloatOutputSink]: up-sampling runs
     *   in float, and speed and pitch are applied by Android's own audio output, which works in float.
     * @param isMain the session's player manages audio focus; the crossfade helper never does.
     * @param outputRate the up-sampling converter for this player (off unless its target is set).
     * @param spatializer the Spatializer for this player (off unless enabled). It runs only on the
     *   [floatProcessing] path. Bit-perfect USB and audiobook silence skipping never get it.
     */
    fun create(
        context: Context,
        highResOutput: Boolean,
        floatProcessing: Boolean,
        pauseOnDisconnect: Boolean,
        audioSessionId: Int,
        isMain: Boolean,
        outputRate: OutputRateProcessor = OutputRateProcessor(),
        spatializer: SpatializerAudioProcessor = SpatializerAudioProcessor(),
    ): ExoPlayer {
        val renderers = AudioOnlyRenderersFactory(context, highResOutput, floatProcessing, outputRate, spatializer)
            .setMediaCodecSelector(audioCodecSelector)
            // If a decoder fails to start or dies, try the next one (for ALAC: the software decoder).
            .setEnableDecoderFallback(true)
        // Only content:// URIs from the Storage Access Framework can be opened: no HTTP data source exists.
        val dataSources = DataSource.Factory { ContentDataSource(context) }
        return ExoPlayer.Builder(context, renderers, DefaultMediaSourceFactory(dataSources, PocketExtractorsFactory()))
            .setAudioAttributes(musicAttributes, isMain)
            .setHandleAudioBecomingNoisy(isMain && pauseOnDisconnect)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setUsePlatformDiagnostics(false)
            .build()
            .apply {
                setAudioSessionId(audioSessionId)
                // Cover art inside Ogg, MKA or MP4 files is never treated as a video, text or image track.
                trackSelectionParameters = audioOnly(trackSelectionParameters)
            }
    }

    /** Only audio tracks are ever selected. */
    fun audioOnly(parameters: TrackSelectionParameters): TrackSelectionParameters = parameters.buildUpon()
        .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        .setTrackTypeDisabled(C.TRACK_TYPE_IMAGE, true)
        .setTrackTypeDisabled(C.TRACK_TYPE_CAMERA_MOTION, true)
        .build()

    /**
     * ALAC goes to Android's software decoder first (see [DecoderOrder.forMime]). Some phones (reported on a Pixel 9) list a
     * vendor ALAC decoder that starts without error but outputs silence; the software one plays the
     * same files. Every other format keeps Android's normal order.
     */
    private val audioCodecSelector = MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
        val decoders = MediaCodecUtil.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
        DecoderOrder.forMime(mimeType, decoders) { it.softwareOnly }
    }

    /**
     * Pocket Box plays audio only: no video, text, camera or image renderer is ever created, so a
     * file with a picture stream (cover art in Ogg, MKA or MP4) can't start a video pipeline.
     */
    private class AudioOnlyRenderersFactory(
        context: Context,
        private val highResOutput: Boolean,
        private val floatProcessing: Boolean,
        private val outputRate: OutputRateProcessor,
        private val spatializer: SpatializerAudioProcessor,
    ) : DefaultRenderersFactory(context) {
        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioOutputPlaybackParams: Boolean,
        ): AudioSink {
            if (floatProcessing) {
                // Everything reaches the sink as float, so Media3's 16-bit chain never runs: the rate
                // converter runs in FloatOutputSink instead, and speed and pitch in Android's audio output.
                val sink = DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(true)
                    .setEnableAudioOutputPlaybackParameters(true)
                    .build()
                return FloatOutputSink(sink, outputRate, spatializer)
            }
            return DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(highResOutput)
                .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
                // The usual Media3 chain (silence skipping, then speed and pitch), with the rate converter first.
                .setAudioProcessorChain(
                    DefaultAudioSink.DefaultAudioProcessorChain(arrayOf(outputRate), SilenceSkippingAudioProcessor(), SonicAudioProcessor()),
                )
                .build()
        }

        override fun buildVideoRenderers(
            context: Context,
            extensionRendererMode: Int,
            mediaCodecSelector: MediaCodecSelector,
            enableDecoderFallback: Boolean,
            eventHandler: android.os.Handler,
            eventListener: androidx.media3.exoplayer.video.VideoRendererEventListener,
            allowedVideoJoiningTimeMs: Long,
            out: ArrayList<Renderer>,
        ) = Unit

        override fun buildTextRenderers(
            context: Context,
            output: androidx.media3.exoplayer.text.TextOutput,
            outputLooper: android.os.Looper,
            extensionRendererMode: Int,
            out: ArrayList<Renderer>,
        ) = Unit

        override fun buildCameraMotionRenderers(context: Context, extensionRendererMode: Int, out: ArrayList<Renderer>) = Unit

        override fun buildImageRenderers(context: Context, out: ArrayList<Renderer>) = Unit
    }
}

/** What the audio output must look like for one set of settings. */
data class AudioSetup(val highResOutput: Boolean, val outputRateHz: Int?, val floatProcessing: Boolean = false) {
    companion object {
        /**
         * 32-bit float to Android with every song, speed, pitch and up-sampling setting (1.2.1). Two
         * exceptions: bit-perfect USB keeps each file's own format (converting would break bit-perfect),
         * and audiobook silence skipping, whose Media3 processor only works in 16-bit.
         */
        fun of(settings: io.github.butchecassidy.pocketbox.domain.model.UserSettings): AudioSetup {
            val float = !settings.bitPerfect && !settings.skipSilenceInBooks
            return AudioSetup(
                highResOutput = settings.bitPerfect || float,
                outputRateHz = settings.effectiveOutputRateHz,
                floatProcessing = float,
            )
        }
    }
}

/** Decoder ordering, kept free of Android types so it can be unit tested. */
object DecoderOrder {
    /** ALAC: software decoders first. Every other format: Android's own order, untouched. */
    fun <T> forMime(mimeType: String, decoders: List<T>, isSoftware: (T) -> Boolean): List<T> =
        if (mimeType == MimeTypes.AUDIO_ALAC) softwareFirst(decoders, isSoftware) else decoders

    /** Software decoders first, each group in its original order. */
    fun <T> softwareFirst(decoders: List<T>, isSoftware: (T) -> Boolean): List<T> {
        val (software, other) = decoders.partition(isSoftware)
        return software + other
    }
}

/**
 * The main player's volume is the product of independent factors, so ReplayGain, crossfades and the
 * sleep-timer fade never fight over it. ReplayGain can only lower the volume, which also prevents clipping.
 */
class VolumeMixer(private val apply: (Float) -> Unit) {
    var replayGain = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            update()
        }
    var crossfade = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            update()
        }
    var sleepFade = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            update()
        }

    private fun update() = apply(replayGain * crossfade * sleepFade)
}
