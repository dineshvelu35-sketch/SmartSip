package com.smartsip.dailygk.util

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator

/** Optional quiz feedback (spec: sound effects + vibration). Both are best-effort and never throw. */
object Feedback {
    fun answer(context: Context, correct: Boolean, sound: Boolean, haptics: Boolean) {
        if (sound) runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 60)
            tg.startTone(if (correct) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_NACK, 150)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ tg.release() }, 400)
        }
        if (haptics) runCatching {
            val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return@runCatching
            val ms = if (correct) 40L else 140L
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            else @Suppress("DEPRECATION") v.vibrate(ms)
        }
    }
}
