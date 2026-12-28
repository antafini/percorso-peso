# Percorso Peso — app Android personale

Diario personale in italiano per seguire dieta e terapia settimanale (Wegovy):
peso, iniezioni, pasti, sintomi/benessere, acqua e consigli IA.
Nome visualizzato sul telefono: **Percorso Peso**. Pacchetto: `it.alfredo.wegovytracker`.
Versione attuale: **1.2.0** (versionCode 5), Android 8.0+ (minSdk 26, targetSdk 34).

> ⚕️ È un diario personale: non sostituisce il parere del medico. Dose e terapia
> vanno seguite secondo le indicazioni del medico; l'app registra soltanto ciò che inserisci.

## Funzioni

- **Home**: peso attuale, variazione dall'inizio e a 7/30 giorni, IMC (se imposti l'altezza),
  progresso verso l'obiettivo, prossima iniezione con giorni rimanenti e sito suggerito
  per la rotazione, totali di oggi (kcal, proteine, acqua), pulsanti rapidi.
- **Peso**: aggiungi/modifica/elimina pesate, grafico con media mobile a 7 giorni,
  statistiche, **tendenza** (kg/settimana) e **previsione** della data in cui
  raggiungi l'obiettivo.
- **Iniezioni**: data/ora, dose in mg (scorciatoie 0,25 / 0,5 / 1 / 1,7 / 2,4 + valore libero),
  sito (addome/coscia/braccio, sinistra/destra) con suggerimento di rotazione,
  lotto e scadenza facoltativi, prossima scadenza a +7 giorni, promemoria settimanale
  (giorno e ora impostabili, notifica).
- **Pasti**: colazione/pranzo/cena/spuntino, descrizione, kcal, proteine, carboidrati e
  grassi facoltativi, sazietà e nausea 0–5, totali giornalieri, storico per giorno.
- **Sintomi e benessere**: una riga al giorno (nausea, vomito, reflusso, stipsi, diarrea,
  fame, energia, umore, tutti 0–5) con nota.
- **Acqua**: +200/+250/+500 ml, quantità personalizzata, obiettivo giornaliero, ultimi 7 giorni.
- **Consigli IA** (vedi sotto).
- **Impostazioni**: tema (automatico/chiaro/scuro), altezza, peso obiettivo, obiettivi kcal/proteine/acqua, promemoria,
  repository GitHub per gli aggiornamenti, backup/export/import, versione.

## Consigli IA e calcolo calorie

Tutto avviene dentro l'app tramite un servizio IA compatibile OpenAI.
Il modo più semplice è **Google Gemini**, che ha un piano gratuito: alla prima
richiesta l'app guida a creare la chiave su aistudio.google.com/apikey e a
incollarla. Modello predefinito: `gemini-flash-lite-latest` (veloce), con
`gemini-flash-latest` come riserva. Con il piano gratuito Google può usare i
testi inviati per migliorare i suoi servizi.

- **Consigli IA**: l'app invia il riepilogo degli ultimi 7 o 30 giorni (peso e
  andamento, iniezioni/dose, pasti con kcal e proteine medie, acqua, sintomi) più
  la tua domanda, e mostra la risposta. I dati inviati si possono vedere e
  modificare prima dell'invio.
- **Calcolo calorie**: nel modulo del pasto, "Calcola IA" invia solo la
  descrizione del pasto.

