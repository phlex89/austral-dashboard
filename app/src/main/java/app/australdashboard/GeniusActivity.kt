package app.australdashboard

import android.content.Context
import android.os.Bundle
import android.text.InputType

class GeniusActivity : Schermata() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val radice = pagina("Token di Genius")
        val preferenze = getSharedPreferences(TestoActivity.PREFERENZE, Context.MODE_PRIVATE)
        radice.addView(secondario("Crea un account gratuito su genius.com/api-clients e genera un «Client Access Token»: incollalo qui sotto."))
        radice.addView(secondario("Il token resta su questo box e va solo a Genius."))
        val salvato = preferenze.getString(TestoActivity.CHIAVE_GENIUS, "").orEmpty().isNotBlank()
        val token = campo(if (salvato) "Token nuovo (quello salvato resta nascosto)" else "Token di Genius", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        radice.addView(token)
        radice.addView(pulsante("Salva") {
            val scritto = token.text.toString().trim()
            if (scritto.isNotEmpty()) preferenze.edit().putString(TestoActivity.CHIAVE_GENIUS, scritto).apply()
            finish()
        })
        if (salvato) radice.addView(pulsante("Togli il token", true) {
            preferenze.edit().remove(TestoActivity.CHIAVE_GENIUS).apply()
            finish()
        })
    }
}
