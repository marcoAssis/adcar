package br.app.king.plateoff.core.listing

import android.content.Context
import java.text.Normalizer

/**
 * Estados e municípios do Brasil embutidos no app (assets/br, gerados da API pública de localidades do IBGE).
 * Offline: a escolha de estado → cidade não usa rede. Busca sem acento/maiúsculas, prefixo primeiro.
 */
class BrazilLocations(val states: List<State>, private val citiesByState: Map<String, List<String>>) {

    data class State(val code: String, val name: String)

    fun state(code: String): State? = states.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }

    fun cities(stateCode: String): List<String> = citiesByState[stateCode.trim().uppercase()].orEmpty()

    fun isKnown(stateCode: String, city: String): Boolean {
        val k = normalize(city)
        return k.isNotEmpty() && cities(stateCode).any { normalize(it) == k }
    }

    /** Nome oficial da cidade (com acentos) para o que foi digitado, se existir no estado. */
    fun canonical(stateCode: String, city: String): String? {
        val k = normalize(city)
        return cities(stateCode).firstOrNull { normalize(it) == k }
    }

    /** Cidades do estado que contêm [query]; as que começam com ela vêm antes. Vazio = primeiras da lista. */
    fun search(stateCode: String, query: String, limit: Int = 50): List<String> {
        val all = cities(stateCode)
        val q = normalize(query)
        if (q.isEmpty()) return all.take(limit)
        val prefix = ArrayList<String>()
        val inside = ArrayList<String>()
        for (c in all) {
            val n = normalize(c)
            when {
                n.startsWith(q) -> prefix += c
                n.contains(q) -> inside += c
            }
        }
        return (prefix + inside).take(limit)
    }

    companion object {
        fun normalize(s: String): String =
            Normalizer.normalize(s.trim(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()

        /** Formato dos arquivos: uma linha "UF|Nome" por item. */
        fun parse(statesText: String, citiesText: String): BrazilLocations {
            fun rows(t: String) = t.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && '|' in it }
                .map { it.substringBefore('|') to it.substringAfter('|') }
            val states = rows(statesText).map { (code, name) -> State(code, name) }.toList()
            val cities = rows(citiesText).groupBy({ it.first }, { it.second })
            return BrazilLocations(states, cities)
        }

        @Volatile private var cached: BrazilLocations? = null

        /** Carrega uma vez dos assets (≈90 KB); chamar fora da thread principal na primeira vez. */
        fun get(context: Context): BrazilLocations = cached ?: synchronized(this) {
            cached ?: run {
                val a = context.assets
                parse(
                    a.open("br/estados.txt").bufferedReader().use { it.readText() },
                    a.open("br/municipios.txt").bufferedReader().use { it.readText() },
                ).also { cached = it }
            }
        }
    }
}
