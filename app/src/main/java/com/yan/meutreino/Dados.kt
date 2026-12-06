package com.yan.meutreino

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

const val QUANTIDADE_TREINOS = 7

data class Exercicio(
    val id: Long,
    val nome: String,
    val series: Int,
    val repeticoes: Int,
    val descansoSeg: Int
)

data class Treino(
    val nome: String,
    val exercicios: List<Exercicio> = emptyList()
)

enum class TipoAlerta { SOM, VIBRAR }

/** Guarda os treinos e a configuração no próprio celular. */
class Armazenamento(context: Context) {
    private val prefs = context.getSharedPreferences("meu_treino", Context.MODE_PRIVATE)

    fun carregarTreinos(): List<Treino> {
        val lista = mutableListOf<Treino>()
        val texto = prefs.getString("treinos", null)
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
                            descansoSeg = e.getInt("descanso")
                        )
                    }
                    lista.add(Treino(t.getString("nome"), exercicios))
                }
            } catch (e: Exception) {
                lista.clear()
            }
        }
        while (lista.size < QUANTIDADE_TREINOS) {
            val numero = lista.size + 1
            lista.add(Treino("Treino $numero"))
        }
        return lista.take(QUANTIDADE_TREINOS)
    }

    fun salvarTreinos(treinos: List<Treino>) {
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
                exArr.put(obj)
            }
            val tObj = JSONObject()
            tObj.put("nome", t.nome)
            tObj.put("exercicios", exArr)
            arr.put(tObj)
        }
        prefs.edit().putString("treinos", arr.toString()).apply()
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

fun formatarTempo(segundos: Long): String = "%d:%02d".format(segundos / 60, segundos % 60)
