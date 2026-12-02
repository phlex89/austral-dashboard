package app.australdashboard.funzioni

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import org.json.JSONArray
import org.json.JSONObject

data class VoceWikipedia(val titolo: String, val lingua: String, val sezioni: List<Pair<String, String>>)

class TokenGeniusNonValido : Exception()

private val segniDiacritici = Regex("""\p{Mn}+""")
private val nonAlfanumerici = Regex("""[^\p{L}\p{N}]+""")

private fun normalizza(testo: String): String =
    Normalizer.normalize(testo, Normalizer.Form.NFD)
        .replace(segniDiacritici, "")
        .lowercase()
        .replace(nonAlfanumerici, " ")
        .trim()

private fun primoArtista(artista: String): String = artista.substringBefore(',').trim()

private fun codifica(testo: String): String = URLEncoder.encode(testo, "UTF-8")

private fun leggi(indirizzo: String, token: String? = null): String {
    val connessione = URL(indirizzo).openConnection() as HttpURLConnection
    connessione.connectTimeout = 10_000
    connessione.readTimeout = 15_000
    connessione.setRequestProperty("User-Agent", "AustralDashboard (https://github.com/phlex89/austral-dashboard)")
    if (token != null) connessione.setRequestProperty("Authorization", "Bearer $token")
    try {
        val codice = connessione.responseCode
        if (codice == HttpURLConnection.HTTP_UNAUTHORIZED && token != null) throw TokenGeniusNonValido()
        if (codice != HttpURLConnection.HTTP_OK) error("HTTP $codice")
        return connessione.inputStream.use { it.bufferedReader().readText() }
    } finally {
        connessione.disconnect()
    }
}

object FonteWikipedia {
    private const val MASSIMO_IN_MEMORIA = 20
    private const val MASSIMO_CARATTERI = 15_000
    private val inMemoria = LinkedHashMap<String, VoceWikipedia?>()
    private val parentesi = Regex("""\s*\(([^)]*)\)\s*$""")
    private val intestazione = Regex("""^==\s*([^=].*?)\s*==$""")
    private val sottotitolo = Regex("""^={3,}\s*(.+?)\s*={3,}$""")
    private val parentesiScartate = setOf("album", "film", "disambigua", "disambiguation")
    private val sezioniEscluse = listOf(
        "Tracce", "Classifiche", "Certificazioni", "Formazione", "Crediti", "Note", "Bibliografia", "Voci correlate", "Altri progetti", "Collegamenti esterni",
        "Track listing", "Charts", "Certifications", "Personnel", "Credits and personnel", "Release history", "Notes", "References", "See also", "External links",
    ).map { normalizza(it) }.toSet()

    fun scarica(titolo: String, artista: String, archivio: Archivio? = null): VoceWikipedia? {
        val chiave = "$titolo|$artista"
        synchronized(inMemoria) { if (inMemoria.containsKey(chiave)) return inMemoria[chiave] }
        val salvata = archivio?.leggi("wikipedia|$chiave")?.let { runCatching { daJson(it) }.getOrNull() }
        if (salvata != null) {
            ricorda(chiave, salvata)
            return salvata
        }
        val pulito = FonteTesti.titoloPulito(titolo)
        val primo = primoArtista(artista)
        val trovata = listOf("it", "en").firstNotNullOfOrNull { cerca(it, pulito, primo) }
        if (trovata != null) archivio?.scrivi("wikipedia|$chiave", inJson(trovata))
        ricorda(chiave, trovata)
        return trovata
    }

    fun scegliVoce(json: String, titolo: String): List<String> {
        val elenco = JSONObject(json).getJSONObject("query").getJSONArray("search")
        val voluto = normalizza(titolo)
        return List(elenco.length()) { elenco.getJSONObject(it).getString("title") }
            .filter { candidato ->
                val interna = parentesi.find(candidato)?.groupValues?.get(1).orEmpty()
                normalizza(candidato.replace(parentesi, "")) == voluto &&
                    normalizza(interna).split(' ').none { it in parentesiScartate }
            }
            .sortedByDescending { parentesi.containsMatchIn(it) }
    }

    fun sezioni(estratto: String): List<Pair<String, String>> {
        val grezze = mutableListOf<Pair<String, MutableList<String>>>("" to mutableListOf())
        for (riga in estratto.lines().map { it.trim() }) {
            val titolo = intestazione.matchEntire(riga)?.groupValues?.get(1)
            if (titolo != null) {
                grezze.add(titolo to mutableListOf())
                continue
            }
            val contenuto = sottotitolo.matchEntire(riga)?.groupValues?.get(1) ?: riga
            if (contenuto.isNotEmpty()) grezze.last().second.add(contenuto)
        }
        val esito = mutableListOf<Pair<String, String>>()
        var totale = 0
        for ((titolo, righe) in grezze) {
            if (titolo.isNotEmpty() && normalizza(titolo) in sezioniEscluse) continue
            val corpo = righe.joinToString("\n\n")
            if (corpo.isEmpty()) continue
            esito.add(titolo to corpo)
            totale += corpo.length
            if (totale >= MASSIMO_CARATTERI) break
        }
        return esito
    }

    fun inJson(voce: VoceWikipedia): String = JSONObject()
        .put("titolo", voce.titolo)
        .put("lingua", voce.lingua)
        .put("sezioni", JSONArray().apply { voce.sezioni.forEach { put(JSONArray().put(it.first).put(it.second)) } })
        .toString()

    fun daJson(json: String): VoceWikipedia {
        val o = JSONObject(json)
        val sezioni = o.getJSONArray("sezioni")
        return VoceWikipedia(
            o.getString("titolo"),
            o.getString("lingua"),
            List(sezioni.length()) { sezioni.getJSONArray(it).let { s -> s.getString(0) to s.getString(1) } },
        )
    }

