package com.yan.meutreino

import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationAttributes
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
        if (!vibrator.hasVibrator()) return

        val tempos = longArrayOf(0, 600, 250, 600, 250, 600)
        val intensidades = intArrayOf(0, 255, 0, 255, 0, 255)
        val efeito = VibrationEffect.createWaveform(tempos, intensidades, -1)

        // Marca como vibração de ALARME: assim ela funciona mesmo com o celular
        // no silencioso ou com a vibração de notificações desligada.
        if (Build.VERSION.SDK_INT >= 33) {
            vibrator.vibrate(
                efeito,
                VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM)
            )
        } else {
            val atributos = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            @Suppress("DEPRECATION")
            vibrator.vibrate(efeito, atributos)
        }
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
        // Canal de MÍDIA: o som sai só na saída em uso no momento
        // (fone com fio, fone Bluetooth ou, sem fone, o alto-falante),
        // usando o volume de mídia.
        toque.audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        toque.play()
    } catch (e: Exception) {
        // Sem som disponível: ignora.
    }
}
