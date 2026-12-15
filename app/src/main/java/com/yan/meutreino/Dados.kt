package com.yan.meutreino

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Exercicio(
    val id: Long,
    val nome: String,
    val series: Int,
    val repeticoes: Int,
    val descansoSeg: Int,
    val pesoKg: Double = 0.0
)

data class Treino(
    val id: Long,
    val nome: String,
    val exercicios: List<Exercicio> = emptyList()
)

enum class TipoAlerta { SOM, VIBRAR }

enum class Local(val titulo: String, val icone: String) {
    ACADEMIA("Treino na academia", "🏋️"),
    CASA("Treino em casa", "🏠")
}

/** Guarda os treinos e a configuração no próprio celular. */
class Armazenamento(context: Context) {
    private val prefs = context.getSharedPreferences("meu_treino", Context.MODE_PRIVATE)

    init {
        // Descarta os treinos da versão antiga (7 treinos fixos).
        prefs.edit().remove("treinos").apply()
    }

    private fun chave(local: Local) = "treinos_${local.name}"

    fun carregarTreinos(local: Local): List<Treino> {
        val lista = mutableListOf<Treino>()
        val texto = prefs.getString(chave(local), null)
        if (texto != null) {
            try {
                val arr = JSONArray(texto)
                for (i in 0 until arr.length()) {
                    val t = arr.getJSONObject(i)
                    val exArr = t.optJSONArray("exercicios") ?: JSONArray()
                    val exercicios = (0 until exArr.length()).map { j ->
                        val e = exArr.getJSONObject(j)
                        Exercicio(
                            id = e.getLong("id"),
                            nome = e.getString("nome"),
                            series = e.getInt("series"),
                            repeticoes = e.getInt("repeticoes"),
                            descansoSeg = e.getInt("descanso"),
                            pesoKg = e.optDouble("peso", 0.0)
                        )
                    }
                    lista.add(Treino(t.getLong("id"), t.getString("nome"), exercicios))
                }
            } catch (e: Exception) {
                lista.clear()
            }
        }
        return lista
    }

    fun salvarTreinos(local: Local, treinos: List<Treino>) {
        val arr = JSONArray()
        for (t in treinos) {
            val exArr = JSONArray()
            for (e in t.exercicios) {
                val obj = JSONObject()
                obj.put("id", e.id)
                obj.put("nome", e.nome)
                obj.put("series", e.series)
                obj.put("repeticoes", e.repeticoes)
                obj.put("descanso", e.descansoSeg)
                obj.put("peso", e.pesoKg)
                exArr.put(obj)
            }
            val tObj = JSONObject()
            tObj.put("id", t.id)
            tObj.put("nome", t.nome)
            tObj.put("exercicios", exArr)
            arr.put(tObj)
        }
        prefs.edit().putString(chave(local), arr.toString()).apply()
    }

    /** Séries feitas por exercício (id do exercício -> séries). */
    fun carregarProgresso(): Map<Long, Int> {
        val texto = prefs.getString("progresso", null) ?: return emptyMap()
        return try {
            val obj = JSONObject(texto)
            obj.keys().asSequence().associate { it.toLong() to obj.getInt(it) }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun salvarProgresso(progresso: Map<Long, Int>) {
        val obj = JSONObject()
        progresso.forEach { (id, n) -> obj.put(id.toString(), n) }
        prefs.edit().putString("progresso", obj.toString()).apply()
    }

    /** Ids dos treinos concluídos no ciclo atual (caixa verde). */
    fun carregarConcluidos(): Set<Long> {
        val texto = prefs.getString("concluidos", null) ?: return emptySet()
        return try {
            val arr = JSONArray(texto)
            (0 until arr.length()).map { arr.getLong(it) }.toSet()
        } catch (e: Exception) {
            emptySet()
        }
    }

    fun salvarConcluidos(ids: Set<Long>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        prefs.edit().putString("concluidos", arr.toString()).apply()
    }

    fun carregarAlerta(): TipoAlerta {
        val valor = prefs.getString("alerta", TipoAlerta.VIBRAR.name) ?: TipoAlerta.VIBRAR.name
        return try {
            TipoAlerta.valueOf(valor)
        } catch (e: Exception) {
            TipoAlerta.VIBRAR
        }
    }

    fun salvarAlerta(alerta: TipoAlerta) {
        prefs.edit().putString("alerta", alerta.name).apply()
    }
}

/** 20.0 -> "20 kg"; 22.5 -> "22,5 kg". */
fun formatarPeso(kg: Double): String {
    val inteiro = kg.toLong()
    val texto = if (kg == inteiro.toDouble()) "$inteiro" else "%.1f".format(kg).replace('.', ',')
    return "$texto kg"
}

/** Converte o texto digitado ("22,5" ou "22.5") em número. */
fun lerPeso(texto: String): Double? = texto.replace(',', '.').toDoubleOrNull()

fun formatarTempo(segundos: Long): String = "%d:%02d".format(segundos / 60, segundos % 60)
