package app.australdashboard.funzioni

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TestiTest {

    @Test
    fun leggeLeRigheLrc() {
        val righe = FonteTesti.analizzaLrc("[ar:Queen]\n[00:01.33] Is this the real life?\n[01:02.5]Caught\n[00:07]\n")
        assertEquals(
            listOf(RigaTesto(1330, "Is this the real life?"), RigaTesto(7000, ""), RigaTesto(62500, "Caught")),
            righe,
        )
    }

    @Test
    fun unaRigaConPiuTempiSiRipete() {
        val righe = FonteTesti.analizzaLrc("[00:10.00][00:30.00]Ritornello")
        assertEquals(listOf(RigaTesto(10_000, "Ritornello"), RigaTesto(30_000, "Ritornello")), righe)
    }

    @Test
    fun rigaCorrente() {
        val righe = listOf(RigaTesto(1000, "a"), RigaTesto(5000, "b"), RigaTesto(9000, "c"))
        assertEquals(-1, FonteTesti.rigaCorrente(righe, 500))
        assertEquals(0, FonteTesti.rigaCorrente(righe, 1000))
        assertEquals(1, FonteTesti.rigaCorrente(righe, 8999))
        assertEquals(2, FonteTesti.rigaCorrente(righe, 60_000))
    }

    @Test
    fun preferisceLaDurataVicinaESincronizzata() {
        val json = """[
            {"duration": 300.0, "instrumental": false, "plainLyrics": "lontano", "syncedLyrics": "[00:01.00]lontano"},
            {"duration": 355.0, "instrumental": false, "plainLyrics": "solo testo", "syncedLyrics": null},
            {"duration": 356.0, "instrumental": false, "plainLyrics": "giusto", "syncedLyrics": "[00:02.00]giusto"}
        ]"""
        val testo = FonteTesti.scegli(json, 355.0)!!
        assertTrue(testo.sincronizzato)
        assertEquals(listOf(RigaTesto(2000, "giusto")), testo.righe)
    }

    @Test
    fun senzaTempiUsaIlTestoSemplice() {
        val json = """[{"duration": 200.0, "instrumental": false, "plainLyrics": "\nuno\n\ndue\n", "syncedLyrics": null}]"""
        val testo = FonteTesti.scegli(json, 200.0)!!
        assertFalse(testo.sincronizzato)
        assertEquals(listOf("uno", "", "due"), testo.righe.map { it.testo })
    }

    @Test
    fun strumentaleEVuoto() {
        assertTrue(FonteTesti.scegli("""[{"duration": 200.0, "instrumental": true, "plainLyrics": null, "syncedLyrics": null}]""", null)!!.strumentale)
        assertNull(FonteTesti.scegli("[]", 200.0))
    }

    @Test
    fun titoloPulito() {
        assertEquals("Come Together", FonteTesti.titoloPulito("Come Together - Remastered 2009"))
        assertEquals("Stay", FonteTesti.titoloPulito("Stay (feat. Justin Bieber)"))
        assertEquals("Vita", FonteTesti.titoloPulito("Vita"))
    }

    @Test
    fun posizioneStimata() {
        assertEquals(5000L, posizioneStimata(5000, 1000, 1f, false, 9000))
        assertEquals(13_000L, posizioneStimata(5000, 1000, 1f, true, 9000))
        assertNull(posizioneStimata(-1, 1000, 1f, true, 9000))
    }

    @Test
    fun blocchiSottoIlLimite() {
        val righe = List(30) { "riga numero $it con un po' di testo" }
        val blocchi = FonteTraduzioni.blocchi(righe)
        assertEquals(righe, blocchi.flatten())
        assertTrue(blocchi.size > 1)
        assertTrue(blocchi.all { b -> b.joinToString("\n").toByteArray().size <= 450 })
    }

    @Test
    fun rispostaTradotta() {
        val json = """{"responseData":{"translatedText":"Non ho &#39;rimpianti&quot;\nE tu?"},"quotaFinished":false,"responseStatus":200}"""
        assertEquals("Non ho 'rimpianti\"\nE tu?", FonteTraduzioni.leggiRisposta(json))
    }

    @Test
    fun rispostaGiaInItaliano() {
        val json = """{"responseData":{"translatedText":"PLEASE SELECT TWO DISTINCT LANGUAGES"},"quotaFinished":null,"responseDetails":"PLEASE SELECT TWO DISTINCT LANGUAGES","responseStatus":"403"}"""
        assertNull(FonteTraduzioni.leggiRisposta(json))
    }

    @Test
    fun limiteRaggiunto() {
        val json = """{"responseData":{"translatedText":"MYMEMORY WARNING"},"quotaFinished":true,"responseStatus":429}"""
        assertThrows(LimiteTraduzioni::class.java) { FonteTraduzioni.leggiRisposta(json) }
    }

    @Test
    fun testoSalvatoERiletto() {
        val testo = TestoBrano(listOf(RigaTesto(1330, "Is this the real life?"), RigaTesto(7000, "")), sincronizzato = true)
        assertEquals(testo, FonteTesti.daJson(FonteTesti.inJson(testo)))
    }

    @Test
    fun traduzioneSalvataERiletta() {
        assertEquals(listOf("uno", ""), FonteTraduzioni.daJson(FonteTraduzioni.inJson(listOf("uno", ""))))
        assertNull(FonteTraduzioni.daJson(FonteTraduzioni.inJson(null)))
    }

    @Test
    fun archivioTieneIPiuRecenti() {
        val cartella = Files.createTempDirectory("archivio").toFile()
        val archivio = Archivio(cartella, massimo = 2)
        archivio.scrivi("a", "primo")
        archivio.scrivi("b", "secondo")
        cartella.listFiles()!!.forEach { it.setLastModified(if (it.readText() == "primo") 1_000 else 2_000) }
        archivio.scrivi("c", "terzo")
        assertNull(archivio.leggi("a"))
        assertEquals("secondo", archivio.leggi("b"))
        assertEquals("terzo", archivio.leggi("c"))
        cartella.deleteRecursively()
    }

    @Test
    fun spostamentoPerBrano() {
        val cartella = Files.createTempDirectory("archivio").toFile()
        val archivio = Archivio(cartella)
        assertEquals(0L, FonteTesti.spostamento(archivio, "Vita|Dalla"))
        FonteTesti.salvaSpostamento(archivio, "Vita|Dalla", -1500)
        assertEquals(-1500L, FonteTesti.spostamento(archivio, "Vita|Dalla"))
        cartella.deleteRecursively()
    }

    @Test
    fun unParagrafoCortoResta() {
        assertEquals(listOf("Una frase. Ne segue un'altra."), FonteTraduzioni.frasi("  Una frase. Ne segue un'altra.  "))
        assertEquals(emptyList<String>(), FonteTraduzioni.frasi("   "))
    }

    @Test
    fun unParagrafoLungoSiTagliaAFineFrase() {
        val frase = "Questa e una frase lunga abbastanza da occupare spazio nel paragrafo."
        val paragrafo = List(12) { frase }.joinToString(" ")
        val pezzi = FonteTraduzioni.frasi(paragrafo)
        assertTrue(pezzi.size > 1)
        assertTrue(pezzi.all { it.toByteArray(Charsets.UTF_8).size <= 450 })
        assertTrue(pezzi.all { it.endsWith(".") })
        assertEquals(paragrafo, pezzi.joinToString(" "))
    }

    @Test
    fun unaFraseSolaOltreIlLimiteSiTagliaAllUltimoSpazio() {
        val frase = List(120) { "parola" }.joinToString(" ")
        val pezzi = FonteTraduzioni.frasi(frase)
        assertTrue(pezzi.size > 1)
        assertTrue(pezzi.all { it.toByteArray(Charsets.UTF_8).size <= 450 })
        assertTrue(pezzi.all { it.split(" ").all { p -> p == "parola" } })
        assertEquals(frase, pezzi.joinToString(" "))
    }

    @Test
    fun nonTagliaUnCarattereMultibyte() {
        val pezzi = FonteTraduzioni.frasi("à".repeat(400))
        assertTrue(pezzi.all { it.toByteArray(Charsets.UTF_8).size <= 450 })
        assertEquals("à".repeat(400), pezzi.joinToString(""))
    }

    @Test
    fun corpoPerDeepL() {
        val o = org.json.JSONObject(FonteTraduzioni.corpoDeepL(listOf("Hello \"you\"", "Bye")))
        assertEquals("IT", o.getString("target_lang"))
        assertEquals(listOf("Hello \"you\"", "Bye"), List(2) { o.getJSONArray("text").getString(it) })
    }

    @Test
    fun rispostaDiDeepL() {
        val json = """{"translations":[{"detected_source_language":"EN","text":"Ciao"},{"detected_source_language":"IT","text":"Addio"}]}"""
        assertEquals(listOf("EN" to "Ciao", "IT" to "Addio"), FonteTraduzioni.leggiDeepL(json))
    }

    @Test
    fun usoDiDeepL() {
        assertEquals(12_340L to 500_000L, FonteTraduzioni.leggiUso("""{"character_count":12340,"character_limit":500000}"""))
    }

    @Test
    fun numeriConLoSpazio() {
        assertEquals("500 000", migliaia(500_000))
        assertEquals("1 240", migliaia(1_240))
        assertEquals("0", migliaia(0))
    }

    @Test
    fun contoDelGiorno() {
        assertEquals(150, ContoTraduzioni.somma("2026-12-02", "2026-12-02", 100, 50))
        assertEquals(50, ContoTraduzioni.somma("2026-12-01", "2026-12-02", 100, 50))
        assertEquals(0, ContoTraduzioni.somma(null, "2026-12-02", 100, 0))
    }

    @Test
    fun giaItalianoAncheSeDeepLSbagliaLingua() {
        val righe = listOf("Ciao, come stai?", "Ti proteggerò", "Perché sei un essere speciale", "E io avrò cura di te", "Supererò le correnti")
        val risposta = listOf("LMO" to "Ciao, come stai?", "IT" to "Ti proteggerò", "IT" to "Perché sei un essere speciale", "IT" to "E io avrò cura di te", "ES" to "Supererò le correnti gravitazionali")
        assertTrue(FonteTraduzioni.giaItaliano(righe, risposta))
        assertFalse(FonteTraduzioni.giaItaliano(listOf("Is this the real life?", "Mamma mia"), listOf("EN" to "È questa la vita vera?", "IT" to "Mamma mia")))
    }
}
