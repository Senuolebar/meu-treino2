package com.yan.meutreino

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Cronômetro de descanso que continua funcionando com o app em segundo plano
 * ou com a tela bloqueada.
 *
 * - Um serviço em primeiro plano (DescansoService) mostra a contagem
 *   regressiva na notificação e avisa no fim.
 * - Um alarme do sistema (FimDescansoReceiver) fica de reserva, caso o
 *   serviço seja interrompido. O aviso nunca toca duas vezes.
 */
object Descanso {
    private const val CANAL_CONTAGEM = "descanso_contagem_v2"
    private const val CANAL_FIM = "descanso_fim"
    const val ID_NOTIFICACAO = 1001
    const val EXTRA_FIM = "fim"
    const val EXTRA_NOME = "nome"

    @Volatile
    private var ultimoAvisado = 0L

    /** Guarda os últimos eventos do descanso para diagnóstico (visível na engrenagem). */
    fun registrar(context: Context, evento: String) {
        try {
            val prefs = context.getSharedPreferences("diagnostico", Context.MODE_PRIVATE)
            val hora = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.ROOT)
                .format(java.util.Date())
            val linhas = (prefs.getString("eventos", "") ?: "").lines().filter { it.isNotBlank() }
            val novas = (linhas + "$hora  $evento").takeLast(15)
            prefs.edit().putString("eventos", novas.joinToString("\n")).apply()
        } catch (e: Exception) {
            // Diagnóstico nunca pode atrapalhar o app.
        }
    }

    fun lerRegistro(context: Context): String =
        context.getSharedPreferences("diagnostico", Context.MODE_PRIVATE)
            .getString("eventos", "") ?: ""

    fun criarCanais(context: Context) {
        val gerenciador = context.getSystemService(NotificationManager::class.java)
        gerenciador.deleteNotificationChannel("descanso_contagem")
        // Importância padrão (sem som): assim o Android não a esconde
        // na tela de bloqueio como faz com notificações "silenciosas".
        val contagem = NotificationChannel(
            CANAL_CONTAGEM, "Contagem do descanso", NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Mostra o tempo de descanso restante"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        // Importância alta: aparece como pop-up no topo da tela.
        // O som e a vibração são feitos pelo próprio app, conforme a configuração.
        val fim = NotificationChannel(
            CANAL_FIM, "Fim do descanso", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Avisa quando o descanso termina"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        gerenciador.createNotificationChannel(contagem)
        gerenciador.createNotificationChannel(fim)
    }

    /** Começa (ou atualiza) o descanso que termina em [fim]. */
    fun agendar(context: Context, fim: Long, nomeExercicio: String) {
        // Reserva: alarme do sistema.
        val alarmes = context.getSystemService(AlarmManager::class.java)
        val pi = intentAlarme(context, fim)
        val podeExato = Build.VERSION.SDK_INT < 31 || alarmes.canScheduleExactAlarms()
        try {
            if (podeExato) {
                // Tipo "despertador": prioridade máxima no sistema.
                alarmes.setAlarmClock(AlarmManager.AlarmClockInfo(fim, intentAbrirApp(context)), pi)
                registrar(context, "Alarme (despertador) agendado")
            } else {
                alarmes.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fim, pi)
                registrar(context, "Alarme comum agendado (sem permissão de alarme exato)")
            }
        } catch (e: Exception) {
            registrar(context, "ERRO ao agendar alarme: ${e.javaClass.simpleName}")
        }

        // Principal: serviço com a contagem na notificação.
        val intent = Intent(context, DescansoService::class.java)
            .putExtra(EXTRA_FIM, fim)
            .putExtra(EXTRA_NOME, nomeExercicio)
        try {
            ContextCompat.startForegroundService(context, intent)
            registrar(context, "Serviço solicitado (${(fim - System.currentTimeMillis()) / 1000}s)")
        } catch (e: Exception) {
            registrar(context, "ERRO ao iniciar serviço: ${e.javaClass.simpleName}")
            // Se o sistema não deixar iniciar o serviço, mostra só a notificação.
            mostrar(context, notificacaoContagem(context, fim, nomeExercicio))
        }
    }

    /** Cancela o descanso (pular descanso, próximo exercício etc.). */
    fun cancelar(context: Context) {
        registrar(context, "Descanso cancelado")
        context.getSystemService(AlarmManager::class.java).cancel(intentAlarme(context, 0L))
        context.stopService(Intent(context, DescansoService::class.java))
        cancelarNotificacao(context)
    }

    fun cancelarNotificacao(context: Context) {
        NotificationManagerCompat.from(context).cancel(ID_NOTIFICACAO)
    }

    /**
     * Toca o aviso (som ou vibração) e, se o app não estiver na tela, mostra o
     * pop-up. Chamado pelo serviço e pelo alarme de reserva: só o primeiro
     * que chegar avisa.
     */
    fun avisarFim(context: Context, fim: Long) {
        synchronized(this) {
            if (fim != 0L && ultimoAvisado == fim) return
            ultimoAvisado = fim
        }
        val atraso = (System.currentTimeMillis() - fim) / 1000
        registrar(context, "AVISO disparado (atraso ${atraso}s, app ${if (MainActivity.emPrimeiroPlano) "aberto" else "fora da tela"})")
        context.getSystemService(AlarmManager::class.java).cancel(intentAlarme(context, 0L))
        dispararAlerta(context, Armazenamento(context).carregarAlerta())
        if (MainActivity.emPrimeiroPlano) {
            cancelarNotificacao(context)
        } else {
            mostrarFim(context)
        }
    }

    fun notificacaoContagem(context: Context, fim: Long, nomeExercicio: String): Notification =
        NotificationCompat.Builder(context, CANAL_CONTAGEM)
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
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(intentAbrirApp(context))
            .build()

    private fun mostrarFim(context: Context) {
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
    private fun mostrar(context: Context, notificacao: Notification) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        NotificationManagerCompat.from(context).notify(ID_NOTIFICACAO, notificacao)
    }

    private fun intentAlarme(context: Context, fim: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, FimDescansoReceiver::class.java).putExtra(EXTRA_FIM, fim),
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

/** Serviço que mantém a contagem do descanso viva com o app em segundo plano. */
class DescansoService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var fim = 0L
    private var wakeLock: PowerManager.WakeLock? = null
    private val terminarRunnable = Runnable { terminar() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        fim = intent?.getLongExtra(Descanso.EXTRA_FIM, 0L) ?: 0L
        val nome = intent?.getStringExtra(Descanso.EXTRA_NOME) ?: ""
        val notificacao = Descanso.notificacaoContagem(this, fim, nome)
        Descanso.registrar(this, "Serviço iniciou")
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(
                    Descanso.ID_NOTIFICACAO,
                    notificacao,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(Descanso.ID_NOTIFICACAO, notificacao)
            }
        } catch (e: Exception) {
            Descanso.registrar(this, "ERRO no serviço (startForeground): ${e.javaClass.simpleName}")
            stopSelf()
            return START_NOT_STICKY
        }

        val restante = fim - System.currentTimeMillis()
        if (restante <= 0) {
            terminar()
            return START_NOT_STICKY
        }

        // Mantém o processador acordado até o fim do descanso (tela bloqueada).
        liberarWakeLock()
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MeuTreino:descanso")
            .apply { acquire(restante + 15_000L) }

        handler.removeCallbacks(terminarRunnable)
        handler.postDelayed(terminarRunnable, restante)
        return START_NOT_STICKY
    }

    private fun terminar() {
        handler.removeCallbacks(terminarRunnable)
        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        Descanso.avisarFim(applicationContext, fim)
        liberarWakeLock()
        stopSelf()
    }

    private fun liberarWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    override fun onDestroy() {
        if (fim > System.currentTimeMillis() + 1000) {
            Descanso.registrar(this, "Serviço encerrado antes do fim")
        }
        handler.removeCallbacks(terminarRunnable)
        liberarWakeLock()
        super.onDestroy()
    }
}

/** Alarme de reserva do fim do descanso. */
class FimDescansoReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val fim = intent.getLongExtra(Descanso.EXTRA_FIM, 0L)
        Descanso.registrar(app, "Alarme de reserva recebido")
        app.stopService(Intent(app, DescansoService::class.java))
        Descanso.avisarFim(app, fim)
    }
}
