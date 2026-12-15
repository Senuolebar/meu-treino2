package com.yan.meutreino

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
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
    companion object {
        /** true enquanto o app está aberto na tela. */
        @Volatile
        var emPrimeiroPlano = false
    }

    private val pedirPermissaoNotificacao =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onResume() {
        super.onResume()
        emPrimeiroPlano = true
    }

    override fun onPause() {
        emPrimeiroPlano = false
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Descanso.criarCanais(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pedirPermissaoNotificacao.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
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
    // Séries já feitas por exercício (fica salvo no celular).
    var progresso by remember { mutableStateOf(armazenamento.carregarProgresso()) }
    // Treinos concluídos no ciclo atual (caixa verde).
    var concluidos by remember { mutableStateOf(armazenamento.carregarConcluidos()) }
    // Momento em que o descanso termina (null = sem descanso em andamento).
    var fimDescanso by remember { mutableStateOf<Long?>(null) }

    // Limpa o descanso da tela quando ele termina. O som/vibração e a
    // notificação são feitos pelo alarme do sistema (Descanso.kt), que
    // funciona também com o app em segundo plano.
    LaunchedEffect(fimDescanso) {
        val fim = fimDescanso ?: return@LaunchedEffect
        val espera = fim - System.currentTimeMillis()
        if (espera > 0) delay(espera)
        fimDescanso = null
    }

    fun salvarLista(local: Local, lista: List<Treino>) {
        treinos = treinos + (local to lista)
        armazenamento.salvarTreinos(local, lista)
    }

    fun atualizarProgresso(novo: Map<Long, Int>) {
        progresso = novo
        armazenamento.salvarProgresso(novo)
    }

    fun atualizarConcluidos(novo: Set<Long>) {
        concluidos = novo
        armazenamento.salvarConcluidos(novo)
    }

    /** Zera o treino: séries voltam ao início e a caixa volta a ficar cinza. */
    fun reiniciarTreino(treino: Treino) {
        atualizarProgresso(progresso - treino.exercicios.map { it.id }.toSet())
        atualizarConcluidos(concluidos - treino.id)
    }

    /**
     * Depois de cada série: se o treino ficou completo, marca como concluído.
     * Se todos os treinos daquele local estão concluídos, fecha o ciclo:
     * todos voltam para cinza ao mesmo tempo.
     */
    fun verificarConclusao(local: Local, treino: Treino) {
        val completo = treino.exercicios.isNotEmpty() &&
            treino.exercicios.all { (progresso[it.id] ?: 0) >= it.series }
        if (!completo || treino.id in concluidos) return
        val novos = concluidos + treino.id
        val ativos = treinos.getValue(local).filter { it.exercicios.isNotEmpty() }
        if (ativos.all { it.id in novos }) {
            // Ciclo fechado: todos voltam para cinza.
            atualizarConcluidos(novos - ativos.map { it.id }.toSet())
            // Zera as séries dos outros treinos; as do treino atual são zeradas
            // quando ele for aberto de novo (para a tela de "finalizado" aparecer).
            val outros = ativos.filter { it.id != treino.id }.flatMap { t -> t.exercicios.map { it.id } }
            atualizarProgresso(progresso - outros.toSet())
        } else {
            atualizarConcluidos(novos)
        }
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
                onAbrir = { id ->
                    val t = treinos.getValue(local).firstOrNull { it.id == id }
                    if (t != null && t.id !in concluidos && t.exercicios.isNotEmpty() &&
                        t.exercicios.all { (progresso[it.id] ?: 0) >= it.series }
                    ) {
                        atualizarProgresso(progresso - t.exercicios.map { it.id }.toSet())
                    }
                    tela = Tela.Treinar(local, id)
                },
                concluidos = concluidos,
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
                        atualizarProgresso(progresso - removido.exercicios.map { it.id }.toSet())
                        atualizarConcluidos(concluidos - removido.id)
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
                        atualizarProgresso(progresso - id)
                    },
                    onReordenar = { nova -> salvarTreino(local, treino.copy(exercicios = nova)) },
                    onIniciar = {
                        val primeiro = treino.exercicios.firstOrNull()
                        if (primeiro != null) {
                            reiniciarTreino(treino)
                            fimDescanso = null
                            Descanso.cancelar(context)
                            tela = Tela.Executar(local, treino.id, primeiro.id, sequencia = true)
                        }
                    },
                    onReiniciar = { reiniciarTreino(treino) }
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
                val lista = treino.exercicios
                val idx = lista.indexOfFirst { it.id == ex.id }
                val pendentes = lista.filter {
                    it.id != ex.id && (progresso[it.id] ?: 0) < it.series
                }
                // Próximo pendente seguindo a ordem da lista, voltando ao início.
                val proximo = (1 until lista.size)
                    .map { lista[(idx + it) % lista.size] }
                    .firstOrNull { p -> pendentes.any { it.id == p.id } }
                val info = InfoSequencia(
                    posicao = idx + 1,
                    total = lista.size,
                    nomeTreino = treino.nome,
                    proximo = proximo,
                    pendentes = pendentes
                )
                TelaExecucao(
                    exercicio = ex,
                    seriesFeitas = progresso[ex.id] ?: 0,
                    fimDescanso = fimDescanso,
                    sequencia = info,
                    onVoltar = voltar,
                    onIrPara = { id ->
                        fimDescanso = null
                        Descanso.cancelar(context)
                        tela = Tela.Executar(local, treino.id, id, sequencia = true)
                    },
                    onConcluirSerie = {
                        val feitas = (progresso[ex.id] ?: 0) + 1
                        atualizarProgresso(progresso + (ex.id to feitas))
                        verificarConclusao(local, treino)
                        if (ex.descansoSeg > 0) {
                            val fim = System.currentTimeMillis() + ex.descansoSeg * 1000L
                            fimDescanso = fim
                            Descanso.agendar(context, fim, ex.nome)
                        }
                    },
                    onMais30 = {
                        val base = fimDescanso ?: System.currentTimeMillis()
                        val fim = base + 30_000L
                        fimDescanso = fim
                        Descanso.agendar(context, fim, ex.nome)
                    },
                    onPular = {
                        fimDescanso = null
                        Descanso.cancelar(context)
                    },
                    onAlterarPeso = { kg ->
                        val novos = treino.exercicios.map {
                            if (it.id == ex.id) it.copy(pesoKg = kg) else it
                        }
                        salvarTreino(local, treino.copy(exercicios = novos))
                    },
                    onAlterarDescanso = { seg ->
                        val novos = treino.exercicios.map {
                            if (it.id == ex.id) it.copy(descansoSeg = seg) else it
                        }
                        salvarTreino(local, treino.copy(exercicios = novos))
                    },
                    onRefazer = { atualizarProgresso(progresso - ex.id) }
                )
            }
        }
    }
}
