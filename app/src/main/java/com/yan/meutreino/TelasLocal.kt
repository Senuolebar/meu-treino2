package com.yan.meutreino

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

// ---------- Tela inicial: academia ou casa ----------

@Composable
fun TelaInicio(
    treinos: Map<Local, List<Treino>>,
    alerta: TipoAlerta,
    onAbrir: (Local) -> Unit,
    onAlterarAlerta: (TipoAlerta) -> Unit,
    onTestarAlerta: (TipoAlerta) -> Unit
) {
    var mostrarConfig by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Cabecalho("Meu Treino") {
            IconButton(onClick = { mostrarConfig = true }) {
                Icon(Icons.Filled.Settings, contentDescription = "Configurações")
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AvisoNotificacoes()
            Local.values().forEach { local ->
                val n = treinos[local]?.size ?: 0
                Card(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onAbrir(local) }
                ) {
                    Row(
                        Modifier.padding(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(local.icone, fontSize = 40.sp)
                        Spacer(Modifier.width(20.dp))
                        Column {
                            Text(
                                local.titulo,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                when (n) {
                                    0 -> "Nenhum treino ainda"
                                    1 -> "1 treino"
                                    else -> "$n treinos"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Text(
            "Versão ${BuildConfig.VERSION_NAME}",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (mostrarConfig) {
        DialogoConfig(
            alerta = alerta,
            onAlterar = onAlterarAlerta,
            onTestar = onTestarAlerta,
            onFechar = { mostrarConfig = false }
        )
    }
}

@Composable
fun DialogoConfig(
    alerta: TipoAlerta,
    onAlterar: (TipoAlerta) -> Unit,
    onTestar: (TipoAlerta) -> Unit,
    onFechar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text("Fim do descanso") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val opcoes = listOf(
                    TipoAlerta.SOM to "Tocar som",
                    TipoAlerta.VIBRAR to "Apenas vibrar"
                )
                opcoes.forEach { (tipo, rotulo) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = alerta == tipo, onClick = { onAlterar(tipo) })
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = alerta == tipo, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(rotulo)
                    }
                }
                TextButton(onClick = { onTestar(alerta) }) { Text("Testar") }
                Spacer(Modifier.height(8.dp))
                SecaoNotificacoes()
                Spacer(Modifier.height(8.dp))
                SecaoDiagnostico()
            }
        },
        confirmButton = {
            TextButton(onClick = onFechar) { Text("OK") }
        }
    )
}

// ---------- Lista de treinos de um local ----------

@Composable
fun TelaLocal(
    local: Local,
    treinos: List<Treino>,
    onVoltar: () -> Unit,
    onAbrir: (Long) -> Unit,
    concluidos: Set<Long>,
    onAdicionar: (String) -> Unit,
    onRenomear: (Long, String) -> Unit,
    onExcluir: (Long) -> Unit,
    onReordenar: (List<Treino>) -> Unit
) {
    var criando by remember { mutableStateOf(false) }
    var renomeando by remember { mutableStateOf<Treino?>(null) }
    var excluindo by remember { mutableStateOf<Treino?>(null) }

    Column(Modifier.fillMaxSize()) {
        Cabecalho(local.titulo, onVoltar)

        if (treinos.isEmpty()) {
            Text(
                "Nenhum treino ainda. Toque em \"Adicionar treino\" para criar o primeiro.",
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            if (treinos.size > 1) {
                Text(
                    "Segure um treino e arraste para mudar a ordem.",
                    modifier = Modifier.padding(horizontal = 24.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ListaReordenavel(
                itens = treinos,
                chave = { it.id },
                onReordenar = onReordenar,
                modifier = Modifier.weight(1f)
            ) { treino, arrastando ->
                val concluido = treino.id in concluidos
                val cores = when {
                    arrastando -> CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                    concluido -> CardDefaults.cardColors(
                        containerColor = androidx.compose.ui.graphics.Color(0xFF1E3A2A)
                    )
                    else -> CardDefaults.cardColors()
                }
                Card(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onAbrir(treino.id) },
                    colors = cores,
                    elevation = CardDefaults.cardElevation(
                        defaultElevation = if (arrastando) 8.dp else 1.dp
                    )
                ) {
                    Row(
                        Modifier.padding(start = 12.dp, top = 16.dp, bottom = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Menu,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                treino.nome,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            val n = treino.exercicios.size
                            Text(
                                when {
                                    concluido -> "✓ Concluído"
                                    n == 0 -> "Sem exercícios – toque para montar"
                                    n == 1 -> "1 exercício"
                                    else -> "$n exercícios"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { renomeando = treino }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Renomear")
                        }
                        IconButton(onClick = { excluindo = treino }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Excluir")
                        }
                    }
                }
            }
        }

        Button(
            onClick = { criando = true },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .height(56.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Adicionar treino", fontSize = 18.sp)
        }
    }

    if (criando) {
        DialogoTexto(
            titulo = "Novo treino",
            rotulo = "Nome (ex.: Peito, Pernas)",
            inicial = "",
            onConfirmar = {
                onAdicionar(it)
                criando = false
            },
            onCancelar = { criando = false }
        )
    }

    val tRenomear = renomeando
    if (tRenomear != null) {
        DialogoTexto(
            titulo = "Renomear treino",
            rotulo = "Nome do treino",
            inicial = tRenomear.nome,
            onConfirmar = {
                onRenomear(tRenomear.id, it)
                renomeando = null
            },
            onCancelar = { renomeando = null }
        )
    }

    val tExcluir = excluindo
    if (tExcluir != null) {
        AlertDialog(
            onDismissRequest = { excluindo = null },
            title = { Text("Excluir treino?") },
            text = { Text("\"${tExcluir.nome}\" e todos os seus exercícios serão apagados.") },
            confirmButton = {
                TextButton(onClick = {
                    onExcluir(tExcluir.id)
                    excluindo = null
                }) { Text("Excluir") }
            },
            dismissButton = {
                TextButton(onClick = { excluindo = null }) { Text("Cancelar") }
            }
        )
    }
}

/**
 * Lista em que o usuário segura um item e arrasta para cima ou para baixo
 * para mudar a ordem. A nova ordem é entregue em onReordenar ao soltar.
 */
@Composable
fun <T> ListaReordenavel(
    itens: List<T>,
    chave: (T) -> Long,
    onReordenar: (List<T>) -> Unit,
    modifier: Modifier = Modifier,
    conteudo: @Composable (T, Boolean) -> Unit
) {
    var lista by remember(itens) { mutableStateOf(itens) }
    var arrastandoId by remember { mutableStateOf<Long?>(null) }
    var deslocamento by remember { mutableStateOf(0f) }
    // Posição (topo) e altura de cada item, em pixels, dentro da lista.
    val posicoes = remember { mutableMapOf<Long, Pair<Float, Int>>() }
    val espacoPx = with(LocalDensity.current) { 12.dp.toPx() }
    val haptic = LocalHapticFeedback.current
    val onReordenarAtual by rememberUpdatedState(onReordenar)

    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .pointerInput(itens) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { pos ->
                        val alvo = lista.firstOrNull { t ->
                            val p = posicoes[chave(t)]
                            p != null && pos.y >= p.first && pos.y <= p.first + p.second
                        }
                        if (alvo != null) {
                            arrastandoId = chave(alvo)
                            deslocamento = 0f
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    },
                    onDrag = arrastar@{ change, delta ->
                        val id = arrastandoId ?: return@arrastar
                        change.consume()
                        deslocamento += delta.y
                        val i = lista.indexOfFirst { chave(it) == id }
                        if (i < 0) return@arrastar
                        if (deslocamento > 0 && i < lista.lastIndex) {
                            val h = (posicoes[chave(lista[i + 1])]?.second ?: 0) + espacoPx
                            if (deslocamento > h / 2) {
                                lista = lista.toMutableList().also { it.add(i + 1, it.removeAt(i)) }
                                deslocamento -= h
                            }
                        } else if (deslocamento < 0 && i > 0) {
                            val h = (posicoes[chave(lista[i - 1])]?.second ?: 0) + espacoPx
                            if (-deslocamento > h / 2) {
                                lista = lista.toMutableList().also { it.add(i - 1, it.removeAt(i)) }
                                deslocamento += h
                            }
                        }
                    },
                    onDragEnd = {
                        if (arrastandoId != null) {
                            arrastandoId = null
                            deslocamento = 0f
                            onReordenarAtual(lista)
                        }
                    },
                    onDragCancel = {
                        if (arrastandoId != null) {
                            arrastandoId = null
                            deslocamento = 0f
                            onReordenarAtual(lista)
                        }
                    }
                )
            }
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(0.dp))
        lista.forEach { item ->
            val k = chave(item)
            key(k) {
                val arrastando = k == arrastandoId
                Box(
                    Modifier
                        .zIndex(if (arrastando) 1f else 0f)
                        .onGloballyPositioned { c ->
                            posicoes[k] = c.positionInParent().y to c.size.height
                        }
                        .graphicsLayer {
                            translationY = if (arrastando) deslocamento else 0f
                            val escala = if (arrastando) 1.03f else 1f
                            scaleX = escala
                            scaleY = escala
                        }
                ) {
                    conteudo(item, arrastando)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

// ---------- Aviso de notificações desativadas ----------

fun notificacoesAtivas(context: Context): Boolean {
    val ativadas = NotificationManagerCompat.from(context).areNotificationsEnabled()
    val permissao = Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED
    return ativadas && permissao
}

private fun abrirConfiguracoesNotificacao(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        val detalhes = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(detalhes)
        } catch (e2: Exception) {
            // Nada a fazer.
        }
    }
}

/**
 * Mostra um aviso quando as notificações estão desligadas, com um botão que
 * pede a permissão e, se o celular bloquear o pedido, abre as configurações.
 */
@Composable
fun AvisoNotificacoes() {
    val context = LocalContext.current
    var ativas by remember { mutableStateOf(notificacoesAtivas(context)) }

    // Confere de novo sempre que o usuário volta para o app.
    val dono = LocalLifecycleOwner.current
    DisposableEffect(dono) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) ativas = notificacoesAtivas(context)
        }
        dono.lifecycle.addObserver(observador)
        onDispose { dono.lifecycle.removeObserver(observador) }
    }

    val pedirPermissao = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedida ->
        ativas = notificacoesAtivas(context)
        if (!concedida || !ativas) abrirConfiguracoesNotificacao(context)
    }

    if (ativas) return

    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "⚠️ Notificações desativadas",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Sem elas, a contagem do descanso não aparece fora do app nem na tela de bloqueio.",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = {
                if (Build.VERSION.SDK_INT >= 33) {
                    pedirPermissao.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    abrirConfiguracoesNotificacao(context)
                }
            }) {
                Text("Ativar notificações")
            }
        }
    }
}

/** Status das notificações + botão para ativar (fica dentro da engrenagem). */
@Composable
fun SecaoNotificacoes() {
    val context = LocalContext.current
    var ativas by remember { mutableStateOf(notificacoesAtivas(context)) }
    val dono = LocalLifecycleOwner.current
    DisposableEffect(dono) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) ativas = notificacoesAtivas(context)
        }
        dono.lifecycle.addObserver(observador)
        onDispose { dono.lifecycle.removeObserver(observador) }
    }
    val pedirPermissao = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedida ->
        ativas = notificacoesAtivas(context)
        if (!concedida || !ativas) abrirConfiguracoesNotificacao(context)
    }

    Text("Notificações", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Text(
        if (ativas) "✅ Ativadas" else "⚠️ Desativadas",
        style = MaterialTheme.typography.bodyMedium
    )
    TextButton(onClick = {
        if (!ativas && Build.VERSION.SDK_INT >= 33) {
            pedirPermissao.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            abrirConfiguracoesNotificacao(context)
        }
    }) {
        Text(if (ativas) "Abrir configurações" else "Ativar notificações")
    }
}

/** Últimos eventos do cronômetro de descanso, para encontrar problemas. */
@Composable
fun SecaoDiagnostico() {
    val context = LocalContext.current
    var aberto by remember { mutableStateOf(false) }
    TextButton(onClick = { aberto = !aberto }) {
        Text(if (aberto) "Ocultar diagnóstico" else "Ver diagnóstico do descanso")
    }
    if (aberto) {
        val texto = Descanso.lerRegistro(context).ifBlank { "Nenhum evento ainda." }
        Text(
            texto,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
        )
    }
}
