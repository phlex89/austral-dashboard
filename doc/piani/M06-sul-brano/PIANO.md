---
milestone: M06
stato: in-corso
data: 2026-12-02
lettori: entrambi
---

# M06 · Sul brano

## In una pagina

Dalla schermata del testo un tasto **Info** apre una pagina nuova, «Sul brano», con quello che si trova sul brano in ascolto: il significato e la storia. Le fonti sono due, scelte dall'utente il 2026-12-02 (`DOMANDE.md`).

| Fonte | Cosa mostra | Cosa serve |
|---|---|---|
| Genius | La descrizione del brano scritta dalla community, spesso con il significato. In inglese | Un token gratuito, creato dall'utente su genius.com/api-clients e inserito in Impostazioni → Musica |
| Wikipedia | La voce del brano: prima in italiano, se non c'è in inglese | Niente |

Come si comporta:

- La pagina mostra prima Genius, poi Wikipedia, con i caratteri grandi delle altre schermate.
- Scarica solo quando la apri; poi il brano resta salvato sul box, come i testi.
- Resta sul brano con cui l'hai aperta, anche se intanto la musica cambia.
- Una voce di Wikipedia si mostra solo se è davvero quella del brano (stesso titolo, e nel testo compare l'artista). Altrimenti «Nessuna voce trovata».
- Dalla voce si tolgono gli elenchi (tracce, classifiche, formazione, note).
- Senza token la sezione Genius dice dove inserirlo; Wikipedia funziona lo stesso.
- **Traduci** traduce in italiano Genius e, se la voce è in inglese, Wikipedia. Traduce solo quando lo tocchi; il brano tradotto resta salvato e non si conta di nuovo.
- Il token resta solo sul box: mai nel repository.

Limiti da sapere: molti brani su Genius non hanno una descrizione e Wikipedia copre solo i brani noti, quindi a volte la pagina avrà una sezione sola o nessuna. La traduzione usa MyMemory e divide il limite con i testi; una voce lunga di Wikipedia in inglese può superare da sola il limite del giorno. È una traduzione automatica: comprensibile, non elegante.

Genius è stato provato il 2026-12-02 con il token dell'utente: ricerca e descrizione funzionano.

Il piano aggiunge due schermate al manifest: prima di pubblicare si prova sull'emulatore che la versione nuova riceva ancora l'aggiornamento successivo.

Si chiude quando la versione è pubblicata e il box l'ha ricevuta.

## Per chi esegue

**Strade considerate.** (1) Pagina nativa che scarica il testo dalle API: scelta. (2) Aprire i siti nel browser: caratteri piccoli, banner, pubblicità, illeggibile in auto. (3) Un pannello dentro `TestoActivity`: la schermata ha già scorrimento, swipe e barra della musica, una pagina a parte non li tocca.

**Verificato il 2026-12-02 dal Mac.**
- `https://it.wikipedia.org/w/api.php?action=query&format=json&list=search&srlimit=5&srsearch=<titolo> <artista>` trova la voce del brano, ma non sempre per prima: «Stick Season Noah Kahan» dà `Noah Kahan`, `Stick Season` (album), `Stick Season (singolo)`; «La cura Franco Battiato» dà `La cura (singolo Franco Battiato)`, `La cura (album Franco Battiato)`.
- `action=query&prop=extracts&explaintext=1&redirects=1&titles=<titolo>` dà il testo intero, con le sezioni come `== Titolo ==` e `=== Sottotitolo ===`.
- Senza `User-Agent` proprio e con richieste a raffica Wikipedia risponde con una pagina non JSON: usare lo `User-Agent` di `FonteTesti` e trattare la risposta non JSON come errore di rete.

**Verificato il 2026-12-02 con il token dell'utente.** Genius: `GET https://api.genius.com/search?q=<titolo> <artista>` con `Authorization: Bearer <token>` → `response.hits[].result` con `id`, `title`, `primary_artist.name`; `GET https://api.genius.com/songs/<id>?text_format=plain` → `response.song.description.plain`, che vale `?` quando la descrizione manca; 401 con token sbagliato. Dopo il brano giusto la ricerca dà cover, versioni live e traduzioni. Il token di prova è `GENIUS_TOKEN` in `.env`, ignorato da git.

**Codice.**

- *`funzioni/Info.kt`* (nuovo). Titolo e artista per le ricerche: `FonteTesti.titoloPulito(titolo)` e il primo artista (`substringBefore(',')`), come in `FonteTesti.scarica`. `normalizza`: minuscolo, senza accenti (`Normalizer` NFD), senza punteggiatura, spazi singoli.
  - `FonteWikipedia.scarica(titolo, artista, archivio)`: prova `it`, poi `en`. `scegliVoce(json, titolo)` (pura): tiene i risultati il cui titolo senza la parentesi finale, normalizzato, è uguale al titolo normalizzato; scarta quelli con `album`, `film` o `disambigua`/`disambiguation` nella parentesi; preferisce quelli con una parentesi, poi l'ordine della ricerca. Scaricato l'estratto, lo accetta solo se, normalizzato, contiene il primo artista normalizzato; altrimenti prova il candidato successivo. `sezioni(estratto)` (pura): divide per `== … ==` (le `=== … ===` restano righe di sottotitolo dentro la sezione), toglie le sezioni vuote e quelle con titolo in un elenco fisso (it: Tracce, Classifiche, Certificazioni, Formazione, Crediti, Note, Bibliografia, Voci correlate, Altri progetti, Collegamenti esterni; en: Track listing, Charts, Certifications, Personnel, Credits and personnel, Release history, Notes, References, See also, External links), e si ferma a 15 000 caratteri a fine sezione. Esito: `VoceWikipedia(titolo, lingua, sezioni: List<Pair<String, String>>)`.
  - `FonteGenius.scarica(titolo, artista, token, archivio)`: `scegliBrano(json, titolo, artista)` (pura): il primo risultato con titolo normalizzato uguale e `primary_artist.name` normalizzato che contiene il primo artista o ne è contenuto. `descrizione(json)` (pura): `null` se vuota o `?`. 401 → `TokenGeniusNonValido`.
  - Archivio e memoria come `FonteTesti`: chiavi `wikipedia|<titolo>|<artista>` e `genius|<titolo>|<artista>`, scritte solo se trovato; gli ultimi 20 esiti in memoria, anche i «non trovato»; un errore di rete non si memorizza. Il «non trovato» di Genius senza token non si memorizza.
  - `Archivio.MASSIMO_FILE` da 300 a 500: le chiavi per brano passano da tre a cinque.
- *`SulBranoActivity.kt`* (nuovo, `Schermata`). Extra `titolo`, `artista`. `pagina("Sul brano")`, riga «titolo · artista», poi `sezione("Genius")` e `sezione("Wikipedia")`, ognuna con un testo a 26 sp in una `scheda()`. Due thread, uno per fonte; ogni sezione passa da «Carico…» a: il testo, «Niente su questo brano», oppure «Non riesco a scaricare» con `pulsante("Riprova")`. Genius senza token: «Inserisci il token in Impostazioni → Token di Genius»; con `TokenGeniusNonValido`: «Il token di Genius non è valido». Sotto ogni testo la fonte: «Da Genius» e «Da Wikipedia, voce «<titolo>», CC BY-SA». I richiami dei thread non toccano le viste dopo `onDestroy`.
- *Traduzione.* In `Testi.kt`, `FonteTraduzioni.frasi(testo)` (pura): divide un paragrafo in pezzi di al massimo 450 byte, tagliando a fine frase (`. `, `! `, `? `), altrimenti all'ultimo spazio. `SulBranoActivity` ha in intestazione il tasto «Traduci», visibile quando Genius ha un testo o la voce di Wikipedia è `en`. Un tocco traduce in un thread, una fonte alla volta, con `FonteTraduzioni.traduci` (chiavi `genius|<titolo>|<artista>` e `wikipedia|<titolo>|<artista>`, che nell'`Archivio` diventano `traduzione|genius|…` e `traduzione|wikipedia|…`): le righe sono i pezzi di `frasi` di ogni paragrafo, e la risposta si ricompone paragrafo per paragrafo; i titoli delle sezioni si traducono come righe. Un altro tocco torna all'originale; la scelta non si salva. `LimiteTraduzioni` → nota «Limite di traduzioni raggiunto per oggi», l'originale resta. Email da `testi`/`email` come in `TestoActivity`.
- *`TestoActivity.kt`*. Tasto «Info» accanto a «Traduci», fatto con `tastoDimensione`; visibile quando c'è un brano, anche se il testo non è disponibile. Apre `SulBranoActivity` con titolo e artista del brano mostrato.
- *`GeniusActivity.kt`* (nuovo, sul modello di `TraduzioniActivity`). Campo «Token di Genius», «Salva» (testo ripulito dagli spazi; vuoto = toglie). Preferenze `testi`, chiave `genius`. Spiega in due righe dove si crea il token e che resta sul box.
- *`ImpostazioniActivity.kt`*. In Musica la riga «Token di Genius» (`ic_info`), con valore «inserito» o «manca»: mai il token.
- *Manifest*. `SulBranoActivity` e `GeniusActivity` non esportate; `GeniusActivity` con `adjustResize`.
- *Test*. `funzioni/InfoTest.kt`: `scegliVoce` con i due casi verificati sopra, `sezioni` con sezioni da togliere e sottotitoli, `scegliBrano`, `descrizione` con `?`. In `TestiTest`: `frasi` con un paragrafo corto, uno lungo e una frase sola oltre i 450 byte.