### Altro servizio (impostazioni avanzate)
Se hai una chiave di un servizio compatibile OpenAI, puoi inserirla nella stessa
sezione (endpoint base URL, modello, chiave API) e chiedere il consiglio senza
uscire dall'app. Nessuna chiave è inclusa nell'app: la inserisci tu, resta
salvata solo sul telefono (preferenze private dell'app) e le chiamate possono
avere un costo secondo il tuo piano con quel servizio; i dati del riepilogo
vengono inviati a quel servizio. Il prompt di sistema chiede consigli generali
su alimentazione/abitudini, nessuna diagnosi, nessuna modifica di dose/farmaco,
e rimanda al medico per sintomi e dose.

## Privacy

Tutti i dati sono **solo sul telefono** (database SQLite locale): nessun account,
nessun cloud, nessun tracciamento. Il backup cloud automatico di Android è
disattivato (`allowBackup="false"`) e la chiave API dell'IA è cifrata con
l'Android Keystore. La connessione internet serve solo per:
controllo aggiornamenti su GitHub e, se la configuri tu, la chiamata IA via API
(consigli e stima delle calorie: viene inviata solo la descrizione del pasto).
Permessi: internet, notifiche (promemoria), avvio dopo riavvio (per
riprogrammare il promemoria). L'app non chiede il permesso di installare
altre app: gli aggiornamenti si scaricano dal browser.
Backup: da Impostazioni puoi esportare JSON (completo, reimportabile) e CSV.
Fai un backup ogni tanto: se perdi il telefono senza backup, perdi i dati.

## Changelog

- **v1.8.3** — Corpo: tolta la massa muscolare, restano peso, massa grassa e battito.
- **v1.8.2** — Battito anche nel tab Corpo.
- **v1.8.1** — Corpo: solo massa grassa (da Connessione Salute) e massa muscolare (a mano), tolta la massa magra.
- **v1.8.0** — Nuovo tab Corpo: peso dal diario, massa grassa e massa magra da Connessione Salute, muscoli scritti a mano. Da Connessione Salute si leggono solo battito, sonno, massa grassa e massa magra: tolti pressione (resta a mano) e passi.
- **v1.7.0** — Nuova sezione Salute (in Altro): battito, pressione, sonno e passi dell'orologio letti da Connessione Salute (Android 14+, sola lettura), pressione anche a mano, uso nei Consigli IA solo se attivato.
- **v1.6.1** — In Pasti, «Aggiungi pasto» e i pulsanti dell'acqua sono in alto, prima dell'elenco dei pasti.
- **v1.6.0** — Nuovo stile «Discesa» in tutta l'app: testate colorate con un numero grande e il paesaggio disegnato dai tuoi dati (la curva del peso, le calorie dei pasti, i gradini della dose, il livello dell'acqua), carattere Gabarito, tema scuro prugna, finestre e menu nello stesso stile.
- **v1.5.5** — Versione di prova per l'aggiornamento dall'app; in Pasti «Dettagli» dell'acqua diventa «Storico».
- **v1.5.4** — Aggiornamenti di nuovo installati direttamente dall'app: niente file nei
  Download, il file resta nascosto nell'app e viene cancellato dopo l'installazione.
- **v1.5.3** — Scheda «Altro» riordinata (Diario / Impostazioni, ogni voce apre il suo
  pannello; Backup in una pagina a sé). Acqua spostata in Pasti. Tolte le scorciatoie
  dalla Home. Il tasto Indietro torna alla schermata precedente invece di chiudere l'app.
- **v1.5.2** — Schede di inserimento e modifica rifatte: pannelli che salgono dal basso
  con «Annulla» / «Salva», menu azioni stile iPhone, popup arrotondati senza MAIUSCOLO.
- **v1.5.1** — Risolto l'avviso «app dannosa» di Play Protect: l'app non chiede più
  il permesso di installare altre app. L'aggiornamento si scarica col gestore download
  di Android, viene verificata la firma e si installa toccando la notifica.
- **v1.5.0** — L'app si chiama **Forma**, con nuova icona. Aggiornamenti gestiti dentro
  l'app: «Aggiorna» scarica, verifica la firma e apre l'installer (nessun browser).
- **v1.4.0** — Nuova Home (data e saluto, card peso con mini grafico, anelli di
  oggi per calorie/proteine/acqua, azioni rapide, conto alla rovescia
  dell'iniezione). Foto del piatto → calorie con l'IA. Pasti preferiti e
  "Ripeti adesso". Grafico calorie/proteine degli ultimi 7 giorni. Nausea per
  giorno dopo l'iniezione. Backup automatico settimanale nel file scelto (anche
  Google Drive). Riepilogo della domenica in notifica con punto della settimana
  dell'IA.
- **v1.3.3** — Consigli IA direttamente nell'app: tolto il copia/condividi verso
  Muse; la schermata Consigli IA chiede e mostra la risposta in app (con domande
  rapide e i dati inviati visibili su richiesta). Impostazioni IA semplificate
  (Gemini in un tocco, opzioni avanzate nascoste). 4 tentativi per modello.
- **v1.3.2** — Calcolo IA molto più veloce: con Gemini il modello predefinito
  diventa `gemini-flash-lite-latest` con ragionamento breve (risposta in pochi
  secondi; provato con chiave reale), `gemini-flash-latest` resta come riserva.
  Chi aveva già configurato Gemini passa al nuovo modello in automatico.
- **v1.3.1** — IA più affidabile: se il servizio è sovraccarico (503) o limitato
  (429) l'app riprova da sola con attese crescenti (rispettando Retry-After) e,
  con Gemini, passa al modello di riserva `gemini-flash-lite-latest`. Messaggi
  d'errore più chiari (chiave non valida, modello inesistente, limite gratuito).
