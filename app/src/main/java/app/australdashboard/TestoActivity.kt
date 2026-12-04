package app.australdashboard

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.australdashboard.funzioni.Archivio
import app.australdashboard.funzioni.FonteTesti
import app.australdashboard.funzioni.FonteTraduzioni
import app.australdashboard.funzioni.ChiaveDeepLNonValida
import app.australdashboard.funzioni.ContoTraduzioni
import app.australdashboard.funzioni.LimiteTraduzioni
import app.australdashboard.funzioni.Lettore
import app.australdashboard.funzioni.Musica
import app.australdashboard.funzioni.TestoBrano
import java.util.Locale
import kotlin.math.abs

class TestoActivity : Schermata() {
    private val principale = Handler(Looper.getMainLooper())
    private lateinit var brano: TextView
    private lateinit var nota: TextView
    private lateinit var tempi: LinearLayout
    private lateinit var etichettaSpostamento: TextView
    private lateinit var archivio: Archivio
    private lateinit var traduci: TextView
    private lateinit var info: TextView
    private lateinit var avviso: TextView
    private lateinit var scorrimento: ScrollView
    private lateinit var colonnaRighe: LinearLayout
    private lateinit var segui: Button
    private lateinit var playPausa: ImageView
    private lateinit var iconaTempi: ImageView
    private lateinit var barra: LinearLayout
    private lateinit var binario: FrameLayout
    private lateinit var avanzamento: View
    private var durataMs = 0L
    private var mostraTempi = false
    private var inizioX = 0f
    private var inizioY = 0f
    private var swipePossibile = false
    private var lettore: Lettore? = null
    private var chiave: String? = null
    private var branoCorrente: Musica? = null
    private var caricato: TestoBrano? = null
    private var righe: List<TextView> = emptyList()
    private var tradotte: List<TextView> = emptyList()
    private var traduzioneAccesa = false
    private var traduzione: List<String>? = null
    private var inTraduzione: TestoBrano? = null
    private var spostamento = 0L
    private var corrente = -1
    private var seguendo = true
    private var daCentrare = false
    private var dimensione = DIMENSIONE_PREDEFINITA

