package app.australdashboard.funzioni

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecentiTest {
    private fun b(t: String) = Brano("Titolo $t", "Artista", t)

    private fun musica(id: String, titolo: String = "Titolo") =
        Musica(titolo, "Artista", null, true, "Spotify", Lettore.SPOTIFY, 0, id)

    @Test
    fun ilPrecedenteVaInCimaEIlNuovoNonCompare() {
        assertEquals(listOf(b("c"), b("a")), Recenti.aggiorna(listOf(b("a"), b("n")), b("c"), b("n")))
    }

    @Test
    fun senzaDoppioniEAlMassimoDue() {
        assertEquals(
            listOf(b("d"), b("a")),
            Recenti.aggiorna(listOf(b("a"), b("b"), b("d"), b("e")), b("d"), b("x")),
        )
    }

    @Test
    fun primoBranoSenzaPrecedente() {
        assertEquals(emptyList<Brano>(), Recenti.aggiorna(emptyList(), null, b("a")))
    }

    @Test
    fun tracciaDallIdDiSpotify() {
        assertEquals("6rqhFgbbKwnb9MLmUQDhG6", Recenti.branoDa(musica("spotify:track:6rqhFgbbKwnb9MLmUQDhG6"))?.traccia)
        assertNull(Recenti.branoDa(musica("spotify:episode:abc")))
        assertNull(Recenti.branoDa(musica("")))
        assertNull(Recenti.branoDa(musica("spotify:track:abc", titolo = " ")))
    }

    @Test
    fun testoAndataERitorno() {
        val brani = listOf(Brano("Uno\tdue", "A  B", "x1"), Brano("Tre", "", "x2"))
        assertEquals(listOf(Brano("Uno due", "A B", "x1"), Brano("Tre", "", "x2")), Recenti.daTesto(Recenti.aTesto(brani)))
        assertEquals("https://open.spotify.com/track/x1", brani[0].link)
    }
}
