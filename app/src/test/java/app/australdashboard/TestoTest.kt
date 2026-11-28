package app.australdashboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TestoTest {

    @Test
    fun scorreInProporzioneAlBrano() {
        assertEquals(0, scorrimentoProporzionale(0, 200_000, 3000))
        assertEquals(1500, scorrimentoProporzionale(100_000, 200_000, 3000))
        assertEquals(3000, scorrimentoProporzionale(250_000, 200_000, 3000))
    }

    @Test
    fun senzaDurataOCorsaNonScorre() {
        assertNull(scorrimentoProporzionale(10_000, 0, 3000))
        assertNull(scorrimentoProporzionale(10_000, 200_000, 0))
    }

    @Test
    fun swipeVersoSinistraVaAlSuccessivo() {
        assertEquals(1, direzioneSwipe(-300f, 20f, 200f))
        assertEquals(-1, direzioneSwipe(300f, -20f, 200f))
    }

    @Test
    fun swipeCortoOObliquoNonConta() {
        assertEquals(0, direzioneSwipe(-150f, 0f, 200f))
        assertEquals(0, direzioneSwipe(-300f, 200f, 200f))
    }
}