    private val aggiorna = object : Runnable {
        override fun run() {
            aggiornaAvanzamento()
            aggiornaRiga()
            principale.postDelayed(this, INTERVALLO_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        archivio = Archivio.di(this)
        val preferenze = getSharedPreferences(PREFERENZE, Context.MODE_PRIVATE)
        dimensione = preferenze.getFloat(CHIAVE_DIMENSIONE, DIMENSIONE_PREDEFINITA)
        traduzioneAccesa = preferenze.getBoolean(CHIAVE_TRADUZIONE, false)
        traduci = tastoDimensione("Traduci", "Traduzione in italiano", 0f).apply {
            textSize = 24f
            setOnClickListener { cambiaTraduzione() }
            visibility = View.GONE
        }
        info = tastoDimensione("Info", "Informazioni sul brano", 0f).apply {
            textSize = 24f
            setOnClickListener { apriInfo() }
            visibility = View.GONE
        }
        val dimensioni = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            isBaselineAligned = false
            addView(info, LinearLayout.LayoutParams(dp(110), dp(80)).apply { marginEnd = dp(12) })
            addView(traduci, LinearLayout.LayoutParams(dp(150), dp(80)).apply { marginEnd = dp(12) })
            addView(tastoDimensione("A−", "Testo più piccolo", -PASSO), LinearLayout.LayoutParams(dp(96), dp(80)))
            addView(tastoDimensione("A+", "Testo più grande", PASSO), LinearLayout.LayoutParams(dp(96), dp(80)).apply { marginStart = dp(12) })
        }
        brano = secondario("", 22f).apply { isSingleLine = true }
        etichettaSpostamento = secondario("", 22f).apply {
            gravity = Gravity.CENTER
            contentDescription = "Spostamento del testo"
        }
        tempi = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            addView(tastoDimensione("−0,5 s", "Testo prima", 0f).apply {
                textSize = 22f
                setOnClickListener { cambiaSpostamento(-PASSO_SPOSTAMENTO_MS) }
            }, LinearLayout.LayoutParams(dp(120), dp(64)))
            addView(etichettaSpostamento, LinearLayout.LayoutParams(dp(96), ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(tastoDimensione("+0,5 s", "Testo dopo", 0f).apply {
                textSize = 22f
                setOnClickListener { cambiaSpostamento(PASSO_SPOSTAMENTO_MS) }
            }, LinearLayout.LayoutParams(dp(120), dp(64)))
        }
        iconaTempi = tastoMusica(R.drawable.ic_cursori, "Regola i tempi del testo") {
            mostraTempi = !mostraTempi
            aggiornaTempi()
        }.apply {
            setPadding(0, dp(14), 0, dp(14))
            visibility = View.GONE
        }
        val rigaBrano = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(40), 0, dp(32), dp(8))
            addView(brano, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(tempi)
            addView(iconaTempi, LinearLayout.LayoutParams(dp(80), dp(64)).apply { marginStart = dp(12) })
            setOnClickListener {
                mostraTempi = !mostraTempi
                aggiornaTempi()
            }
        }
        nota = secondario("", 20f).apply {
            setPadding(dp(40), 0, dp(40), dp(8))
            visibility = View.GONE
        }
        avviso = testo("", 28f).apply {
            gravity = Gravity.CENTER
            setTextColor(SECONDARIO)
            setPadding(dp(40), dp(40), dp(40), dp(40))
            visibility = View.GONE
        }
        colonnaRighe = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(40), 0, dp(40), 0)
        }
        scorrimento = ScrollView(this).apply {
            setBackgroundColor(SFONDO)
            isVerticalScrollBarEnabled = false
            addView(colonnaRighe)
            addOnLayoutChangeListener { _, _, alto, _, basso, _, altoPrima, _, bassoPrima ->
                if (basso - alto != bassoPrima - altoPrima) {
                    val meta = (basso - alto) / 2
                    colonnaRighe.setPadding(dp(40), meta, dp(40), meta)
                    post { centra(false) }
                }
            }
        }
        sorvegliaTocco()
        segui = pulsante("Segui il testo") {
            seguendo = true
            segui.visibility = View.GONE
            centra(true)
        }.apply { visibility = View.GONE }
        playPausa = tastoMusica(R.drawable.ic_play, "Riproduci") { lettore?.playPausa() }
        avanzamento = View(this).apply {
            setBackgroundColor(accento)
            pivotX = 0f
            scaleX = 0f
        }
        binario = FrameLayout(this).apply {
            setBackgroundColor(LINEA)
            visibility = View.INVISIBLE
            addView(avanzamento, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        val tasti = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(tastoMusica(R.drawable.ic_precedente, "Brano precedente") { lettore?.precedente() }, LinearLayout.LayoutParams(0, dp(88), 1f))
            addView(playPausa, LinearLayout.LayoutParams(0, dp(88), 1f).apply {
                marginStart = dp(12)
                marginEnd = dp(12)
            })
            addView(tastoMusica(R.drawable.ic_successivo, "Brano successivo") { lettore?.successivo() }, LinearLayout.LayoutParams(0, dp(88), 1f))
            addView(tastoMusica(R.drawable.ic_musica, "Apri l'app della musica") { lettore?.apriApp() }, LinearLayout.LayoutParams(0, dp(88), 1f).apply { marginStart = dp(12) })
            addView(tastoMusica(R.drawable.ic_video, "Video su YouTube") { apriYoutube() }, LinearLayout.LayoutParams(0, dp(88), 1f).apply { marginStart = dp(12) })
        }
        barra = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(32), dp(8), dp(32), dp(16))
            addView(binario, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6)).apply { bottomMargin = dp(12) })
            addView(tasti)
        }
        val areaTesto = FrameLayout(this).apply {
            addView(avviso, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            addView(scorrimento, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            addView(segui, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                bottomMargin = dp(16)
            })
        }
        val radice = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(SFONDO)
            addView(intestazione("Testo", dimensioni))
            addView(rigaBrano)
            addView(nota)
            addView(areaTesto, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(barra)
        }
        setContentView(radice)
    }

    override fun onStart() {
        super.onStart()
        val permesso = Lettore.permessoConcesso(this)
        barra.visibility = if (permesso) View.VISIBLE else View.GONE
        if (!permesso) {
            mostraAvviso("Per leggere il brano in ascolto serve il permesso della musica: Impostazioni → Musica")
            return
        }
        lettore = Lettore(this) { mostraBrano(it) }.also { it.avvia() }
        principale.post(aggiorna)
    }

    override fun onStop() {
        principale.removeCallbacks(aggiorna)
        lettore?.ferma()
        lettore = null
        super.onStop()
    }

    override fun dispatchTouchEvent(evento: MotionEvent): Boolean {
        when (evento.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                inizioX = evento.rawX
                inizioY = evento.rawY
                swipePossibile = dentro(scorrimento, evento) || dentro(avviso, evento)
            }
            MotionEvent.ACTION_UP -> if (swipePossibile) {
                val direzione = direzioneSwipe(evento.rawX - inizioX, evento.rawY - inizioY, dp(SOGLIA_SWIPE_DP).toFloat())
                if (direzione != 0) {
                    if (direzione > 0) lettore?.successivo() else lettore?.precedente()
                    evento.action = MotionEvent.ACTION_CANCEL
                }
            }
        }
        return super.dispatchTouchEvent(evento)
    }

    private fun dentro(vista: View, evento: MotionEvent): Boolean {
        if (!vista.isShown) return false
        val punto = IntArray(2)
        vista.getLocationOnScreen(punto)
        return evento.rawX >= punto[0] && evento.rawX < punto[0] + vista.width &&
            evento.rawY >= punto[1] && evento.rawY < punto[1] + vista.height
    }

    private fun mostraBrano(musica: Musica?) {
        durataMs = musica?.durataMs ?: 0
        val suona = musica?.inRiproduzione == true
        playPausa.setImageResource(if (suona) R.drawable.ic_pausa else R.drawable.ic_play)
        playPausa.contentDescription = if (suona) "Metti in pausa" else "Riproduci"
        if (musica == null || musica.titolo.isEmpty()) {
            chiave = null
            branoCorrente = null
            info.visibility = View.GONE
            brano.text = ""
            mostraAvviso("Niente in riproduzione")
            return
        }
        val nuova = "${musica.titolo}|${musica.artista}"
        if (nuova == chiave) return
        chiave = nuova
        branoCorrente = musica
        info.visibility = View.VISIBLE
        brano.text = if (musica.artista.isEmpty()) musica.titolo else "${musica.titolo} · ${musica.artista}"
        mostraAvviso("Cerco il testo…")
        Thread {
            val esito = runCatching { FonteTesti.scarica(musica.titolo, musica.artista, musica.durataMs, archivio) }
            val salvato = FonteTesti.spostamento(archivio, nuova)
            runOnUiThread {
                if (isDestroyed || chiave != nuova) return@runOnUiThread
                spostamento = salvato
                val trovato = esito.getOrNull()
                when {
                    esito.isFailure -> mostraAvviso("Testo non raggiungibile: controlla la connessione")
                    trovato == null || (trovato.righe.isEmpty() && !trovato.strumentale) -> mostraAvviso("Testo non disponibile per questo brano")
                    trovato.strumentale -> mostraAvviso("Brano strumentale")
                    else -> mostraTesto(trovato)
                }
            }
        }.start()
    }

    private fun apriInfo() {
        val musica = branoCorrente ?: return
        startActivity(
            Intent(this, SulBranoActivity::class.java)
                .putExtra(SulBranoActivity.TITOLO, musica.titolo)
                .putExtra(SulBranoActivity.ARTISTA, musica.artista),
        )
    }

    private fun apriYoutube() {
        val musica = branoCorrente ?: return
        val ricerca = "${musica.titolo} ${musica.artista}".trim()
        try {
            startActivity(Intent(Intent.ACTION_SEARCH).setPackage("com.google.android.youtube").putExtra("query", ricerca))
        } catch (e: ActivityNotFoundException) {
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(ricerca))))
            }
        }
    }

    private fun mostraAvviso(messaggio: String) {
        caricato = null
        righe = emptyList()
        tradotte = emptyList()
        traduzione = null
        traduci.visibility = View.GONE
        aggiornaTempi()
        mostraNota("")
        corrente = -1
        colonnaRighe.removeAllViews()
        avviso.text = messaggio
        avviso.visibility = View.VISIBLE
        scorrimento.visibility = View.GONE
        segui.visibility = View.GONE
    }

    private fun mostraTesto(nuovo: TestoBrano) {
        caricato = nuovo
        corrente = -1
        seguendo = true
        traduzione = null
        avviso.visibility = View.GONE
        scorrimento.visibility = View.VISIBLE
        segui.visibility = View.GONE
        colonnaRighe.removeAllViews()
        val colore = if (nuovo.sincronizzato) SPENTA else Color.WHITE
        val originali = mutableListOf<TextView>()
        val traduzioni = mutableListOf<TextView>()
        nuovo.righe.forEach { riga ->
            val originale = rigaTesto(riga.testo.ifEmpty { "♪" }, colore, Typeface.DEFAULT_BOLD)
            val tradotta = rigaTesto("", colore, Typeface.DEFAULT).apply {
                setPadding(dp(24), dp(10), 0, dp(10))
                visibility = View.GONE
            }
            LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(originale, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                addView(tradotta, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                if (nuovo.sincronizzato) {
                    setOnClickListener {
                        lettore?.vaiA((riga.ms + spostamento).coerceAtLeast(0))
                        seguendo = true
                        segui.visibility = View.GONE
                    }
                }
            }.also { colonnaRighe.addView(it, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)) }
            originali.add(originale)
            traduzioni.add(tradotta)
        }
        righe = originali
        tradotte = traduzioni
        traduci.visibility = View.VISIBLE
        aggiornaTempi()
        mostraSpostamento()
        aggiornaTasto()
        mostraNota("")
        if (traduzioneAccesa) caricaTraduzione()
        scorrimento.scrollTo(0, 0)
        daCentrare = true
        aggiornaRiga()
    }

    private fun rigaTesto(contenuto: String, colore: Int, carattere: Typeface): TextView = TextView(this).apply {
        text = contenuto
        textSize = dimensione
        typeface = carattere
        setTextColor(colore)
        setPadding(0, dp(10), 0, dp(10))
    }

    private fun cambiaTraduzione() {
        traduzioneAccesa = !traduzioneAccesa
        getSharedPreferences(PREFERENZE, Context.MODE_PRIVATE).edit().putBoolean(CHIAVE_TRADUZIONE, traduzioneAccesa).apply()
        aggiornaTasto()
        if (traduzioneAccesa) caricaTraduzione() else mostraTraduzione()
    }

    private fun aggiornaTasto() {
        traduci.setTextColor(if (traduzioneAccesa) accento else Color.WHITE)
        (traduci.background as GradientDrawable).setStroke(if (traduzioneAccesa) dp(2) else 0, accento)
    }

    private fun caricaTraduzione() {
        val attuale = caricato ?: return
        val perBrano = chiave ?: return
        if (traduzione != null) {
            mostraTraduzione()
            return
        }
        if (inTraduzione === attuale) return
        inTraduzione = attuale
        mostraNota("Traduco…")
        val email = getSharedPreferences(PREFERENZE, Context.MODE_PRIVATE).getString(CHIAVE_EMAIL, "").orEmpty()
        val deepl = getSharedPreferences(PREFERENZE, Context.MODE_PRIVATE).getString(CHIAVE_DEEPL, "").orEmpty().trim()
        Thread {
            val esito = runCatching {
                FonteTraduzioni.traduci(perBrano, attuale.righe.map { it.testo }, email, archivio, deepl) { ContoTraduzioni.aggiungi(applicationContext, it) }
            }
            runOnUiThread {
                if (inTraduzione === attuale) inTraduzione = null
                if (isDestroyed || chiave != perBrano || caricato !== attuale) return@runOnUiThread
                val errore = esito.exceptionOrNull()
                when {
                    errore is ChiaveDeepLNonValida -> mostraNota("La chiave di DeepL non è valida")
                    errore is LimiteTraduzioni && deepl.isNotEmpty() -> mostraNota("Limite di DeepL raggiunto per questo mese")
                    errore is LimiteTraduzioni -> mostraNota(
                        if (email.isBlank()) "Traduzioni di oggi finite: con un'email in Impostazioni → Musica se ne hanno di più"
                        else "Traduzioni di oggi finite",
                    )
                    errore != null -> mostraNota("Traduzione non raggiungibile: controlla la connessione")
                    esito.getOrNull() == null -> {
                        traduci.visibility = View.GONE
                        mostraNota("")
                    }
                    else -> {
                        traduzione = esito.getOrNull()
                        mostraNota("")
                        mostraTraduzione()
                    }
                }
            }
        }.start()
    }

    private fun mostraTraduzione() {
        val testi = traduzione
        val visibile = traduzioneAccesa && testi != null
        tradotte.forEachIndexed { i, vista ->
            vista.text = testi?.getOrNull(i).orEmpty()
            vista.visibility = if (visibile) View.VISIBLE else View.GONE
        }
        if (!traduzioneAccesa) mostraNota("")
        scorrimento.post { centra(false) }
    }

    private fun cambiaSpostamento(passo: Long) {
        val perBrano = chiave ?: return
        spostamento = (spostamento + passo).coerceIn(-SPOSTAMENTO_MASSIMO_MS, SPOSTAMENTO_MASSIMO_MS)
        mostraSpostamento()
        aggiornaRiga()
        val valore = spostamento
        Thread { FonteTesti.salvaSpostamento(archivio, perBrano, valore) }.start()
    }

    private fun aggiornaTempi() {
        val sincronizzato = caricato?.sincronizzato == true
        tempi.visibility = if (mostraTempi && sincronizzato) View.VISIBLE else View.GONE
        iconaTempi.visibility = if (sincronizzato) View.VISIBLE else View.GONE
        iconaTempi.imageTintList = ColorStateList.valueOf(if (mostraTempi) accento else Color.WHITE)
    }

    private fun mostraSpostamento() {
        etichettaSpostamento.text = if (spostamento == 0L) "0 s" else String.format(Locale.ITALY, "%+.1f s", spostamento / 1000.0)
    }

    private fun mostraNota(messaggio: String) {
        nota.text = messaggio
        nota.visibility = if (messaggio.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun aggiornaAvanzamento() {
        val posizione = lettore?.posizioneMs()
        if (posizione == null || durataMs <= 0) {
            binario.visibility = View.INVISIBLE
            return
        }
        binario.visibility = View.VISIBLE
        avanzamento.scaleX = (posizione.toFloat() / durataMs).coerceIn(0f, 1f)
    }

    private fun aggiornaRiga() {
        val attuale = caricato ?: return
        val posizione = lettore?.posizioneMs() ?: return
        if (!attuale.sincronizzato) {
            if (seguendo) scorrimentoProporzionale(posizione, durataMs, colonnaRighe.height - scorrimento.height)?.let { scorrimento.scrollTo(0, it) }
            return
        }
        val indice = FonteTesti.rigaCorrente(attuale.righe, posizione - spostamento)
        if (daCentrare && seguendo && indice == corrente && righe.firstOrNull()?.isLaidOut == true) {
            daCentrare = false
            centra(false)
        }
        if (indice == corrente) return
        righe.getOrNull(corrente)?.setTextColor(SPENTA)
        tradotte.getOrNull(corrente)?.setTextColor(SPENTA)
        righe.getOrNull(indice)?.setTextColor(Color.WHITE)
        tradotte.getOrNull(indice)?.setTextColor(Color.WHITE)
        corrente = indice
        if (seguendo) centra(true)
    }

    private fun centra(animato: Boolean) {
        val riga = righe.getOrNull(corrente.coerceAtLeast(0))?.parent as? View ?: return
        if (caricato?.sincronizzato != true) return
        val meta = scorrimento.height / 2
        val destinazione = (riga.top + riga.height / 2 - meta).coerceAtLeast(0)
        if (animato) scorrimento.smoothScrollTo(0, destinazione) else scorrimento.scrollTo(0, destinazione)
    }

    private fun sorvegliaTocco() {
        val soglia = ViewConfiguration.get(this).scaledTouchSlop
        var inizio = 0f
        scorrimento.setOnTouchListener { _, evento ->
            when (evento.actionMasked) {
                MotionEvent.ACTION_DOWN -> inizio = evento.y
                MotionEvent.ACTION_MOVE -> if (seguendo && abs(evento.y - inizio) > soglia && caricato != null) {
                    seguendo = false
                    segui.visibility = View.VISIBLE
                }
            }
            false
        }
    }

    private fun tastoDimensione(etichetta: String, descrizione: String, passo: Float): TextView = TextView(this).apply {
        text = etichetta
        textSize = 30f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        contentDescription = descrizione
        background = GradientDrawable().apply {
            setColor(SCHEDA)
            cornerRadius = dp(14).toFloat()
        }
        setOnClickListener { cambiaDimensione(passo) }
    }

    private fun tastoMusica(icona: Int, descrizione: String, azione: () -> Unit): ImageView = ImageView(this).apply {
        setImageResource(icona)
        imageTintList = ColorStateList.valueOf(Color.WHITE)
        setPadding(0, dp(20), 0, dp(20))
        contentDescription = descrizione
        background = GradientDrawable().apply {
            setColor(SCHEDA)
            cornerRadius = dp(14).toFloat()
        }
        setOnClickListener { azione() }
    }

    private fun cambiaDimensione(passo: Float) {
        val nuova = (dimensione + passo).coerceIn(DIMENSIONE_MINIMA, DIMENSIONE_MASSIMA)
        if (nuova == dimensione) return
        dimensione = nuova
        getSharedPreferences(PREFERENZE, Context.MODE_PRIVATE).edit().putFloat(CHIAVE_DIMENSIONE, nuova).apply()
        righe.forEach { it.textSize = nuova }
        tradotte.forEach { it.textSize = nuova }
        scorrimento.post { centra(false) }
    }

    companion object {
        const val PREFERENZE = "testi"
        const val CHIAVE_EMAIL = "email"
        const val CHIAVE_GENIUS = "genius"
        const val CHIAVE_DEEPL = "deepl"
        private const val CHIAVE_DIMENSIONE = "dimensione"
        private const val CHIAVE_TRADUZIONE = "traduzione"
        private const val DIMENSIONE_PREDEFINITA = 34f
        private const val DIMENSIONE_MINIMA = 22f
        private const val DIMENSIONE_MASSIMA = 58f
        private const val PASSO = 4f
        private const val PASSO_SPOSTAMENTO_MS = 500L
        private const val SPOSTAMENTO_MASSIMO_MS = 10_000L
        private const val INTERVALLO_MS = 200L
        private const val SOGLIA_SWIPE_DP = 160
        private const val SPENTA = 0xFF5E636C.toInt()
    }
}

fun scorrimentoProporzionale(posizioneMs: Long, durataMs: Long, corsa: Int): Int? {
    if (durataMs <= 0 || corsa <= 0) return null
    return (corsa * (posizioneMs.toDouble() / durataMs).coerceIn(0.0, 1.0)).toInt()
}

fun direzioneSwipe(dx: Float, dy: Float, soglia: Float): Int = when {
    abs(dx) < soglia || abs(dx) < 2 * abs(dy) -> 0
    dx < 0 -> 1
    else -> -1
}