**Prove sull'emulatore `box`.** Brano finto con `provamusica` (riferimento, «Prove»): «La cura» di Franco Battiato (voce italiana), un brano con sola voce inglese, un brano sconosciuto (nessuna voce), senza token, con token sbagliato, con token giusto, senza rete dopo una prima apertura (deve leggere dall'archivio), «Traduci» su Genius e su una voce inglese, e di nuovo dopo aver riaperto la pagina (dall'archivio, senza richieste).

**Passi.**

- [x] Token dall'utente e prova di Genius con `curl`.
- [x] `Info.kt` con i test.
- [x] `frasi` con i test e «Traduci» nella pagina.
- [x] `SulBranoActivity`, tasto «Info», `GeniusActivity`, riga in Impostazioni, manifest.
- [x] Prove sull'emulatore.
- [x] Guida, riferimento, decisioni (le due fonti e perché; il token solo sul box).
- [x] Prova della catena di aggiornamento sull'emulatore (manifest cambiato).
- [x] Rilascio con `./release.sh minor`: v0.11.0.
- [ ] Prove sul box (Prove manuali).

**Rischi.**
- Genius potrebbe rifiutare le richieste dalla rete del box: dal Mac e dall'emulatore risponde.
- La traduzione di una voce inglese lunga può finire il limite di MyMemory del giorno, togliendolo anche ai testi.
- Brani con lo stesso titolo di altri: il controllo sull'artista nel testo della voce toglie quasi tutti gli scambi, ma una cover può mostrare la voce dell'originale. Va bene così.

## Prove manuali

| Prova | Esito |
|---|---|
| Il box riceve la 0.11.0 senza conferma | da provare |
| «Info» apre la pagina e Wikipedia si legge bene guidando da fermi | da provare |
| Il token incollato dal browser del box fa comparire Genius | da provare |
| «Traduci» su Genius con l'email inserita | da provare |

## Diario

- 2026-12-02: richiesta dell'utente, scelte le due fonti e la traduzione con MyMemory (D-2). Wikipedia provata dal Mac; Genius in attesa del token.
- 2026-12-02: codice scritto da un agente in un worktree (`m06-sul-brano`), poi revisione. Corretti dopo la revisione: la traduzione va una fonte alla volta (prima, se Wikipedia finiva il limite, si perdeva anche Genius già tradotto); «Salva» con il campo vuoto non cancella più il token, c'è «Togli il token»; titoli delle sezioni in grassetto; tasti in alto nella schermata del testo allineati (`isBaselineAligned`). 135 test passati. Sull'emulatore `box`, con una release firmata sopra la 0.9.0: «La cura» (voce italiana, senza token la scheda Genius rimanda alle Impostazioni), token inserito dalla schermata, «Bohemian Rhapsody - Remastered 2011» (Genius 2 551 caratteri e voce italiana), «Traduci» su Genius senza email, brano inventato («Niente su questo brano» due volte), tasto «Info» dalla schermata del testo. Non provati sull'emulatore: voce solo inglese tradotta (stesso codice di Genius, per non finire il limite), token sbagliato (il 401 è provato con `curl`).
- 2026-12-02: catena provata sull'emulatore `box`: M06 costruita con `versionCode` 16 e installata come installatrice di sé stessa ha ricevuto da sola, senza conferma, la 0.10.0 pubblicata (codice 17); la build normale di M06 si è poi installata sopra con `adb install -r` (stessa firma).
- 2026-12-02: pubblicata la v0.11.0 (codice 18, 620 KB). Restano le prove sul box.
