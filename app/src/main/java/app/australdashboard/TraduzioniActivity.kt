package app.australdashboard

import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import app.australdashboard.funzioni.ChiaveDeepLNonValida
import app.australdashboard.funzioni.ContoTraduzioni
import app.australdashboard.funzioni.FonteTraduzioni
import app.australdashboard.funzioni.migliaia

class TraduzioniActivity : Schermata() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val radice = pagina("Traduzione dei testi")
        val preferenze = getSharedPreferences(TestoActivity.PREFERENZE, Context.MODE_PRIVATE)
        radice.addView(secondario("Con la chiave di DeepL (deepl.com, piano «DeepL API Free», gratis fino al limite mensile) tutte le traduzioni passano da DeepL. La chiave resta su questo box e va solo a DeepL."))
        val chiave = preferenze.getString(TestoActivity.CHIAVE_DEEPL, "").orEmpty().trim()
        val deepl = campo(if (chiave.isNotEmpty()) "Chiave nuova (quella salvata resta nascosta)" else "Chiave di DeepL", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        radice.addView(deepl)
        radice.addView(secondario("Senza la chiave le traduzioni arrivano da MyMemory: senza email circa 3 brani al giorno, con l'email circa 30. L'email resta su questo box e va solo a MyMemory."))
        val salvata = preferenze.getString(TestoActivity.CHIAVE_EMAIL, "").orEmpty()
        val email = campo("Email (facoltativa)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS).apply {
            setText(salvata)
        }
        radice.addView(email)
        radice.addView(pulsante("Salva") {
            val scritta = email.text.toString().trim()
            if (scritta.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(scritta).matches()) {
                email.error = "Email non valida"
                return@pulsante
            }
            val scrittaChiave = deepl.text.toString().trim()
            val modifica = preferenze.edit().putString(TestoActivity.CHIAVE_EMAIL, scritta)
            if (scrittaChiave.isNotEmpty()) modifica.putString(TestoActivity.CHIAVE_DEEPL, scrittaChiave)
            modifica.apply()
            finish()
        })
        if (chiave.isNotEmpty()) radice.addView(pulsante("Togli la chiave", true) {
            preferenze.edit().remove(TestoActivity.CHIAVE_DEEPL).apply()
            finish()
        })
        val uso = secondario("")
        radice.addView(uso)
        if (chiave.isEmpty()) {
            val limite = if (salvata.isBlank()) 5_000L else 50_000L
            uso.text = "MyMemory, oggi: circa ${migliaia(ContoTraduzioni.oggi(this).toLong())} di ${migliaia(limite)} caratteri"
        } else {
            uso.text = "Leggo l'uso…"
            Thread {
                val esito = runCatching { FonteTraduzioni.uso(chiave) }
                runOnUiThread {
                    if (isDestroyed) return@runOnUiThread
                    val errore = esito.exceptionOrNull()
                    val valori = esito.getOrNull()
                    uso.text = when {
                        errore is ChiaveDeepLNonValida -> "La chiave di DeepL non è valida"
                        valori == null -> "Non riesco a leggere l'uso"
                        else -> "DeepL, questo mese: ${migliaia(valori.first)} di ${migliaia(valori.second)} caratteri"
                    }
                }
            }.start()
        }
    }
}
