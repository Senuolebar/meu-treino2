package com.yan.meutreino

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// ---------- Componentes comuns ----------

@Composable
fun Cabecalho(
    titulo: String,
    onVoltar: (() -> Unit)? = null,
    acoes: @Composable RowScope.() -> Unit = {}
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onVoltar != null) {
            IconButton(onClick = onVoltar) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
            }
        } else {
            Spacer(Modifier.width(8.dp))
        }
        Text(
            titulo,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        acoes()
    }
}

@Composable
fun DialogoTexto(
    titulo: String,
    rotulo: String,
    inicial: String,
    onConfirmar: (String) -> Unit,
    onCancelar: () -> Unit
) {
    var texto by remember { mutableStateOf(inicial) }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo) },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it.take(40) },
                label = { Text(rotulo) },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirmar(texto.trim()) }, enabled = texto.isNotBlank()) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) { Text("Cancelar") }
        }
    )
}

@Composable
fun CampoNumero(rotulo: String, valor: String, onValor: (String) -> Unit) {
    OutlinedTextField(
        value = valor,
        onValueChange = { novo -> onValor(novo.filter { it.isDigit() }.take(4)) },
        label = { Text(rotulo) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}

// ---------- Tela de um treino: lista de exercícios ----------

@Composable
fun TelaTreino(
    treino: Treino,
    progresso: Map<Long, Int>,
    onVoltar: () -> Unit,
    onAbrirExercicio: (Long) -> Unit,
    onSalvarExercicio: (Exercicio) -> Unit,
    onExcluirExercicio: (Long) -> Unit,
    onReordenar: (List<Exercicio>) -> Unit,
    onIniciar: () -> Unit,
    onReiniciar: () -> Unit
) {
    var criando by remember { mutableStateOf(false) }
    var editando by remember { mutableStateOf<Exercicio?>(null) }
    var excluindo by remember { mutableStateOf<Exercicio?>(null) }
    val temProgresso = treino.exercicios.any { (progresso[it.id] ?: 0) > 0 }

    Column(Modifier.fillMaxSize()) {
        Cabecalho(treino.nome, onVoltar)

        if (treino.exercicios.isEmpty()) {
            Text(
                "Nenhum exercício ainda. Toque em \"Adicionar exercício\".",
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            if (treino.exercicios.size > 1) {
                Text(
                    "Segure um exercício e arraste para mudar a ordem.",
                    modifier = Modifier.padding(horizontal = 24.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ListaReordenavel(
                itens = treino.exercicios,
                chave = { it.id },
                onReordenar = onReordenar,
                modifier = Modifier.weight(1f)
            ) { ex, arrastando ->
                val feitas = progresso[ex.id] ?: 0
                val concluido = feitas >= ex.series
                val cores = when {
                    arrastando -> CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                    concluido -> CardDefaults.cardColors(containerColor = Color(0xFF1E3A2A))
                    else -> CardDefaults.cardColors()
                }
                Card(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onAbrirExercicio(ex.id) },
                    colors = cores,
                    elevation = CardDefaults.cardElevation(
                        defaultElevation = if (arrastando) 8.dp else 1.dp
                    )
                ) {
                    // Altura fixa: todas as caixinhas com o mesmo tamanho.
                    Row(
                        Modifier
                            .height(64.dp)
                            .padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            ex.nome,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = { editando = ex }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Editar")
                        }
                        IconButton(onClick = { excluindo = ex }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Excluir")
                        }
                    }
                }
            }
        }

        if (temProgresso) {
            TextButton(
                onClick = onReiniciar,
                modifier = Modifier.padding(horizontal = 8.dp)
            ) { Text("Zerar progresso deste treino") }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (treino.exercicios.isNotEmpty()) {
                Button(
                    onClick = onIniciar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                ) {
                    Text("▶  Iniciar treino", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
            OutlinedButton(
                onClick = { criando = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Adicionar exercício", fontSize = 16.sp)
            }
        }
    }

    if (criando) {
        DialogoExercicio(
            inicial = null,
            onSalvar = {
                onSalvarExercicio(it)
                criando = false
            },
            onCancelar = { criando = false }
        )
    }

    val exEditar = editando
    if (exEditar != null) {
        DialogoExercicio(
            inicial = exEditar,
            onSalvar = {
                onSalvarExercicio(it)
                editando = null
            },
            onCancelar = { editando = null }
        )
    }

    val exExcluir = excluindo
    if (exExcluir != null) {
        AlertDialog(
            onDismissRequest = { excluindo = null },
            title = { Text("Excluir exercício?") },
            text = { Text("\"${exExcluir.nome}\" será removido deste treino.") },
            confirmButton = {
                TextButton(onClick = {
                    onExcluirExercicio(exExcluir.id)
                    excluindo = null
                }) { Text("Excluir") }
            },
            dismissButton = {
                TextButton(onClick = { excluindo = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
fun DialogoExercicio(
    inicial: Exercicio?,
    onSalvar: (Exercicio) -> Unit,
    onCancelar: () -> Unit
) {
    var nome by remember { mutableStateOf(inicial?.nome ?: "") }
    var series by remember { mutableStateOf(inicial?.series?.toString() ?: "4") }
    var reps by remember { mutableStateOf(inicial?.repeticoes?.toString() ?: "12") }
    var descanso by remember { mutableStateOf(inicial?.descansoSeg?.toString() ?: "60") }
    var peso by remember {
        mutableStateOf(
            inicial?.pesoKg?.takeIf { it > 0 }?.let { formatarPeso(it).removeSuffix(" kg") } ?: ""
        )
    }

    val s = series.toIntOrNull()
    val r = reps.toIntOrNull()
    val d = descanso.toIntOrNull()
    val kg = if (peso.isBlank()) 0.0 else lerPeso(peso)
    val valido = nome.isNotBlank() &&
        s != null && s in 1..99 &&
        r != null && r in 1..999 &&
        d != null && d in 0..3600 &&
        kg != null && kg >= 0.0 && kg <= 2000.0

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(if (inicial == null) "Novo exercício" else "Editar exercício") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it.take(40) },
                    label = { Text("Exercício (ex.: Supino reto)") },
                    singleLine = true
                )
                CampoNumero("Séries", series) { series = it }
                CampoNumero("Repetições", reps) { reps = it }
                CampoNumero("Descanso (segundos)", descanso) { descanso = it }
                OutlinedTextField(
                    value = peso,
                    onValueChange = { novo ->
                        peso = novo.filter { it.isDigit() || it == ',' || it == '.' }.take(6)
                    },
                    label = { Text("Carga em kg (opcional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valido,
                onClick = {
                    if (s != null && r != null && d != null && kg != null) {
                        onSalvar(
                            Exercicio(
                                id = inicial?.id ?: System.currentTimeMillis(),
                                nome = nome.trim(),
                                series = s,
                                repeticoes = r,
                                descansoSeg = d,
                                pesoKg = kg
                            )
                        )
                    }
                }
            ) { Text("Salvar") }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) { Text("Cancelar") }
        }
    )
}

// ---------- Tela de execução: séries e descanso ----------

/** Informações quando o exercício faz parte de um treino iniciado em sequência. */
data class InfoSequencia(
    val posicao: Int,
    val total: Int,
    val nomeTreino: String,
    /** Próximo exercício pendente na ordem da lista (volta ao início). */
    val proximo: Exercicio?,
    /** Exercícios do treino ainda não concluídos (sem o atual). */
    val pendentes: List<Exercicio>
)

@Composable
fun TelaExecucao(
    exercicio: Exercicio,
    seriesFeitas: Int,
    fimDescanso: Long?,
    sequencia: InfoSequencia,
    onVoltar: () -> Unit,
    onConcluirSerie: () -> Unit,
    onMais30: () -> Unit,
    onPular: () -> Unit,
    onAlterarDescanso: (Int) -> Unit,
    onAlterarPeso: (Double) -> Unit,
    onRefazer: () -> Unit,
    onIrPara: (Long) -> Unit
) {
    var editandoPeso by remember { mutableStateOf(false) }
    var escolhendo by remember { mutableStateOf(false) }
    // Mantém a tela acesa enquanto o usuário está treinando.
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val janela = (context as? Activity)?.window
        janela?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { janela?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // Relógio que atualiza o cronômetro na tela.
    var agora by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(fimDescanso) {
        if (fimDescanso != null) {
            while (true) {
                agora = System.currentTimeMillis()
                delay(250)
            }
        }
    }

    val restantes = (exercicio.series - seriesFeitas).coerceAtLeast(0)
    val descansando = fimDescanso != null
    val instante = maxOf(agora, System.currentTimeMillis())
    val segDescanso = if (fimDescanso != null) {
        ((fimDescanso - instante + 999) / 1000).coerceAtLeast(0)
    } else {
        0L
    }
    val treinoFinalizado = sequencia.proximo == null && restantes == 0 && !descansando

    Column(Modifier.fillMaxSize()) {
        Cabecalho(exercicio.nome, onVoltar)
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            run {
                Text(
                    "${sequencia.nomeTreino} · exercício ${sequencia.posicao} de ${sequencia.total}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
            }
            Text(
                "${exercicio.repeticoes} repetições por série",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!treinoFinalizado) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = {
                        onAlterarPeso((exercicio.pesoKg - 1.0).coerceAtLeast(0.0))
                    }) { Text("−1") }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        if (exercicio.pesoKg > 0) "🏋️ ${formatarPeso(exercicio.pesoKg)}" else "🏋️ Sem carga",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { editandoPeso = true }
                    )
                    Spacer(Modifier.width(12.dp))
                    OutlinedButton(onClick = {
                        onAlterarPeso((exercicio.pesoKg + 1.0).coerceAtMost(2000.0))
                    }) { Text("+1") }
                }
                Text(
                    "Toque na carga para digitar o valor",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(16.dp))

            if (treinoFinalizado) {
                Spacer(Modifier.height(32.dp))
                Text("🏆", fontSize = 72.sp)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Treino ${sequencia.nomeTreino} finalizado!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Verde,
                    textAlign = TextAlign.Center
                )
            } else if (restantes > 0) {
                Text("Séries restantes", style = MaterialTheme.typography.titleLarge)
                Text(
                    "$restantes",
                    fontSize = 120.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "de ${exercicio.series}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Spacer(Modifier.height(24.dp))
                Text(
                    "Exercício concluído! 💪",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Verde,
                    textAlign = TextAlign.Center
                )
                val proximo = sequencia.proximo
                if (proximo != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Próximo: ${proximo.nome}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            if (descansando) {
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Descanso", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                formatarTempo(segDescanso),
                                fontSize = 64.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(16.dp))
                            FilledTonalButton(onClick = onMais30) {
                                Text("+30 s", fontSize = 18.sp)
                            }
                        }
                        TextButton(onClick = onPular) { Text("Pular descanso") }
                    }
                }
            } else if (restantes > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Descanso: ${formatarTempo(exercicio.descansoSeg.toLong())}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        onAlterarDescanso((exercicio.descansoSeg - 15).coerceAtLeast(0))
                    }) { Text("−15 s") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = {
                        onAlterarDescanso((exercicio.descansoSeg + 15).coerceAtMost(3600))
                    }) { Text("+15 s") }
                }
            }

            Spacer(Modifier.weight(1f))

            when {
                restantes > 0 -> Button(
                    onClick = onConcluirSerie,
                    enabled = !descansando,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                ) {
                    Text("Concluir série", fontSize = 22.sp)
                }

                descansando -> {
                    // Última série feita: aguarda o fim do descanso.
                }

                sequencia.proximo != null -> {
                    val proximo = sequencia.proximo!!
                    Button(
                        onClick = { onIrPara(proximo.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                    ) {
                        Text("Próximo exercício  ▶", fontSize = 22.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { escolhendo = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Text("Escolher outro exercício", fontSize = 18.sp)
                    }
                }

                else -> Button(
                    onClick = onVoltar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                ) {
                    Text("Voltar ao treino", fontSize = 20.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (escolhendo) {
        AlertDialog(
            onDismissRequest = { escolhendo = false },
            title = { Text("Escolher exercício") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    sequencia.pendentes.forEach { ex ->
                        Card(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    escolhendo = false
                                    onIrPara(ex.id)
                                }
                        ) {
                            Text(
                                ex.nome,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { escolhendo = false }) { Text("Cancelar") }
            }
        )
    }

    if (editandoPeso) {
        var texto by remember {
            mutableStateOf(
                if (exercicio.pesoKg > 0) formatarPeso(exercicio.pesoKg).removeSuffix(" kg") else ""
            )
        }
        val valor = if (texto.isBlank()) 0.0 else lerPeso(texto)
        AlertDialog(
            onDismissRequest = { editandoPeso = false },
            title = { Text("Carga (kg)") },
            text = {
                OutlinedTextField(
                    value = texto,
                    onValueChange = { novo ->
                        texto = novo.filter { it.isDigit() || it == ',' || it == '.' }.take(6)
                    },
                    label = { Text("Ex.: 22,5") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            },
            confirmButton = {
                TextButton(
                    enabled = valor != null && valor in 0.0..2000.0,
                    onClick = {
                        if (valor != null) onAlterarPeso(valor)
                        editandoPeso = false
                    }
                ) { Text("Salvar") }
            },
            dismissButton = {
                TextButton(onClick = { editandoPeso = false }) { Text("Cancelar") }
            }
        )
    }
}
