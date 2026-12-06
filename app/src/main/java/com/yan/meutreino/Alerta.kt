package com.yan.meutreino

import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Avisa o fim do descanso tocando um som ou vibrando, conforme a configuração. */
fun dispararAlerta(context: Context, tipo: TipoAlerta) {
    when (tipo) {
        TipoAlerta.SOM -> tocarSom(context)
        TipoAlerta.VIBRAR -> vibrar(context)
    }
}

private fun vibrar(context: Context) {
    try {
        val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        val padrao = longArrayOf(0, 500, 200, 500, 200, 500)
        vibrator.vibrate(VibrationEffect.createWaveform(padrao, -1))
    } catch (e: Exception) {
        // Sem vibrador disponível: ignora.
    }
}

private fun tocarSom(context: Context) {
    try {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: return
        val toque = RingtoneManager.getRingtone(context, uri) ?: return
        // Usa o volume de alarme, para tocar mesmo com o celular no silencioso.
        toque.audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        toque.play()
    } catch (e: Exception) {
        // Sem som disponível: ignora.
    }
}