    private fun cerca(lingua: String, titolo: String, artista: String): VoceWikipedia? {
        val base = "https://$lingua.wikipedia.org/w/api.php?format=json&action=query"
        val ricerca = leggi("$base&list=search&srlimit=5&srsearch=" + codifica("$titolo $artista"))
        val voluto = normalizza(artista)
        for (candidato in scegliVoce(ricerca, titolo)) {
            val estratto = estratto(leggi("$base&prop=extracts&explaintext=1&redirects=1&titles=" + codifica(candidato)))
            if (!normalizza(estratto).contains(voluto)) continue
            val sezioni = sezioni(estratto)
            if (sezioni.isNotEmpty()) return VoceWikipedia(candidato, lingua, sezioni)
        }
        return null
    }

    private fun estratto(json: String): String {
        val pagine = JSONObject(json).getJSONObject("query").getJSONObject("pages")
        val chiave = pagine.keys().asSequence().firstOrNull() ?: return ""
        return pagine.getJSONObject(chiave).optString("extract")
    }

    private fun ricorda(chiave: String, voce: VoceWikipedia?) = synchronized(inMemoria) {
        inMemoria[chiave] = voce
        if (inMemoria.size > MASSIMO_IN_MEMORIA) inMemoria.remove(inMemoria.keys.first())
    }
}

object FonteGenius {
    private const val MASSIMO_IN_MEMORIA = 20
    private val inMemoria = LinkedHashMap<String, String?>()

    fun scarica(titolo: String, artista: String, token: String, archivio: Archivio? = null): String? {
        val chiave = "$titolo|$artista"
        synchronized(inMemoria) { if (inMemoria.containsKey(chiave)) return inMemoria[chiave] }
        val salvata = archivio?.leggi("genius|$chiave")
        if (salvata != null) {
            ricorda(chiave, salvata)
            return salvata
        }
        val pulito = FonteTesti.titoloPulito(titolo)
        val primo = primoArtista(artista)
        val id = scegliBrano(leggi("https://api.genius.com/search?q=" + codifica("$pulito $primo"), token), pulito, primo)
        val testo = id?.let { descrizione(leggi("https://api.genius.com/songs/$it?text_format=plain", token)) }
        if (testo != null) archivio?.scrivi("genius|$chiave", testo)
        ricorda(chiave, testo)
        return testo
    }

    fun scegliBrano(json: String, titolo: String, artista: String): Long? {
        val hits = JSONObject(json).getJSONObject("response").getJSONArray("hits")
        val titoloVoluto = normalizza(titolo)
        val artistaVoluto = normalizza(artista)
        return List(hits.length()) { hits.getJSONObject(it).optJSONObject("result") }
            .filterNotNull()
            .firstOrNull { risultato ->
                val autore = normalizza(risultato.optJSONObject("primary_artist")?.optString("name").orEmpty())
                normalizza(risultato.optString("title")) == titoloVoluto &&
                    (autore.contains(artistaVoluto) || artistaVoluto.contains(autore))
            }
            ?.getLong("id")
    }

    fun descrizione(json: String): String? {
        val testo = JSONObject(json).getJSONObject("response").getJSONObject("song")
            .optJSONObject("description")?.optString("plain").orEmpty().trim()
        return testo.takeIf { it.isNotEmpty() && it != "?" }
    }

    private fun ricorda(chiave: String, testo: String?) = synchronized(inMemoria) {
        inMemoria[chiave] = testo
        if (inMemoria.size > MASSIMO_IN_MEMORIA) inMemoria.remove(inMemoria.keys.first())
    }
}

object TraduzioneInfo {
    fun righe(testo: String): List<String> = paragrafi(testo).flatMap { FonteTraduzioni.frasi(it) }

    fun ricomponi(testo: String, tradotte: List<String>): String = ricomponi(testo, tradotte.iterator())

    fun righe(voce: VoceWikipedia): List<String> =
        voce.sezioni.flatMap { (titolo, corpo) -> listOfNotNull(titolo.ifEmpty { null }) + righe(corpo) }

    fun ricomponi(voce: VoceWikipedia, tradotte: List<String>): VoceWikipedia {
        val prossime = tradotte.iterator()
        val sezioni = voce.sezioni.map { (titolo, corpo) ->
            val nuovoTitolo = if (titolo.isEmpty()) "" else prossime.prossima(titolo)
            nuovoTitolo to ricomponi(corpo, prossime)
        }
        return voce.copy(sezioni = sezioni)
    }

    fun traduci(chiave: String, testo: String, email: String, archivio: Archivio? = null, deepl: String = "", conta: (Int) -> Unit = {}): String? =
        FonteTraduzioni.traduci(chiave, righe(testo), email, archivio, deepl, conta)?.let { ricomponi(testo, it) }

    fun traduci(chiave: String, voce: VoceWikipedia, email: String, archivio: Archivio? = null, deepl: String = "", conta: (Int) -> Unit = {}): VoceWikipedia? =
        FonteTraduzioni.traduci(chiave, righe(voce), email, archivio, deepl, conta)?.let { ricomponi(voce, it) }

    private fun paragrafi(testo: String): List<String> = testo.lines().map { it.trim() }.filter { it.isNotEmpty() }

    private fun ricomponi(testo: String, tradotte: Iterator<String>): String =
        paragrafi(testo).joinToString("\n\n") { paragrafo ->
            FonteTraduzioni.frasi(paragrafo).joinToString(" ") { tradotte.prossima(it) }
        }

    private fun Iterator<String>.prossima(originale: String): String =
        (if (hasNext()) next() else "").ifBlank { originale }
}