- **v1.3.0** — Calcolo automatico delle calorie dei pasti: pulsante "Calcola IA"
  (stima kcal, proteine, carboidrati e grassi dalla descrizione) e pulsante
  "Da tabella" con oltre 200 alimenti italiani (valori per 100 g, porzioni
  tipiche, ricerca senza accenti, alimenti recenti). Configurazione guidata di
  Google Gemini (piano gratuito) direttamente dal modulo del pasto.
- **v1.2.0** — Nuova grafica stile iOS: colori di sistema, card bianche su
  sfondo grigio, tab bar a tutta larghezza con icone a linea disegnate in
  codice (niente più emoji), liste raggruppate con separatori, menu
  Modifica/Elimina toccando una riga, pulsanti "tinted". Nuova funzione
  **Tendenza e previsione**: media mobile a 7 giorni sul grafico, tendenza in
  kg/settimana sulle ultime 4 settimane e data stimata per l'obiettivo (Home,
  Peso e riepilogo per l'IA). Acqua: grafico a barre degli ultimi 7 giorni.
  **Tema chiaro/scuro** in Impostazioni → Aspetto: Automatico (segue il
  telefono), Chiaro o Scuro, con i colori scuri di iOS.

- **v1.1.1** — Sicurezza e affidabilità: chiave API IA cifrata con Android
  Keystore (migrazione automatica), backup cloud Android disattivato (i dati
  restano solo sul telefono), solo endpoint https per l'IA, date con java.time
  (thread-safe, parsing rigoroso), import backup con conferma, validazione
  preventiva e copia di sicurezza automatica ripristinabile, nessun crash
  modificando i sintomi su una data già registrata. Rimossa l'installazione
  di APK dall'app (permesso REQUEST_INSTALL_PACKAGES): l'aggiornamento si
  scarica dal browser. Nuova chiave di firma: dalla v1.1.0 serve
  esportare il backup, disinstallare, installare e reimportare.
  Workflow GitHub Actions per build e release.

- **v1.1.0** — Adattamento Samsung Galaxy Z Fold7: da chiuso navigazione
  inferiore flottante a pillola e layout a una colonna; da aperto (≥600dp)
  navigation rail laterale, Home con grafico affiancato e statistiche su
  4 colonne, sezioni a due colonne/griglie, dialog centrati max 560dp,
  transizione apri/chiudi senza perdere sezione e scroll, multi-window.
  Grafica più sobria stile One UI: palette calma, verde profondo, card
  squircle 28dp, niente gradienti vistosi.

- **v1.0.1** — Restyling completo: tema chiaro pulito, card bianche arrotondate,
  header Home con gradiente verde-teal e progresso obiettivo, griglia statistiche
  (iniezione, acqua, calorie, proteine), navigazione inferiore con pillola di
  selezione, liste con icone colorate, grafico peso con curva morbida e area
  sfumata, chip dose selezionabili, nuova icona. Stessi dati e funzioni: aggiornando
  dalla v1.0.0 i dati registrati restano intatti.
- **v1.0.0** — Prima versione.

## Installazione dell'APK

1. Copia `PercorsoPeso-v1.8.3.apk` sul telefono (o scaricalo dalla release GitHub).
2. Tocca il file e conferma l'installazione. Android potrebbe chiedere di
   consentire l'installazione da questa origine (browser/file manager): accetta.
3. **Avviso Play Protect**: installando un APK fuori dal Play Store, Google Play
   Protect mostra un avviso del tipo "app non attendibile / sviluppatore sconosciuto".
   È normale per qualsiasi app distribuita fuori dallo store e non significa che
   l'app sia dannosa: tocca **Altri dettagli** e poi **Installa comunque** per
   procedere. L'app è firmata sempre con la stessa chiave personale, quindi gli
   aggiornamenti successivi vengono riconosciuti come della stessa app.
4. Apri **Percorso Peso**, imposta altezza/obiettivi in Impostazioni e registra
   il primo peso e l'ultima iniezione.

## Aggiornamenti da GitHub

Repository: **antafini/percorso-peso** (pubblico, così l'app può controllare
gli aggiornamenti senza token; con un repository privato il controllo non
funzionerebbe senza credenziali). Nell'app è già impostato come predefinito
(owner `antafini`, repo `percorso-peso`, modificabile in Impostazioni).

