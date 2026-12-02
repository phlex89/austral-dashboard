package app.australdashboard.funzioni

import android.content.Context

data class Brano(val titolo: String, val artista: String, val traccia: String) {
    val link: String get() = "https://open.spotify.com/track/$traccia"
}

object Recenti {
    const val MASSIMO = 2
    const val ARCHIVIO = "recenti"
    private const val CHIAVE_ELENCO = "elenco"
    private const val CHIAVE_ATTUALE = "attuale"
    private val tracciaRegex = Regex("""spotify:track:([A-Za-z0-9]+)""")

    fun elenco(context: Context): List<Brano> =
        daTesto(context.getSharedPreferences(ARCHIVIO, Context.MODE_PRIVATE).getString(CHIAVE_ELENCO, "") ?: "").take(MASSIMO)

    fun registra(context: Context, musica: Musica?) {
        if (musica == null || !musica.inRiproduzione || musica.pacchetto != Lettore.SPOTIFY) return
        val nuovo = branoDa(musica) ?: return
        val preferenze = context.getSharedPreferences(ARCHIVIO, Context.MODE_PRIVATE)
        val attuale = daTesto(preferenze.getString(CHIAVE_ATTUALE, "") ?: "").firstOrNull()
        if (attuale?.traccia == nuovo.traccia) return
        preferenze.edit()
            .putString(CHIAVE_ATTUALE, aTesto(listOf(nuovo)))
            .putString(CHIAVE_ELENCO, aTesto(aggiorna(elenco(context), attuale, nuovo)))
            .apply()
    }

    fun branoDa(musica: Musica): Brano? {
        val traccia = tracciaRegex.find(musica.id)?.groupValues?.get(1) ?: return null
        if (musica.titolo.isBlank()) return null
        return Brano(musica.titolo, musica.artista, traccia)
    }

    fun aggiorna(elenco: List<Brano>, precedente: Brano?, nuovo: Brano): List<Brano> =
        (listOfNotNull(precedente) + elenco)
            .filter { it.traccia != nuovo.traccia }
            .distinctBy { it.traccia }
            .take(MASSIMO)

    fun aTesto(brani: List<Brano>): String = brani.joinToString("\n") { b ->
        listOf(b.titolo, b.artista, b.traccia).joinToString("\t") { it.replace(Regex("\\s+"), " ") }
    }

    fun daTesto(testo: String): List<Brano> = testo.lines().mapNotNull { riga ->
        val campi = riga.split('\t')
        if (campi.size == 3 && campi[0].isNotEmpty() && campi[2].isNotEmpty()) Brano(campi[0], campi[1], campi[2]) else null
    }
}
