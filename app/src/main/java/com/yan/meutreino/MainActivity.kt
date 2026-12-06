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
    data class Treinar(val indice: Int) : Tela()
    data class Executar(val indiceTreino: Int, val idExercicio: Long) : Tela()
}

@Composable
fun App(armazenamento: Armazenamento) {
    val context = LocalContext.current
    var treinos by remember { mutableStateOf(armazenamento.carregarTreinos()) }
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

    fun salvarTreino(indice: Int, novo: Treino) {
        val lista = treinos.toMutableList()
        lista[indice] = novo
        treinos = lista
        armazenamento.salvarTreinos(lista)
    }

    when (val atual = tela) {
        is Tela.Inicio -> TelaInicio(
            treinos = treinos,
            alerta = alerta,
            onAbrir = { tela = Tela.Treinar(it) },
            onRenomear = { i, nome -> salvarTreino(i, treinos[i].copy(nome = nome)) },
            onAlterarAlerta = {
                alerta = it
                armazenamento.salvarAlerta(it)
            },
            onTestarAlerta = { dispararAlerta(context, it) }
        )

        is Tela.Treinar -> {
            BackHandler { tela = Tela.Inicio }
            val treino = treinos[atual.indice]
            TelaTreino(
                treino = treino,
                progresso = progresso,
                onVoltar = { tela = Tela.Inicio },
                onAbrirExercicio = { id -> tela = Tela.Executar(atual.indice, id) },
                onSalvarExercicio = { ex ->
                    val existe = treino.exercicios.any { it.id == ex.id }
                    val novos = if (existe) {
                        treino.exercicios.map { if (it.id == ex.id) ex else it }
                    } else {
                        treino.exercicios + ex
                    }
                    salvarTreino(atual.indice, treino.copy(exercicios = novos))
                },
                onExcluirExercicio = { id ->
                    salvarTreino(atual.indice, treino.copy(exercicios = treino.exercicios.filter { it.id != id }))
                    progresso = progresso - id
                },
                onReiniciar = { progresso = progresso - treino.exercicios.map { it.id }.toSet() }
            )
        }

        is Tela.Executar -> {
            val voltar: () -> Unit = { tela = Tela.Treinar(atual.indiceTreino) }
            BackHandler { voltar() }
            val treino = treinos[atual.indiceTreino]
            val ex = treino.exercicios.firstOrNull { it.id == atual.idExercicio }
            if (ex == null) {
                LaunchedEffect(Unit) { voltar() }
            } else {
                TelaExecucao(
                    exercicio = ex,
                    seriesFeitas = progresso[ex.id] ?: 0,
                    fimDescanso = fimDescanso,
                    onVoltar = voltar,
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
                        salvarTreino(atual.indiceTreino, treino.copy(exercicios = novos))
                    },
                    onRefazer = { progresso = progresso - ex.id }
                )
            }
        }
    }
}
