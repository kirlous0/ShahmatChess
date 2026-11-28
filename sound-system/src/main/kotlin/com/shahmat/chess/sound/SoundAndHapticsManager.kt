package com.shahmat.chess.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

enum class ChessSoundEffect {
    MOVE,
    CAPTURE,
    CASTLE,
    CHECK,
    CHECKMATE,
    PROMOTION,
    GAME_START,
    VICTORY,
    DEFEAT,
    DRAW,
    BRILLIANT,
    BLUNDER
}

/**
 * Low-latency offline SoundPool & Haptic Feedback Engine playing all 12 dedicated WAV cues.
 */
class SoundAndHapticsManager(private val context: Context) {

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val soundIds: Map<ChessSoundEffect, Int> = mapOf(
        ChessSoundEffect.MOVE to soundPool.load(context, R.raw.sfx_move, 1),
        ChessSoundEffect.CAPTURE to soundPool.load(context, R.raw.sfx_capture, 1),
        ChessSoundEffect.CASTLE to soundPool.load(context, R.raw.sfx_castle, 1),
        ChessSoundEffect.CHECK to soundPool.load(context, R.raw.sfx_check, 1),
        ChessSoundEffect.CHECKMATE to soundPool.load(context, R.raw.sfx_checkmate, 1),
        ChessSoundEffect.PROMOTION to soundPool.load(context, R.raw.sfx_promotion, 1),
        ChessSoundEffect.GAME_START to soundPool.load(context, R.raw.sfx_game_start, 1),
        ChessSoundEffect.VICTORY to soundPool.load(context, R.raw.sfx_victory, 1),
        ChessSoundEffect.DEFEAT to soundPool.load(context, R.raw.sfx_defeat, 1),
        ChessSoundEffect.DRAW to soundPool.load(context, R.raw.sfx_draw, 1),
        ChessSoundEffect.BRILLIANT to soundPool.load(context, R.raw.sfx_brilliant, 1),
        ChessSoundEffect.BLUNDER to soundPool.load(context, R.raw.sfx_blunder, 1)
    )

    fun play(
        effect: ChessSoundEffect,
        soundEnabled: Boolean,
        volume: Float,
        vibrationEnabled: Boolean
    ) {
        if (soundEnabled && volume > 0.01f) {
            val id = soundIds[effect] ?: 0
            if (id != 0) {
                val v = volume.coerceIn(0f, 1f)
                soundPool.play(id, v, v, 1, 0, 1.0f)
            }
        }
        if (vibrationEnabled) {
            triggerHaptic(effect)
        }
    }

    private fun triggerHaptic(effect: ChessSoundEffect) {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() != true) return

            val durationMs = when (effect) {
                ChessSoundEffect.MOVE, ChessSoundEffect.CASTLE -> 14L
                ChessSoundEffect.CAPTURE, ChessSoundEffect.PROMOTION -> 24L
                ChessSoundEffect.CHECK, ChessSoundEffect.BRILLIANT, ChessSoundEffect.BLUNDER -> 38L
                ChessSoundEffect.CHECKMATE, ChessSoundEffect.VICTORY, ChessSoundEffect.DEFEAT -> 65L
                else -> 18L
            }
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    fun release() {
        soundPool.release()
    }
}
