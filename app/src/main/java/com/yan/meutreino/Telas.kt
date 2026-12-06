package com.yan.meutreino

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.clickable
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

// ---------- Tela inicial: os 7 treinos ----------

@Composable
fun TelaInicio(
    treinos: List<Treino>,
    alerta: TipoAlerta,
    onAbrir: (Int) -> Unit,
    onRenomear: (Int, String) -> Unit,
    onAlterarAlerta: (TipoAlerta) -> Unit,
    onTestarAlerta: (TipoAlerta) -> Unit
) {
    var renomeando by remember { mutableStateOf<Int?>(null) }
    var mostrarConfig by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Cabecalho("Meus treinos") {
            IconButton(onClick = { mostrarConfig = true }) {
                Icon(Icons.Filled.Settings, contentDescription = "Configurações")
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(treinos) { i, treino ->
                Card(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onAbrir(i) }
                ) {
                    Row(
                        Modifier.padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                treino.nome,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            val n = treino.exercicios.size
                            Text(
                                when (n) {
                                    0 -> "Vazio – toque para montar"
                                    1 -> "1 exercício"
                                    else -> "$n exercícios"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { renomeando = i }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Renomear")
                        }
                    }
                }
            }
        }
    }

    val indiceRenomear = renomeando
    if (indiceRenomear != null) {
        DialogoTexto(
            titulo = "Renomear treino",
            rotulo = "Grupo muscular (ex.: Peito)",
            inicial = treinos[indiceRenomear].nome,
            onConfirmar = {
                onRenomear(indiceRenomear, it)
                renomeando = null
            },
            onCancelar = { renomeando = null }
        )
    }

    if (mostrarConfig) {
        AlertDialog(
            onDismissRequest = { mostrarConfig = false },
            title = { Text("Fim do descanso") },
            text = {
                Column {
                    val opcoes = listOf(
                        TipoAlerta.SOM to "Tocar som",
                        TipoAlerta.VIBRAR to "Apenas vibrar"
                    )
                    opcoes.forEach { (tipo, rotulo) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .selectable(selected = alerta == tipo, onClick = { onAlterarAlerta(tipo) })
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = alerta == tipo, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(rotulo)
                        }
                    }
                    TextButton(onClick = { onTestarAlerta(alerta) }) { Text("Testar") }
                }
            },
            confirmButton = {
                TextButton(onClick = { mostrarConfig = false }) { Text("OK") }
            }
        )
    }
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
    onReiniciar: () -> Unit
) {
    var criando by remember { mutableStateOf(false) }
    var editando by remember { mutableStateOf<Exercicio?>(null) }
    var excluindo by remember { mutableStateOf<Exercicio?>(null) }
    val temProgresso = treino.exercicios.any { (progresso[it.id] ?: 0) > 0 }

    Column(Modifier.fillMaxSize()) {
        Cabecalho(treino.nome, onVoltar)
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (treino.exercicios.isEmpty()) {
                item {
                    Text(
                        "Nenhum exercício ainda. Toque em \"Adicionar exercício\".",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(treino.exercicios, key = { it.id }) { ex ->
                val feitas = progresso[ex.id] ?: 0
                val concluido = feitas >= ex.series
                val cores = if (concluido) {
                    CardDefaults.cardColors(containerColor = Color(0xFF1E3A2A))
                } else {
                    CardDefaults.cardColors()
                }
                Card(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onAbrirExercicio(ex.id) },
                    colors = cores
                ) {
                    Row(
                        Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                ex.nome,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${ex.series} séries × ${ex.repeticoes} reps · descanso ${formatarTempo(ex.descansoSeg.toLong())}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (concluido) {
                                Text("✓ Concluído", color = Verde, fontWeight = FontWeight.Bold)
                            } else if (feitas > 0) {
                                Text(
                                    "$feitas de ${ex.series} séries feitas",
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(onClick = { editando = ex }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Editar")
                        }
                        IconButton(onClick = { excluindo = ex }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Excluir")
                        }
                    }
                }
            }
            if (temProgresso) {
                item {
                    TextButton(onClick = onReiniciar) { Text("Zerar progresso de hoje") }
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
            Text("Adicionar exercício", fontSize = 18.sp)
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

    val s = series.toIntOrNull()
    val r = reps.toIntOrNull()
    val d = descanso.toIntOrNull()
    val valido = nome.isNotBlank() &&
        s != null && s in 1..99 &&
        r != null && r in 1..999 &&
        d != null && d in 0..3600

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
            }
        },
        confirmButton = {
            TextButton(
                enabled = valido,
                onClick = {
                    if (s != null && r != null && d != null) {
                        onSalvar(
                            Exercicio(
                                id = inicial?.id ?: System.currentTimeMillis(),
                                nome = nome.trim(),
                                series = s,
                                repeticoes = r,
                                descansoSeg = d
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

@Composable
fun TelaExecucao(
    exercicio: Exercicio,
    seriesFeitas: Int,
    fimDescanso: Long?,
    onVoltar: () -> Unit,
    onConcluirSerie: () -> Unit,
    onMais30: () -> Unit,
    onPular: () -> Unit,
    onAlterarDescanso: (Int) -> Unit,
    onRefazer: () -> Unit
) {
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

    Column(Modifier.fillMaxSize()) {
        Cabecalho(exercicio.nome, onVoltar)
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "${exercicio.repeticoes} repetições por série",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))

            if (restantes > 0) {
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

            if (restantes > 0) {
                Button(
                    onClick = onConcluirSerie,
                    enabled = !descansando,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                ) {
                    Text("Concluir série", fontSize = 22.sp)
                }
            } else {
                OutlinedButton(onClick = onRefazer, modifier = Modifier.fillMaxWidth()) {
                    Text("Refazer exercício")
                }
                Spacer(Modifier.height(8.dp))
                Button(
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
}
