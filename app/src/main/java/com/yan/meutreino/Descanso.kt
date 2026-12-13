package com.yan.meutreino

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Cronômetro de descanso que continua funcionando com o app em segundo plano
 * ou com a tela bloqueada: um alarme do sistema avisa no fim, e uma
 * notificação mostra a contagem regressiva.
 */
object Descanso {
    private const val CANAL_CONTAGEM = "descanso_contagem"
    private const val CANAL_FIM = "descanso_fim"
    private const val ID_NOTIFICACAO = 1001

    fun criarCanais(context: Context) {
        val gerenciador = context.getSystemService(NotificationManager::class.java)
        val contagem = NotificationChannel(
            CANAL_CONTAGEM, "Contagem do descanso", NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Mostra o tempo de descanso restante"
            setSound(null, null)
            enableVibration(false)
        }
        // Importância alta: aparece como pop-up no topo da tela.
        // O som e a vibração são feitos pelo próprio app, conforme a configuração.
        val fim = NotificationChannel(
            CANAL_FIM, "Fim do descanso", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Avisa quando o descanso termina"
            setSound(null, null)
            enableVibration(false)
        }
        gerenciador.createNotificationChannel(contagem)
        gerenciador.createNotificationChannel(fim)
    }

    /** Agenda o aviso de fim do descanso e mostra a contagem na notificação. */
    fun agendar(context: Context, fim: Long, nomeExercicio: String) {
        val alarmes = context.getSystemService(AlarmManager::class.java)
        val pi = intentAlarme(context)
        alarmes.cancel(pi)
        val podeExato = Build.VERSION.SDK_INT < 31 || alarmes.canScheduleExactAlarms()
        if (podeExato) {
            alarmes.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fim, pi)
        } else {
            alarmes.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fim, pi)
        }

        val notificacao = NotificationCompat.Builder(context, CANAL_CONTAGEM)
            .setSmallIcon(R.drawable.ic_notificacao)
            .setContentTitle("Descansando · $nomeExercicio")
            .setContentText("Toque para voltar ao treino")
            .setWhen(fim)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(intentAbrirApp(context))
            .build()
        mostrar(context, notificacao)
    }

    /** Cancela o descanso (pular descanso, próximo exercício etc.). */
    fun cancelar(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(intentAlarme(context))
        cancelarNotificacao(context)
    }

    fun cancelarNotificacao(context: Context) {
        NotificationManagerCompat.from(context).cancel(ID_NOTIFICACAO)
    }

    /** Pop-up avisando que o descanso acabou (quando o app não está na tela). */
    fun mostrarFim(context: Context) {
        val notificacao = NotificationCompat.Builder(context, CANAL_FIM)
            .setSmallIcon(R.drawable.ic_notificacao)
            .setContentTitle("Descanso terminado!")
            .setContentText("Hora da próxima série 💪")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setSilent(true)
            .setContentIntent(intentAbrirApp(context))
            .build()
        mostrar(context, notificacao)
    }

    @SuppressLint("MissingPermission")
    private fun mostrar(context: Context, notificacao: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        NotificationManagerCompat.from(context).notify(ID_NOTIFICACAO, notificacao)
    }

    private fun intentAlarme(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, FimDescansoReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun intentAbrirApp(context: Context): PendingIntent {
        val intent = (context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent(context, MainActivity::class.java)).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/** Recebe o alarme do fim do descanso, mesmo com o app fechado. */
class FimDescansoReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        dispararAlerta(app, Armazenamento(app).carregarAlerta())
        if (MainActivity.emPrimeiroPlano) {
            Descanso.cancelarNotificacao(app)
        } else {
            Descanso.mostrarFim(app)
        }
    }
}