Come funziona: all'avvio e dal pulsante "Controlla aggiornamenti" l'app chiama
`https://api.github.com/repos/antafini/percorso-peso/releases/latest`,
confronta il tag della release (formato **vX.Y.Z**, es. `v1.0.1`) con la
versione installata e, se è più recente, mostra le note di rilascio e il
pulsante **Scarica aggiornamento**: apre nel browser l'asset `.apk` allegato
alla release; al termine del download si apre il file e Android installa
l'aggiornamento (la prima volta può chiedere di consentire l'installazione
dal browser).

### Pubblicare una nuova versione
1. In `app/build.gradle` aumenta `versionCode` di 1 e imposta `versionName`
   (es. `1.1.2`); aggiungi le note in `.github/release-notes/v1.1.2.md`
   (sono quelle che l'app mostra nel dialog di aggiornamento).
2. Fai commit e push: il workflow `.github/workflows/release.yml` vede che
   `versionName` è cambiato, esegue i test, compila l'APK firmato con la tua
   chiave (secrets sotto) e crea da solo la release `v1.1.2` con l'APK
   allegato (3–5 minuti). Se la release esiste già non fa nulla.
3. In alternativa puoi crearla a mano dal sito: **Releases → Draft a new
   release**, tag `v1.1.2` → **Publish release**; il workflow allega l'APK.
4. Sul telefono, l'app rileverà l'aggiornamento e proporrà il download.

Il workflow `.github/workflows/build.yml` compila (debug) ed esegue i test a ogni push.

### Secrets GitHub Actions richiesti
In *Settings → Secrets and variables → Actions* del repository:
- `KEYSTORE_BASE64` — keystore di release codificato in base64
- `KEYSTORE_PASSWORD` — password del keystore
- `KEY_ALIAS` — alias della chiave (`percorso-peso`)
- `KEY_PASSWORD` — password della chiave

## Chiave di firma — IMPORTANTE

Dalla v1.1.1 l'APK è firmato con una **nuova chiave** (keystore PKCS12, alias
`percorso-peso`, RSA 4096): la chiave della v1.1.0 non era più disponibile.
Keystore e password stanno solo nei secrets di GitHub e nella copia personale
del proprietario: **mai** nel repository.
- **Conserva una copia di backup** di keystore e password in un posto sicuro.
- Ogni aggiornamento deve essere firmato con **la stessa chiave**: con una
  chiave diversa Android rifiuta l'aggiornamento e bisogna disinstallare
  l'app (esporta prima il backup JSON).
- Impronta SHA-256 del certificato (dalla v1.1.1):
  `4A:3B:03:20:FD:29:2B:4E:93:1E:05:BB:C9:D1:7E:37:B9:12:CD:A1:59:64:02:D9:CB:53:82:3D:31:18:06:0D`

## Compilare in locale

Strumenti usati per questa build (fuori dal progetto, in `~/workspace/tools/`):
JDK 17 (Temurin) in `tools/jdk17`, Android SDK (platform 34, build-tools 34.0.0)
in `tools/android-sdk`, Gradle 8.7 in `tools/gradle-8.7`.

Due modi:
1. **Gradle** (standard, come in CI):
   `./gradlew assembleRelease` con `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`,
   `KEY_ALIAS`, `KEY_PASSWORD` nell'ambiente (oppure un `keystore.properties`
   locale non versionato con `storeFile`, `storePassword`, `keyAlias`, `keyPassword`).
   APK in `app/build/outputs/apk/release/`.
2. **Script manuale** (leggero, usato per la v1.0.0 su questa macchina):
   `JAVA_HOME=... ANDROID_HOME=... KEYSTORE_PATH=... KEYSTORE_PASSWORD=... ./build-apk.sh`
   Genera `PercorsoPeso-v<versione>.apk` (variabili `VERSION_NAME`, `VERSION_CODE`, `OUT`).

Test logica pura (confronto versioni, date):
`javac -d /tmp/utest app/src/main/java/it/alfredo/wegovytracker/Util.java app/src/test/java/it/alfredo/wegovytracker/UtilTest.java && java -cp /tmp/utest it.alfredo.wegovytracker.UtilTest`

## Struttura

- `app/src/main/java/it/alfredo/wegovytracker/` — sorgenti Java (viste programmatiche,
  SQLite, nessuna libreria esterna)
- `app/src/test/` — test JVM della logica pura (`UtilTest`)
- `.github/workflows/` — build a ogni push e release automatica al cambio di versione
- `.github/release-notes/` — note di rilascio per versione
- `build-apk.sh` — build manuale senza Gradle
- Keystore e password **non** sono nel repository: conservali in un posto sicuro.
