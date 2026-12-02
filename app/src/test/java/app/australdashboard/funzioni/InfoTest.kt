package app.australdashboard.funzioni

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InfoTest {

    private fun ricerca(vararg titoli: String): String =
        """{"query": {"search": [${titoli.joinToString(",") { """{"title": "$it"}""" }}]}}"""

    @Test
    fun scegliVocePreferisceLaParentesiEScartaGliAlbum() {
        val json = ricerca("Noah Kahan", "Stick Season", "Stick Season (singolo)", "Stick Season (album Noah Kahan)")
        assertEquals(listOf("Stick Season (singolo)", "Stick Season"), FonteWikipedia.scegliVoce(json, "Stick Season"))
    }

    @Test
    fun scegliVoceConParentesiConLArtista() {
        val json = ricerca("La cura (singolo Franco Battiato)", "La cura (album Franco Battiato)")
        assertEquals(listOf("La cura (singolo Franco Battiato)"), FonteWikipedia.scegliVoce(json, "La Cura"))
    }

    @Test
    fun scegliVoceSenzaCandidati() {
        assertEquals(emptyList<String>(), FonteWikipedia.scegliVoce(ricerca("Noah Kahan", "Film (disambigua)"), "Film"))
    }

    @Test
    fun sezioniTogliendoElenchiEMantenendoISottotitoli() {
        val estratto = "Il brano parla di una stagione.\n\n\n== Storia ==\nNacque in inverno.\n=== Scrittura ===\nScritto in una notte.\n" +
            "== Tracce ==\n1. Uno\n== Classifiche ==\nPrimo\n== Note ==\n\n== Accoglienza ==\nBuona.\n"
        assertEquals(
            listOf(
                "" to "Il brano parla di una stagione.",
                "Storia" to "Nacque in inverno.\n\nScrittura\n\nScritto in una notte.",
                "Accoglienza" to "Buona.",
            ),
            FonteWikipedia.sezioni(estratto),
        )
    }

    @Test
    fun sezioniInglesiEVuote() {
        val estratto = "== Track listing ==\nA\n== References ==\nB\n== Vuota ==\n"
        assertEquals(emptyList<Pair<String, String>>(), FonteWikipedia.sezioni(estratto))
    }

    @Test
    fun sezioniSiFermanoAFineSezione() {
        val lunga = "x".repeat(16_000)
        val estratto = "== Una ==\n$lunga\n== Due ==\nbreve\n"
        assertEquals(listOf("Una" to lunga), FonteWikipedia.sezioni(estratto))
    }

    @Test
    fun voceSalvataERiletta() {
        val voce = VoceWikipedia("Titolo", "it", listOf("" to "Intro", "Storia" to "Testo"))
        assertEquals(voce, FonteWikipedia.daJson(FonteWikipedia.inJson(voce)))
    }

    private val ricercaGenius = """{"response": {"hits": [
        {"result": {"id": 1, "title": "Stick Season (Live)", "primary_artist": {"name": "Noah Kahan"}}},
        {"result": {"id": 2, "title": "Stick Season", "primary_artist": {"name": "Altro"}}},
        {"result": {"id": 3, "title": "Stick  Season", "primary_artist": {"name": "Noah Kahan"}}}
    ]}}"""

    @Test
    fun scegliBranoConTitoloEArtista() {
        assertEquals(3L, FonteGenius.scegliBrano(ricercaGenius, "Stick Season", "Noah Kahan"))
        assertEquals(3L, FonteGenius.scegliBrano(ricercaGenius, "stick season", "noah"))
        assertNull(FonteGenius.scegliBrano(ricercaGenius, "Un altro", "Noah Kahan"))
    }

    @Test
    fun descrizioneVuotaOPuntoInterrogativo() {
        fun json(plain: String) = """{"response": {"song": {"description": {"plain": "$plain"}}}}"""
        assertEquals("Parla di casa.", FonteGenius.descrizione(json("  Parla di casa. ")))
        assertNull(FonteGenius.descrizione(json("?")))
        assertNull(FonteGenius.descrizione(json("  ")))
        assertNull(FonteGenius.descrizione("""{"response": {"song": {}}}"""))
    }

    @Test
    fun righeERicomposizioneDiUnTesto() {
        val testo = "Prima frase. Seconda frase.\n\n\nTerzo paragrafo."
        assertEquals(listOf("Prima frase. Seconda frase.", "Terzo paragrafo."), TraduzioneInfo.righe(testo))
        assertEquals("Uno\n\nDue", TraduzioneInfo.ricomponi(testo, listOf("Uno", "Due")))
    }

    @Test
    fun paragrafoLungoRicompostoConUnoSpazio() {
        val testo = List(12) { "Questa e una frase lunga abbastanza da occupare spazio nel paragrafo." }.joinToString(" ")
        val righe = TraduzioneInfo.righe(testo)
        assertEquals(testo, TraduzioneInfo.ricomponi(testo, righe))
        assertEquals(righe.joinToString(" "), TraduzioneInfo.ricomponi(testo, righe))
    }

    @Test
    fun righeVuoteTradotteTornanoOriginali() {
        assertEquals("Ciao", TraduzioneInfo.ricomponi("Ciao", listOf("")))
        assertEquals("Ciao", TraduzioneInfo.ricomponi("Ciao", emptyList()))
    }

    @Test
    fun righeERicomposizioneDiUnaVoce() {
        val voce = VoceWikipedia("Song", "en", listOf("" to "Intro uno.\n\nIntro due.", "History" to "Testo."))
        assertEquals(listOf("Intro uno.", "Intro due.", "History", "Testo."), TraduzioneInfo.righe(voce))
        val tradotta = TraduzioneInfo.ricomponi(voce, listOf("Introduzione uno.", "Introduzione due.", "Storia", "Testo it."))
        assertEquals(
            VoceWikipedia("Song", "en", listOf("" to "Introduzione uno.\n\nIntroduzione due.", "Storia" to "Testo it.")),
            tradotta,
        )
    }
}
