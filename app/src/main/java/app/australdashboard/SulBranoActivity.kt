package app.australdashboard

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.australdashboard.funzioni.Archivio
import app.australdashboard.funzioni.ChiaveDeepLNonValida
import app.australdashboard.funzioni.ContoTraduzioni
import app.australdashboard.funzioni.FonteGenius
import app.australdashboard.funzioni.FonteWikipedia
import app.australdashboard.funzioni.LimiteTraduzioni
import app.australdashboard.funzioni.Lettore
import app.australdashboard.funzioni.Musica
import app.australdashboard.funzioni.TokenGeniusNonValido
import app.australdashboard.funzioni.TraduzioneInfo
import app.australdashboard.funzioni.VoceWikipedia

class SulBranoActivity : Schermata() {
    private class Pannello(val corpo: TextView, val fonte: TextView, val riprova: Button)

    private lateinit var titolo: String
    private lateinit var artista: String
    private lateinit var archivio: Archivio
    private lateinit var token: String
    private lateinit var email: String
    private lateinit var deepl: String
    private lateinit var traduci: TextView
    private lateinit var nota: TextView
    private lateinit var brano: TextView
    private lateinit var contenuto: LinearLayout
    private var lettore: Lettore? = null
    private lateinit var pannelloGenius: Pannello
    private lateinit var pannelloWikipedia: Pannello
    private var genius: String? = null
    private var voce: VoceWikipedia? = null
    private var geniusTradotto: String? = null
    private var voceTradotta: VoceWikipedia? = null
    private var traduzioneAccesa = false
    private var inTraduzione = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        titolo = intent.getStringExtra(TITOLO).orEmpty()
        artista = intent.getStringExtra(ARTISTA).orEmpty()
        if (titolo.isEmpty()) {
            finish()
            return
        }
        archivio = Archivio.di(this)
        val preferenze = getSharedPreferences(TestoActivity.PREFERENZE, Context.MODE_PRIVATE)
        token = preferenze.getString(TestoActivity.CHIAVE_GENIUS, "").orEmpty().trim()
        email = preferenze.getString(TestoActivity.CHIAVE_EMAIL, "").orEmpty()
        deepl = preferenze.getString(TestoActivity.CHIAVE_DEEPL, "").orEmpty().trim()
        traduci = TextView(this).apply {
            text = "Traduci"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            contentDescription = "Traduzione in italiano"
            background = GradientDrawable().apply {
                setColor(SCHEDA)
                cornerRadius = dp(14).toFloat()
            }
            visibility = View.GONE
            setOnClickListener { cambiaTraduzione() }
        }
        val radice = pagina("Sul brano", traduci.also { it.layoutParams = LinearLayout.LayoutParams(dp(150), dp(80)) })
        contenuto = radice
        brano = secondario("", 22f).apply { isSingleLine = true }
        radice.addView(brano)
        nota = secondario("", 20f).apply { visibility = View.GONE }
        radice.addView(nota)
        radice.addView(sezione("Genius"))
        pannelloGenius = pannello(radice) { caricaGenius() }
        radice.addView(sezione("Wikipedia"))
        pannelloWikipedia = pannello(radice) { caricaWikipedia() }
        carica()
    }

    override fun onStart() {
        super.onStart()
        lettore = Lettore(this) { cambiaBrano(it) }.also { it.avvia() }
    }

    override fun onStop() {
        lettore?.ferma()
        lettore = null
        super.onStop()
    }

    private fun cambiaBrano(musica: Musica?) {
        if (musica == null || musica.titolo.isEmpty()) return
        if (musica.titolo == titolo && musica.artista == artista) return
        titolo = musica.titolo
        artista = musica.artista
        genius = null
        voce = null
        geniusTradotto = null
        voceTradotta = null
        mostraNota("")
        aggiornaTraduci()
        (contenuto.parent as? ScrollView)?.scrollTo(0, 0)
        carica()
    }

    private fun carica() {
        brano.text = if (artista.isEmpty()) titolo else "$titolo · $artista"
        caricaGenius()
        caricaWikipedia()
    }

    private fun stessoBrano(t: String, a: String) = !isDestroyed && t == titolo && a == artista

    private fun pannello(radice: LinearLayout, riprova: () -> Unit): Pannello {
        val corpo = testo("", 26f)
        val fonte = secondario("", 18f).apply { visibility = View.GONE }
        val tasto = pulsante("Riprova", true) { riprova() }.apply { visibility = View.GONE }
        radice.addView(scheda().apply {
            setPadding(dp(20), dp(12), dp(20), dp(12))
            addView(corpo)
            addView(fonte)
            addView(tasto)
        })
        return Pannello(corpo, fonte, tasto)
    }

    private fun mostra(pannello: Pannello, contenuto: CharSequence, fonte: String? = null, riprova: Boolean = false) {
        pannello.corpo.text = contenuto
        pannello.fonte.text = fonte.orEmpty()
        pannello.fonte.visibility = if (fonte == null) View.GONE else View.VISIBLE
        pannello.riprova.visibility = if (riprova) View.VISIBLE else View.GONE
    }

    private fun caricaGenius() {
        if (token.isEmpty()) {
            mostra(pannelloGenius, "Inserisci il token in Impostazioni → Token di Genius")
            return
        }
        mostra(pannelloGenius, "Carico…")
        val t = titolo
        val a = artista
        Thread {
            val esito = runCatching { FonteGenius.scarica(t, a, token, archivio) }
            runOnUiThread {
                if (!stessoBrano(t, a)) return@runOnUiThread
                val errore = esito.exceptionOrNull()
                val trovato = esito.getOrNull()
                genius = trovato
                geniusTradotto = null
                when {
                    errore is TokenGeniusNonValido -> mostra(pannelloGenius, "Il token di Genius non è valido")
                    errore != null -> mostra(pannelloGenius, "Non riesco a scaricare", riprova = true)
                    trovato == null -> mostra(pannelloGenius, "Niente su questo brano")
                    else -> ridisegna()
                }
                aggiornaTraduci()
                if (trovato != null && traduzioneAccesa) traduciMancanti()
            }
        }.start()
    }

    private fun caricaWikipedia() {
        mostra(pannelloWikipedia, "Carico…")
        val t = titolo
        val a = artista
        Thread {
            val esito = runCatching { FonteWikipedia.scarica(t, a, archivio) }
            runOnUiThread {
                if (!stessoBrano(t, a)) return@runOnUiThread
                val trovata = esito.getOrNull()
                voce = trovata
                voceTradotta = null
                when {
                    esito.isFailure -> mostra(pannelloWikipedia, "Non riesco a scaricare", riprova = true)
                    trovata == null -> mostra(pannelloWikipedia, "Niente su questo brano")
                    else -> ridisegna()
                }
                aggiornaTraduci()
                if (trovata != null && traduzioneAccesa) traduciMancanti()
            }
        }.start()
    }

    private fun ridisegna() {
        genius?.let { mostra(pannelloGenius, if (traduzioneAccesa) geniusTradotto ?: it else it, "Da Genius") }
        voce?.let {
            val mostrata = if (traduzioneAccesa) voceTradotta ?: it else it
            val testoVoce = SpannableStringBuilder()
            mostrata.sezioni.forEach { (sezione, corpo) ->
                if (testoVoce.isNotEmpty()) testoVoce.append("\n\n")
                if (sezione.isNotEmpty()) testoVoce.append(sezione, StyleSpan(Typeface.BOLD), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE).append("\n")
                testoVoce.append(corpo)
            }
            mostra(pannelloWikipedia, testoVoce, "Da Wikipedia, voce «${it.titolo}», CC BY-SA")
        }
        traduci.setTextColor(if (traduzioneAccesa) accento else Color.WHITE)
        (traduci.background as GradientDrawable).setStroke(if (traduzioneAccesa) dp(2) else 0, accento)
    }

    private fun aggiornaTraduci() {
        traduci.visibility = if (genius != null || voce?.lingua == "en") View.VISIBLE else View.GONE
    }

    private fun mostraNota(messaggio: String) {
        nota.text = messaggio
        nota.visibility = if (messaggio.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun cambiaTraduzione() {
        if (inTraduzione) return
        traduzioneAccesa = !traduzioneAccesa
        mostraNota("")
        ridisegna()
        if (traduzioneAccesa) traduciMancanti()
    }

    private fun traduciMancanti() {
        if (inTraduzione) return
        val daGenius = genius?.takeIf { geniusTradotto == null }
        val daVoce = voce?.takeIf { it.lingua == "en" && voceTradotta == null }
        if (daGenius == null && daVoce == null) return
        inTraduzione = true
        mostraNota("Traduco…")
        val t = titolo
        val a = artista
        Thread {
            val esito = runCatching {
                val conta = { caratteri: Int -> ContoTraduzioni.aggiungi(applicationContext, caratteri) }
                if (daGenius != null) TraduzioneInfo.traduci("genius|$t|$a", daGenius, email, archivio, deepl, conta) ?: daGenius
                else TraduzioneInfo.traduci("wikipedia|$t|$a", daVoce!!, email, archivio, deepl, conta) ?: daVoce
            }
            runOnUiThread {
                inTraduzione = false
                if (isDestroyed) return@runOnUiThread
                if (!stessoBrano(t, a)) {
                    traduciMancanti()
                    return@runOnUiThread
                }
                val errore = esito.exceptionOrNull()
                if (errore != null) {
                    if (geniusTradotto == null && voceTradotta == null) traduzioneAccesa = false
                    mostraNota(
                        when {
                            errore is ChiaveDeepLNonValida -> "La chiave di DeepL non è valida"
                            errore is LimiteTraduzioni && deepl.isNotEmpty() -> "Limite di DeepL raggiunto per questo mese"
                            errore is LimiteTraduzioni -> "Limite di traduzioni raggiunto per oggi"
                            else -> "Non riesco a tradurre"
                        },
                    )
                    ridisegna()
                    return@runOnUiThread
                }
                val tradotto = esito.getOrNull()
                if (tradotto is String && genius === daGenius) geniusTradotto = tradotto
                if (tradotto is VoceWikipedia && voce === daVoce) voceTradotta = tradotto
                mostraNota("")
                ridisegna()
                traduciMancanti()
            }
        }.start()
    }

    companion object {
        const val TITOLO = "titolo"
        const val ARTISTA = "artista"
    }
}
