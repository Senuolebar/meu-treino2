package com.yan.meutreino

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val armazenamento = Armazenamento(this)
        setContent {
            MaterialTheme(colorScheme = coresDoApp) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    App(armazenamento)
                }
            }
        }
    }
}

val Laranja = Color(0xFFFF8A3D)
val Verde = Color(0xFF6FD08C)

private val coresDoApp = darkColorScheme(
    primary = Laranja,
    onPrimary = Color.Black,
    secondaryContainer = Color(0xFF3A2A1E),
    onSecondaryContainer = Color(0xFFFFD9C2),
    background = Color(0xFF121212),
    surface = Color(0xFF121212)
)

sealed class Tela {
    object Inicio : Tela()
    data class Lista(val local: Local) : Tela()
    data class Treinar(val local: Local, val idTreino: Long) : Tela()
    data class Executar(
        val local: Local,
        val idTreino: Long,
        val idExercicio: Long,
        val sequencia: Boolean = false
    ) : Tela()
}

@Composable
fun App(armazenamento: Armazenamento) {
    val context = LocalContext.current
    var treinos by remember {
        mutableStateOf(Local.values().associateWith { armazenamento.carregarTreinos(it) })
    }
    var alerta by remember { mutableStateOf(armazenamento.carregarAlerta()) }
    var tela by remember { mutableStateOf<Tela>(Tela.Inicio) }
    // Séries já feitas por exercício (vale para a sessão de hoje).
    var progresso by remember { mutableStateOf(mapOf<Long, Int>()) }
    // Momento em que o descanso termina (null = sem descanso em andamento).
    var fimDescanso by remember { mutableStateOf<Long?>(null) }
    val alertaAtual by rememberUpdatedState(alerta)

    // Dispara o som/vibração no fim do descanso, mesmo se o usuário mudar de tela.
    LaunchedEffect(fimDescanso) {
        val fim = fimDescanso ?: return@LaunchedEffect
        val espera = fim - System.currentTimeMillis()
        if (espera > 0) delay(espera)
        dispararAlerta(context, alertaAtual)
        fimDescanso = null
    }

    fun salvarLista(local: Local, lista: List<Treino>) {
        treinos = treinos + (local to lista)
        armazenamento.salvarTreinos(local, lista)
    }

    fun salvarTreino(local: Local, novo: Treino) {
        salvarLista(local, treinos.getValue(local).map { if (it.id == novo.id) novo else it })
    }

    when (val atual = tela) {
        is Tela.Inicio -> TelaInicio(
            treinos = treinos,
            alerta = alerta,
            onAbrir = { tela = Tela.Lista(it) },
            onAlterarAlerta = {
                alerta = it
                armazenamento.salvarAlerta(it)
            },
            onTestarAlerta = { dispararAlerta(context, it) }
        )

        is Tela.Lista -> {
            BackHandler { tela = Tela.Inicio }
            val local = atual.local
            val lista = treinos.getValue(local)
            TelaLocal(
                local = local,
                treinos = lista,
                onVoltar = { tela = Tela.Inicio },
                onAbrir = { id -> tela = Tela.Treinar(local, id) },
                onAdicionar = { nome ->
                    salvarLista(local, treinos.getValue(local) + Treino(System.currentTimeMillis(), nome))
                },
                onRenomear = { id, nome ->
                    salvarLista(local, treinos.getValue(local).map { if (it.id == id) it.copy(nome = nome) else it })
                },
                onExcluir = { id ->
                    val removido = treinos.getValue(local).firstOrNull { it.id == id }
                    salvarLista(local, treinos.getValue(local).filter { it.id != id })
                    if (removido != null) {
                        progresso = progresso - removido.exercicios.map { it.id }.toSet()
                    }
                },
                onReordenar = { nova -> salvarLista(local, nova) }
            )
        }

        is Tela.Treinar -> {
            val local = atual.local
            val voltar: () -> Unit = { tela = Tela.Lista(local) }
            BackHandler { voltar() }
            val treino = treinos.getValue(local).firstOrNull { it.id == atual.idTreino }
            if (treino == null) {
                LaunchedEffect(Unit) { voltar() }
            } else {
                TelaTreino(
                    treino = treino,
                    progresso = progresso,
                    onVoltar = voltar,
                    onAbrirExercicio = { id -> tela = Tela.Executar(local, treino.id, id) },
                    onSalvarExercicio = { ex ->
                        val existe = treino.exercicios.any { it.id == ex.id }
                        val novos = if (existe) {
                            treino.exercicios.map { if (it.id == ex.id) ex else it }
                        } else {
                            treino.exercicios + ex
                        }
                        salvarTreino(local, treino.copy(exercicios = novos))
                    },
                    onExcluirExercicio = { id ->
                        salvarTreino(local, treino.copy(exercicios = treino.exercicios.filter { it.id != id }))
                        progresso = progresso - id
                    },
                    onReordenar = { nova -> salvarTreino(local, treino.copy(exercicios = nova)) },
                    onIniciar = {
                        val primeiro = treino.exercicios.firstOrNull()
                        if (primeiro != null) {
                            progresso = progresso - treino.exercicios.map { it.id }.toSet()
                            fimDescanso = null
                            tela = Tela.Executar(local, treino.id, primeiro.id, sequencia = true)
                        }
                    },
                    onReiniciar = { progresso = progresso - treino.exercicios.map { it.id }.toSet() }
                )
            }
        }

        is Tela.Executar -> {
            val local = atual.local
            val voltar: () -> Unit = { tela = Tela.Treinar(local, atual.idTreino) }
            BackHandler { voltar() }
            val treino = treinos.getValue(local).firstOrNull { it.id == atual.idTreino }
            val ex = treino?.exercicios?.firstOrNull { it.id == atual.idExercicio }
            if (treino == null || ex == null) {
                LaunchedEffect(Unit) { voltar() }
            } else {
                val info = if (atual.sequencia) {
                    val idx = treino.exercicios.indexOfFirst { it.id == ex.id }
                    InfoSequencia(
                        posicao = idx + 1,
                        total = treino.exercicios.size,
                        nomeTreino = treino.nome,
                        proximo = treino.exercicios.getOrNull(idx + 1)
                    )
                } else {
                    null
                }
                TelaExecucao(
                    exercicio = ex,
                    seriesFeitas = progresso[ex.id] ?: 0,
                    fimDescanso = fimDescanso,
                    sequencia = info,
                    onVoltar = voltar,
                    onProximo = {
                        val prox = info?.proximo
                        if (prox != null) {
                            progresso = progresso - prox.id
                            fimDescanso = null
                            tela = Tela.Executar(local, treino.id, prox.id, sequencia = true)
                        }
                    },
                    onConcluirSerie = {
                        val feitas = (progresso[ex.id] ?: 0) + 1
                        progresso = progresso + (ex.id to feitas)
                        if (ex.descansoSeg > 0) {
                            fimDescanso = System.currentTimeMillis() + ex.descansoSeg * 1000L
                        }
                    },
                    onMais30 = {
                        val base = fimDescanso ?: System.currentTimeMillis()
                        fimDescanso = base + 30_000L
                    },
                    onPular = { fimDescanso = null },
                    onAlterarDescanso = { seg ->
                        val novos = treino.exercicios.map {
                            if (it.id == ex.id) it.copy(descansoSeg = seg) else it
                        }
                        salvarTreino(local, treino.copy(exercicios = novos))
                    },
                    onRefazer = { progresso = progresso - ex.id }
                )
            }
        }
    }
}
