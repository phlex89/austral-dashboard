---
milestone: M07
stato: in-corso
data: 2026-12-02
lettori: entrambi
---

# M07 · Traduzioni con DeepL e contatore

## In una pagina

Con M06 una voce inglese di Wikipedia può finire da sola il limite giornaliero di MyMemory e toglierlo ai testi delle canzoni. Richiesta dell'utente del 2026-12-02: tradurre con DeepL e vedere quanto limite resta.

| Cosa | Come |
|---|---|
| DeepL | Con una chiave gratuita di DeepL (limite mensile: 1 000 000 di caratteri sulla chiave dell'utente) tutte le traduzioni passano da DeepL: testi delle canzoni, Genius, Wikipedia. Senza chiave resta MyMemory, come oggi |
| Contatore | In Impostazioni → Traduzione dei testi si legge quanto è stato usato: con DeepL i caratteri del mese, letti da DeepL; con MyMemory i caratteri mandati oggi, contati dal launcher |

Da sapere:

- La chiave si crea su deepl.com (piano «DeepL API Free»); la registrazione chiede una carta, senza addebiti.
- Le traduzioni già fatte restano salvate e non si rifanno.
- Se la chiave è sbagliata o il mese è finito, compare una nota e resta l'originale: non si torna a MyMemory di nascosto.
- La chiave resta solo sul box, come il token di Genius.

DeepL è stato provato il 2026-12-02 con la chiave dell'utente, dal Mac e sull'emulatore.

Il manifest non cambia. Si chiude quando la versione è pubblicata e il box l'ha ricevuta.

## Per chi esegue

**Strade considerate.** (1) DeepL quando c'è la chiave, MyMemory altrimenti: scelta, niente cambia per chi non mette la chiave. (2) Tradurre solo l'inizio di Wikipedia: non risolve il limite, lo sposta. (3) Un modello AI: chiave a pagamento.

**Verificato il 2026-12-02 con la chiave dell'utente** (`DEEPL_KEY` in `.env`, ignorato da git). DeepL: `POST https://api-free.deepl.com/v2/translate` (le chiavi gratuite finiscono con `:fx`; le altre usano `api.deepl.com`), header `Authorization: DeepL-Auth-Key <chiave>` e `Content-Type: application/json`, corpo `{"text": ["…", "…"], "target_lang": "IT"}` con al massimo 50 testi per richiesta; risposta `{"translations": [{"detected_source_language": "EN", "text": "…"}]}` nello stesso ordine. 403 = chiave sbagliata, 456 = limite finito, 429 = troppe richieste. `GET /v2/usage` → `{"character_count": n, "character_limit": n}`. Limiti di MyMemory usati per il contatore: 5 000 caratteri al giorno senza email, 50 000 con l'email.

**Codice.**

- *`funzioni/Testi.kt`*. `FonteTraduzioni.traduci` riceve in più `deepl: String = ""` e `conta: (Int) -> Unit = {}`. Con `deepl` non vuota: le righe diverse e non vuote vanno a DeepL in gruppi da 50; se `giaItaliano` vale per tutti i gruppi l'esito è `null` (già in italiano), come oggi; 456 e 429 → `LimiteTraduzioni`; 403 → `ChiaveDeepLNonValida` (nuova). Archivio e memoria restano gli stessi, con le stesse chiavi. Senza `deepl` resta MyMemory e `conta` riceve i caratteri di ogni blocco mandato. `leggiDeepL(json)` e `corpoDeepL(righe)` pure, con test. `FonteTraduzioni.uso(deepl): Pair<Long, Long>` chiama `/v2/usage`; `leggiUso(json)` pura con test.
- *`ContoTraduzioni`* (in `Testi.kt`): `SharedPreferences` `testi`, chiavi `conto_giorno` (data locale `yyyy-MM-dd`) e `conto_caratteri`. `aggiungi(context, caratteri)`, `oggi(context): Int` (0 se il giorno salvato non è oggi). La regola sta in una funzione pura con test.
- *`funzioni/Info.kt`*. I due `TraduzioneInfo.traduci` passano `deepl` e `conta` a `FonteTraduzioni.traduci`.
- *`TestoActivity.kt`, `SulBranoActivity.kt`*. Leggono la chiave da `testi`/`deepl` (`CHIAVE_DEEPL` accanto a `CHIAVE_GENIUS`) in un solo punto ciascuna e la passano; `conta` = `ContoTraduzioni.aggiungi`. `ChiaveDeepLNonValida` → nota «La chiave di DeepL non è valida». Con DeepL la nota del limite dice «Limite di DeepL raggiunto per questo mese».
- *`TraduzioniActivity.kt`*. Resta l'email di MyMemory; si aggiunge la chiave di DeepL, con lo stesso comportamento del token in `GeniusActivity` (campo mascherato, mai precompilato, «Salva» a vuoto non cambia, «Togli la chiave» se c'è). Sotto, l'uso: con la chiave «DeepL, questo mese: 12 340 di 500 000 caratteri» (thread, «Leggo l'uso…», «Non riesco a leggere l'uso», «La chiave di DeepL non è valida»); senza, «MyMemory, oggi: circa 1 240 di 5 000 caratteri» (50 000 con l'email). I testi di spiegazione dicono che con la chiave tutto passa da DeepL.
- *`ImpostazioniActivity.kt`*. La riga «Traduzione dei testi» mostra «DeepL» se c'è la chiave, altrimenti com'è oggi.

**Passi.**

- [x] Codice e test.
- [x] Chiave dall'utente, prova di DeepL con `curl` e sull'emulatore.
- [x] Guida, riferimento, decisioni.
- [x] Rilascio con `./release.sh minor`: v0.12.0.
- [ ] Prove sul box (Prove manuali).

**Rischi.**
- DeepL può cambiare le regole del piano gratuito; senza chiave resta MyMemory.
- Il contatore di MyMemory è una stima: conta quello che manda questo box, e il giorno di MyMemory può non coincidere con il giorno locale.

## Prove manuali

| Prova | Esito |
|---|---|
| Il box riceve la 0.12.0 senza conferma | da provare |
| Con la chiave, «Traduci» funziona su un testo e su «Sul brano» | da provare |
| Impostazioni → Traduzione dei testi mostra l'uso di DeepL | da provare |

## Diario

- 2026-12-02: richiesta dell'utente dopo M06. Piano scritto; DeepL in attesa della chiave.
- 2026-12-02: codice scritto da un agente nel worktree `m07-deepl`, poi revisione (la scrittura del corpo della richiesta dentro il `try`). Con la chiave dell'utente, dal Mac: `usage` (limite 1 000 000), `translate`, 403 con chiave sbagliata; «Ciao, come stai?» torna come `LMO`, quindi «già in italiano» ora guarda anche se la traduzione è uguale all'originale (`giaItaliano`). 141 test passati. Sull'emulatore `box`: chiave inserita dalla pagina, uso letto da DeepL, testo di «Yellow» tradotto, «La cura» senza tasto «Traduci», «Sul brano» di «Dial Drunk» con Genius tradotto. Non provati: una voce di Wikipedia solo inglese (il brano scelto aveva la voce italiana), il limite del mese.
- 2026-12-02: pubblicata la v0.12.0 (codice 19, 625 KB). Restano le prove sul box.
