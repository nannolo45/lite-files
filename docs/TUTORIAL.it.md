# Guida a PFM

*[Read in English](TUTORIAL.md)*

PFM (Plain Files Manager) è un gestore file per Android 8.0 e successivi, veloce e senza fronzoli. Non ha pubblicità né tracker, e va in rete solo per raggiungere gli archivi di rete che aggiungi tu. Questa pagina spiega tutto quello che sa fare.

- [Installazione e primo avvio](#installazione-e-primo-avvio)
- [Home](#home)
- [Riorganizzare la home](#riorganizzare-la-home)
- [Sfogliare le cartelle](#sfogliare-le-cartelle)
- [Ordinamento e viste](#ordinamento-e-viste)
- [Cerca](#cerca)
- [Selezionare i file](#selezionare-i-file)
- [Rinominare tanti file](#rinominare-tanti-file)
- [Annullare](#annullare)
- [Preferiti e colori delle cartelle](#preferiti-e-colori-delle-cartelle)
- [Archivi](#archivi)
- [Pulizia](#pulizia)
- [Archivi di rete](#archivi-di-rete)
- [Cestino](#cestino)
- [Gesti](#gesti)
- [Impostazioni](#impostazioni)
- [Rendere PFM l'app predefinita](#rendere-pfm-lapp-predefinita)

## Installazione e primo avvio

1. Scarica l'ultimo `PFM-x.y.z.apk` da [Releases](https://github.com/nannolo45/lite-files/releases) e aprilo sul telefono.
2. Al primo avvio una breve configurazione ti guida tra lingua, **accesso a tutti i file** (serve per sfogliare, copiare, spostare ed eliminare file in tutto il telefono; appena lo attivi la configurazione va avanti da sola), tema e colore d'accento, elenco o griglia, e PFM come app predefinita. L'ultima pagina riassume le tue scelte, ti fa attivare o disattivare il controllo automatico degli aggiornamenti e propone **Fammi vedere**.
3. **Fammi vedere** è un giro guidato sulla schermata principale vera: scurisce l'app e illumina una alla volta la Home, la memoria, la scheda Sfoglia, Cerca, il menu laterale e le Impostazioni, con un punto di tocco che mostra i gesti (pressione lunga, scorrimento, trascinamento in giù). **Chiudi tour** ti fa uscire in qualsiasi momento; l'ultima scheda propone **Altri suggerimenti**, brevi animazioni su gesti, selezione, scorrimento dei file, Cestino, archivi e archivi di rete.
4. Da **Impostazioni › Informazioni** puoi ripetere **Configurazione iniziale**, **Fammi vedere l'app** o **Suggerimenti**.
4. Gli aggiornamenti si installano sopra la versione precedente e mantengono le impostazioni. Non devi scaricarli tu: quando su GitHub c'è una nuova versione, PFM te la propone all'apertura (al massimo una volta l'ora) con un breve elenco delle novità di tutte le versioni che hai saltato. Tocca **Aggiorna** e PFM la scarica e la installa. La prima volta Android può chiederti di consentire a PFM di installare app e di confermare l'aggiornamento; da Android 12 in poi gli aggiornamenti successivi di solito si installano senza chiedere. Se vuoi che PFM si riapra da solo, attiva **Riapri dopo un aggiornamento** nella finestra di aggiornamento o in **Impostazioni › Informazioni**: Android ti chiede di consentire a PFM "Mostra sopra altre app", che PFM usa solo per questo. Se l'interruttore è grigio, apri la pagina Informazioni app di PFM, tocca **⋮** e scegli **Consenti impostazioni con limitazioni**. Altrimenti ricevi una notifica da toccare. **Più tardi** nasconde quella versione finché non ne esce una più recente. Puoi anche controllare a mano, o disattivare il controllo automatico, in **Impostazioni › Informazioni**.

## Home

<img src="img/home.jpg" width="300" align="right" alt="Schermata Home">

La Home è la schermata iniziale. Ogni parte è una sezione con un suo titolo, separata da una linea spessa:

- **Preferiti**: le cartelle che hai fissato. Toccane una per aprirla.
- **Archiviazione**: spazio usato e libero della memoria interna e della scheda SD. Tocca per sfogliarla.
- **Categorie**: Immagini, Video, Audio, Documenti, Download, Archivi, APK e File grandi, raccolti da tutto il telefono.
- **File recenti**: gli ultimi file del telefono. **Tutti →** apre l'elenco completo, che puoi ordinare come qualsiasi cartella.
- **Cestino**: i file eliminati, conservati per il numero di giorni che scegli.

La barra nera in basso ha **Home**, **Sfoglia** e **Cerca**. Le Impostazioni sono l'ingranaggio in alto a destra.

<br clear="right">

## Riorganizzare la home

La Home funziona come il launcher del telefono:

1. **Tieni premuto** un elemento qualsiasi della Home. Compare una barra nera **Riorganizza la home** e i riquadri iniziano a oscillare.
2. Ora puoi alzare il dito. Per spostare un riquadro (un preferito o una categoria), tienilo premuto un attimo e trascinalo. Gli altri riquadri si spostano per fargli posto.
3. Per spostare un'intera sezione, tieni premuto il suo **titolo** e trascinalo in su o in giù.
4. Tocca **Nascondi** sul titolo di una sezione per nasconderla e **Mostra** per farla ricomparire.
5. Quando hai finito tocca **Fatto** oppure premi Indietro.

Ogni modifica viene salvata appena lasci l'elemento. Se preferisci non usare la pressione prolungata, disattiva **Impostazioni > Home > Tieni premuto per riorganizzare**: in fondo alla Home comparirà invece il link **Modifica la home**. Nello stesso punto puoi cambiare quanto deve durare la pressione.

## Sfogliare le cartelle

- Il titolo grande è la cartella in cui ti trovi. Il percorso sopra il titolo si può toccare per tornare a una qualsiasi cartella superiore.
- In alto: **☰** apre il menu laterale, l'**ingranaggio** apre le Impostazioni, **+** crea una nuova cartella o un nuovo file (PFM scorre fino a lì) e **⋮** contiene mostra/nascondi file nascosti, aggiungi ai preferiti, colore cartella, aggiorna e **Cronologia modifiche**.
- Puoi spostare questi pulsanti in **Impostazioni > Icone e pulsanti > Barra in alto**: tocca **Sinistra** o **Destra** sotto ognuno e trascina ≡ per cambiare l'ordine.
- Ogni riga mostra i suoi dettagli **sotto il nome** e **alla fine** della riga. Di base sotto il nome ci sono la data e, per le cartelle, quante cartelle e file contengono direttamente; alla fine c'è la dimensione. La dimensione di una cartella conta tutto il contenuto, a ogni livello; si calcola in background, quindi nelle cartelle grandi compare per un attimo **…**. In **Impostazioni > File e cartelle > Dettagli delle righe** scegli, per dimensione, data, contenuto della cartella e tipo, se metterli sotto il nome, alla fine o nasconderli, e trascina ≡ per decidere l'ordine. Tutte le righe lo seguono.
- Il menu laterale elenca le memorie, i percorsi più comuni, i preferiti, il Cestino e le Impostazioni.
- **La scheda Sfoglia** in basso mostra il nome della cartella in cui sei. **Scorri a destra per salire** di una cartella e **a sinistra per tornare giù** da dove eri venuto; i segni ‹ › indicano quando è possibile. Cosa fanno tocco, scorrimento e pressione prolungata si può cambiare (vedi [Gesti](#gesti)).
- Le cartelle si aggiornano da sole quando qualcosa cambia, per esempio al termine di un download. **⋮ > Aggiorna** (o un gesto) ricarica quello che c'è sullo schermo, mostra una barra mentre lavora e poi il numero di elementi.

## Ordinamento e viste

Sotto il titolo ci sono due colonne:

- **ORDINA** mostra l'ordine attuale. Toccalo per aprire il pannello di ordinamento. Puoi concatenare più regole, per esempio *Data, prima i più recenti* e poi *Nome, dalla A alla Z*. Usa **+** per aggiungere una regola e le frecce per cambiarne l'ordine.
- In fondo al pannello scegli **Ricorda per: Tutte le cartelle**, oppure **Solo “questa cartella”** per dare a una cartella un ordine tutto suo. PFM ricorda sempre la tua scelta.
- **VISTA** passa da **Elenco** a **Griglia**.
- I nomi si ordinano come li leggiamo: *foto2* viene prima di *foto10*, e maiuscole e minuscole non contano. Ordinando per dimensione o tipo le cartelle restano insieme in cima (ordinate per numero di elementi). I file appena creati, copiati o estratti contano come appena modificati.

Categorie, File recenti, Cestino e risultati della ricerca hanno le stesse opzioni ORDINA e VISTA, e ognuno ricorda il proprio ordine. I risultati della ricerca partono dai **più pertinenti** (prima i nomi che iniziano con quello che hai scritto).

## Cerca

- Tocca **Cerca** nella barra in basso (o usa un gesto). Cerca nella cartella in cui sei e in tutto quello che contiene; dalla Home cerca in tutta la memoria interna. Tocca di nuovo Cerca, o Indietro, per chiudere.
- La prima ricerca in una cartella elenca i file in sottofondo, così i risultati compaiono mentre scrivi e diventano più veloci a ogni lettera.
- I risultati partono dai **più pertinenti** (prima i nomi che iniziano con quello che hai scritto). Tocca **ORDINA** per ordinarli come qualsiasi elenco e **VISTA** per elenco o griglia.
- Apri una cartella o un archivio dai risultati, poi torna **Indietro** per ritrovare gli stessi risultati, nel punto in cui li avevi lasciati. Una ricerca ancora in corso intanto continua. Vale anche per i file aperti in un'altra app.
- **Vai alla posizione**: seleziona un risultato e sceglila in cima a **⋮**. PFM apre la cartella del file, scorre fino a lì e lo evidenzia per un attimo. Funziona anche nelle categorie e nei File recenti, e si può assegnare a una pressione prolungata o a uno scorrimento (vedi [Gesti](#gesti)).

## Selezionare i file

- **Tieni premuto** un file o una cartella per selezionarlo. Tieni il dito appoggiato e **scorri sugli altri elementi** per selezionare anche quelli. L'elenco scorre quando arrivi al bordo.
- Durante la selezione:
  - tocca gli elementi per aggiungerli o toglierli;
  - **scorri di lato** su un elemento per aggiungerlo insieme a tutto quello su cui passi dopo;
  - oppure **trascina su o giù lungo le icone** a sinistra.
  Gli altri trascinamenti su e giù scorrono l'elenco come sempre. Ogni passata si aggiunge a quello che è già selezionato, quindi puoi lasciare dei buchi.
- Il pulsante seleziona tutto seleziona ogni elemento.
- La barra in basso mostra le azioni principali: **Copia in, Sposta in, Preferiti, Condividi, Elimina**. Le altre (Vai alla posizione, Comprimi, Taglia, Copia, Rinomina, Apri con, Colore, Info, e Salva in locale per i file di rete) sono in **⋮**.
- **Condividi** funziona anche con le cartelle. Le app possono ricevere solo file, quindi PFM prima comprime ogni cartella in uno zip con lo stesso nome e condivide quello; i file selezionati insieme vengono inviati così come sono. Se esci da PFM mentre comprime una cartella grande, una notifica ti avvisa quando è pronta. Lo zip temporaneo viene eliminato dopo un giorno.
- Mentre i file vengono copiati, spostati, caricati o scaricati, una barra sotto il titolo si riempie e mostra il file in corso, quanto è fatto sul totale, la velocità e il tempo rimanente. **Annulla** la ferma; un file copiato solo a metà viene rimosso. Nel frattempo puoi uscire da PFM o spegnere lo schermo: il lavoro continua, con l'avanzamento e **Annulla** in una notifica, e un'altra notifica ti avvisa quando ha finito.
- **Se un nome è già in uso** nella cartella in cui copi, sposti o estrai, PFM lo chiede una volta sola prima di cambiare qualsiasi cosa: **Tieni entrambi** (il nuovo prende un numero), **Sostituisci** o **Salta**. Con Sostituisci e Salta le cartelle con lo stesso nome vengono unite. Le copie da o verso una cartella di rete tengono sempre entrambi.
- **Spostando altrove**, per esempio su una scheda SD o in una cartella di rete, l'originale viene eliminato solo dopo che PFM ha controllato che la copia è completa. Se non lo è, PFM lo dice e tiene l'originale.
- **Impostazioni > Azioni sulla selezione**: tocca **Barra in basso** o **Menu ⋮** sotto ogni azione per scegliere dove va, trascina ≡ per cambiare l'ordine e attiva o disattiva **Scorri per selezionare** con la sua sensibilità.

## Rinominare tanti file

Seleziona due o più file (o cartelle) e scegli **⋮ > Rinomina**. Scrivi una volta sola: l'anteprima mostra subito il nuovo nome di ogni file.

- **Nuovo nome** è il modello. **+ Nome attuale**, **+ Numero** e **+ Data** aggiungono `{name}`, `{n}` e `{date}` dove si trova il cursore. Per esempio `Viaggio {n}` dà *Viaggio 1.jpg*, *Viaggio 2.jpg*…, e `{date} {name}` mette davanti al nome il giorno dell'ultima modifica del file. L'estensione (*.jpg*) resta sempre.
- Con il numero puoi scegliere da dove **inizia** e quante cifre ha (1, 01, 001, 0001). I file sono numerati nell'ordine in cui li vedi sullo schermo, quindi ordina prima la cartella.
- **Trova** e **Sostituisci con** cambiano una parte del nome attuale (maiuscole e minuscole non contano). Lascia vuoto *Sostituisci con* per togliere il testo. Il modello deve contenere `{name}` perché si veda.
- **Lettere** scrive i nomi in minuscole, in MAIUSCOLE o con Ogni Parola maiuscola.
- I nomi che non si possono usare sono segnati in rosso (due file con lo stesso nome, un nome già presente nella cartella o un carattere non ammesso) e **Rinomina** resta disattivato finché non li correggi. Se un file non si può rinominare, non ne viene rinominato nessuno.
- Nelle cartelle di rete i file si rinominano uno alla volta.

## Annullare

- Dopo aver spostato file nel cestino, averli spostati o rinominati, una barra in basso offre **Annulla** per qualche secondo.
- La **Cronologia modifiche** conserva le ultime 20 di queste operazioni, anche dopo aver chiuso PFM. Aprila dal menu laterale o da **⋮** in una cartella e tocca **Annulla** accanto a quella che vuoi.
- Se nel frattempo qualcos'altro ha preso il posto di un file spostato o eliminato, il file torna con un numero aggiunto al nome. I file che poi sono stati spostati, rinominati o eliminati di nuovo non si possono rimettere a posto: annulla prima la modifica più recente.
- Un file sostituito durante uno spostamento è perso: Annulla riporta indietro il file spostato, non quello che ha sostituito.
- Copie, file estratti, eliminazioni definitive, Pulizia (che ha il suo Annulla) e modifiche nelle cartelle di rete non sono nella cronologia.

## Preferiti e colori delle cartelle

- Per aggiungere una cartella ai preferiti, selezionala e tocca **Preferiti**, oppure aprila e scegli **⋮ > Aggiungi ai preferiti**. I preferiti compaiono in cima alla Home e nel menu laterale.
- Qualsiasi cartella può avere un colore, che sia tra i preferiti o no: **⋮ > Colore cartella…**. Il colore compare sulla sua icona ovunque.

## Archivi

- Tocca un archivio per **guardarci dentro** (la scelta evidenziata), oppure per estrarlo tutto: in una nuova cartella, direttamente nella cartella attuale, oppure lascialo a un'altra app. PFM apre zip, **RAR** (RAR 4 e RAR 5), **7z**, **tar** e le sue forme compresse (`.tar.gz`/`.tgz`, `.tar.bz2`, `.tar.xz`, `.tar.lzma`), singoli file compressi (`.gz`, `.bz2`, `.xz`, `.lzma`, `.Z`), e anche ISO, CAB, ARJ, LZH, CPIO, DEB, RPM e WIM.
- Estrarre nella cartella attuale non sovrascrive mai nulla senza chiedere (vedi [Selezionare i file](#selezionare-i-file)). Se l'archivio è danneggiato o annulli, la cartella resta com'era.
- **Guarda dentro** apre l'archivio come una cartella, nella stessa schermata: percorso, Ordina e Vista, ricerca, salire e tornare giù funzionano come sempre. Salendo dalla cima dell'archivio torni alla cartella in cui si trova.
  - Tocca un file per aprirlo. PFM estrae solo quel file, in una copia temporanea: le modifiche fatte in un'altra app non vengono salvate nell'archivio. Un archivio dentro l'archivio si apre allo stesso modo.
  - Seleziona file o cartelle, poi **Estrai in** li mette nella cartella che scegli. Funziona anche **Copia** e poi **Incolla** in qualsiasi cartella, comprese quelle di rete. Funziona anche **Condividi** (una cartella viene inviata come zip), mentre **Apri con** funziona sui file.
  - **Estrai tutto**, in basso, estrae ogni cosa in una nuova cartella nel posto che scegli.
  - Estraendo da dentro un archivio non si sostituisce mai un file: se il nome è già usato, quello nuovo prende un numero.
  - L'archivio non viene mai modificato: dentro non si può rinominare, eliminare o aggiungere nulla, e non ci sono miniature.
  - Funziona anche nelle cartelle di rete (l'archivio viene prima scaricato). I `.tar.gz` e simili vengono prima decompressi in un file temporaneo, quindi quelli grandi ci mettono un po' ad aprirsi. Un singolo file compresso (`note.txt.gz`) si può solo estrarre.
- **Password**: per uno zip, RAR o 7z cifrato, PFM chiede la password, e la richiede se era sbagliata. Funzionano anche gli archivi che nascondono i nomi dei file (RAR `-hp`, 7z con intestazioni cifrate).
- Seleziona dei file e scegli **Comprimi** per creare uno zip.
- Si possono estrarre anche gli zip aperti da altre app (per esempio da un download).
- I **file divisi in parti** vengono ricomposti. Tieni tutte le parti nella stessa cartella e toccane una qualsiasi. PFM legge questi formati:
  - Zip divisi da Info-ZIP, WinZip o WinRAR: `nome.z01`, `nome.z02`, … `nome.zip`.
  - Volumi RAR: `nome.part1.rar`, `nome.part2.rar` … oppure il vecchio `nome.rar`, `nome.r00`, `nome.r01` ….
  - File tagliati in pezzi da 7-Zip, HJSplit, Total Commander o dal comando `split`: `nome.ext.001` (o `.000`, `.00`), `nome.ext.aa` e `nome.ext.part1`. Un archivio tagliato così (`.7z.001`, `.zip.001`…) si può estrarre direttamente o riunire in un unico file; qualsiasi altro file (un video…) si può riunire in un unico file.
  - Se manca una parte, PFM ti dice quale. In una cartella di rete, salva prima tutte le parti sul telefono (anche per gli archivi con password).
- Non supportati: i file `.zst` (Zstandard).

## Pulizia

**Pulizia** trova i file che puoi eliminare per liberare spazio. Aprila dalla sezione **Pulizia** della home (all'inizio è la penultima; puoi spostarla o nasconderla come le altre sezioni), dal menu laterale o con un gesto (l'azione **Pulizia** in Impostazioni > Gesti). La prima volta analizza tutto il telefono, in pochi secondi; il risultato resta finché PFM è aperta, e il pulsante ↻ ripete la scansione.

- **Da pulire subito** (il riquadro arancione) elenca cose che non serve controllare: il cestino di PFM, il cestino di altre app (i file eliminati di recente dalla Galleria), le cache delle miniature, i file temporanei e i log, le cartelle vuote. Togli la spunta a quello che vuoi tenere, tocca **Pulisci** e poi di nuovo entro tre secondi per confermare. Una barra mostra l'avanzamento, e alla fine vedi quanto spazio è stato liberato, dopo aver verificato che i file non ci siano più. Questi file vengono cancellati definitivamente.
- **Da controllare** mostra il resto come riquadri, dai più grandi: file grandi (oltre 100 MB), media delle chat (WhatsApp e Telegram, una riga per cartella), duplicati (le copie in più; una copia resta sempre), installatori (file APK), coppie RAW + JPG (la copia JPG di una foto RAW), download vecchi (non modificati da 90 giorni) e screenshot più vecchi di un mese.
- Tocca un riquadro per vederne i file. Alcuni sono già spuntati: le versioni vecchie degli installatori, le copie in più dei duplicati, le copie JPG delle foto RAW e le cartelle **Sent** di WhatsApp. Tocca una riga per spuntarla, tienila premuta per aprire il file, poi **Sposta nel cestino**. Con la riga di ricerca trovi i file per nome. **ORDINA** e **VISTA** funzionano come nelle cartelle: lo stesso pannello di ordinamento (nome, data, dimensione, tipo, con una seconda e terza regola), elenco o griglia, e le righe mostrano i dettagli scelti nelle Impostazioni. Gli elenchi partono dai più grandi e ricordano l'ordinamento. Mentre i file vengono spostati la barra mostra l'avanzamento; poi spariscono dall'elenco e una barra con **Annulla** resta per 10 secondi.
- I file nel cestino occupano spazio finché il cestino non si svuota (vedi Cestino qui sotto), o finché non pulisci **Cestino di PFM** dal riquadro arancione.
- **Cache delle app** chiede ad Android di svuotare la cache di tutte le app insieme. Android tiene chiuse le cartelle delle altre app, quindi PFM non può farlo da sola.

## Archivi di rete

PFM può aprire cartelle su un NAS, un computer o un server della tua rete: **SMB** (cartelle condivise di Windows e la maggior parte dei NAS: Synology, QNAP, TrueNAS, il disco USB del router), **SFTP** (qualsiasi macchina con SSH) e **WebDAV** (Nextcloud, ownCloud e molte condivisioni web dei NAS).

- Tocca **+ Aggiungi archivio di rete** sotto la barra della memoria nella Home (c'è anche nel menu laterale e in **Impostazioni > Archivi di rete**). Scegli il protocollo e scrivi l'indirizzo del server (per esempio `192.168.1.20` o `nas.local`).
  - **SMB**: scrivi il nome della condivisione, eventualmente seguito da una cartella (`foto` o `foto/2024`). Lascia vuoto il nome utente per l'accesso come ospite. Il dominio di solito resta vuoto.
  - **SFTP**: il tuo nome utente e la password su quella macchina, e se vuoi la cartella da cui partire (`/volume1/foto`). La prima volta PFM memorizza la chiave del server. Se la chiave cambia, PFM si ferma prima di inviare la password. Se hai reinstallato il server di proposito, rimuovi la connessione e aggiungila di nuovo.
  - **WebDAV**: il percorso WebDAV (per Nextcloud `/remote.php/dav/files/UTENTE`). Disattiva **Usa HTTPS** solo per server http semplici sulla rete di casa.
- Le connessioni salvate compaiono nella Home sotto la memoria del telefono e nel menu laterale. Nella Home ognuna mostra anche lo spazio usato e libero, se il server lo comunica (SMB e quasi tutti i server SFTP sì, WebDAV solo a volte). Viene controllato in background al massimo una volta al minuto e dopo che modifichi file lì, e se il server non è raggiungibile restano gli ultimi valori noti. Toccane una per sfogliarla. Tocca una cartella per entrare, e usa ← o il gesto indietro per risalire. Per cambiarne l'ordine, tieni premuto sulla Home per riorganizzarla, poi tieni premuto un volume e trascinalo. Una cartella di rete si apre nella stessa schermata delle cartelle del telefono: stessa barra in alto, percorso, riga Ordina e Vista, barra in basso, ricerca (anche nelle sottocartelle), azioni sulla selezione, scorrimenti sui file e gesti. Anche lì funzionano preferiti, colori delle cartelle e zip (comprimere o estrarre scarica i file, fa il lavoro sul telefono e rimanda il risultato sul server). Le miniature si caricano solo per ciò che è sullo schermo, con una connessione separata così la navigazione non le aspetta mai, e restano salvate sul telefono, così ogni foto si scarica una volta sola. Per la maggior parte delle foto basta l'anteprima già contenuta nel file; per i video si legge solo la parte necessaria.
- **Aprire un file** ne scarica una copia e la apre nell'app adatta. Se la modifichi lì, salvala sul telefono e incollala di nuovo nella condivisione, perché le modifiche non tornano al server da sole. Le copie restano in **Impostazioni > Archivi di rete > Copie scaricate**, dove puoi svuotarle.
- **Tieni premuto** per selezionare. Dalla barra puoi **Copiare** o **Tagliare** (poi apri una cartella del telefono o un'altra cartella di rete e tocca **Incolla**), **Scaricare** in una cartella del telefono, **Condividere**, **Rinominare** o **Eliminare**. Eliminare in rete è definitivo, perché i file di rete non finiscono nel cestino di PFM.
- **⋮ > Salva in locale** copia sul telefono con un tocco i file e le cartelle di rete selezionati, in **Download** a meno che tu non scelga un'altra cartella in **Impostazioni > Archivi di rete > Salva in locale in**. Puoi anche metterlo nella barra in basso (**Impostazioni > Azioni sulla selezione**).
- **Caricare**: copia o taglia dei file sul telefono, apri una cartella di rete e tocca **Incolla**. Puoi anche usare **+ > Carica dal telefono** (anche nel menu **⋮**) per scegliere file da qualsiasi app. **⋮ > Modifica connessione** cambia indirizzo o password.
- **Fuori casa (Tailscale o un'altra VPN)**: come indirizzo del server usa quello Tailscale (`100.x.y.z`) o il nome MagicDNS (`nas` o `nas.tua-tailnet.ts.net`), con l'app della VPN attiva. Puoi salvare lo stesso NAS due volte, una con l'indirizzo di casa e una con quello Tailscale.
- **Se il server non è raggiungibile** (VPN spenta, altro Wi-Fi, disco in standby), PFM rinuncia dopo circa 8 secondi e lo dice, con **Riprova** e **Modifica connessione**. Il resto di PFM non resta in attesa.
- Le password sono salvate cifrate, con una chiave custodita nel keystore di Android. PFM si collega solo ai server che aggiungi.

## Cestino

Se il Cestino è attivo in **Impostazioni > Eliminazione e cestino**, i file eliminati finiscono prima lì. Dal Cestino puoi **Ripristinare** i file oppure **Eliminarli per sempre**. Il Cestino si svuota da solo dopo 7, 14, 30 o 90 giorni, oppure mai. In alto il Cestino mostra la sua dimensione totale, che compare anche sul riquadro in Home accanto al numero di elementi. Quando selezioni dei file, ovunque, l'intestazione mostra quanti sono e la loro dimensione complessiva (cartelle comprese).

## Gesti

**Impostazioni > Gesti** assegna un'azione a ogni gesto. Ha quattro schede, ognuna con la sua sensibilità (Bassa è più difficile da attivare, Alta più facile), e ogni gesto ha un piccolo disegno accanto.

**Home** e **Cartelle** (cartelle, categorie, Recenti, Cestino e risultati della ricerca) hanno ognuna il proprio insieme di questi gesti:

| Gesto | Cartelle | Home |
| --- | --- | --- |
| Trascina giù in cima a un elenco | Cerca | Cerca |
| Scorri in su (sul titolo, su uno spazio vuoto o alla fine di un elenco) | Ordina | Nulla |
| Scorri a sinistra | Nulla | Nulla |
| Scorri a destra | Cartella superiore | Menu laterale |
| Doppio tocco su uno spazio vuoto | Cambia elenco / griglia | Nulla |

Gli scorrimenti funzionano sul titolo e sugli spazi vuoti (ogni elenco ne ha un po' in fondo). Quelli laterali che partono proprio dal bordo dello schermo vengono ignorati, così il gesto Indietro di sistema continua a funzionare.

**File** riguarda un file o una cartella in un elenco:

| Gesto | Predefinito |
| --- | --- |
| Pressione prolungata | Seleziona |
| Scorri a sinistra | Condividi |
| Scorri a destra | Nulla |

Ognuno può essere **Seleziona** o un'azione sul file: condividi, elimina, preferiti, copia in, sposta in, rinomina, apri con, comprimi, colore, info o vai alla posizione. Per disattivare un gesto, scegli **Niente**. Gli scorrimenti non funzionano durante la selezione, nel Cestino o nella vista a griglia.

**Scheda Sfoglia** riguarda il pulsante Sfoglia in basso, uguale in ogni schermata:

| Gesto | Predefinito |
| --- | --- |
| Tocco (dentro una cartella) | Nulla |
| Scorri a sinistra | Torna giù di una cartella |
| Scorri a destra | Cartella superiore |
| Pressione prolungata | Vai a un preferito |

**Azioni** disponibili: cerca, cartella superiore, torna giù di una cartella, Home, Sfoglia, scheda successiva e scheda precedente (Home → Sfoglia → Cerca), nuova cartella, ordina, elenco/griglia, file nascosti, aggiorna, seleziona tutto, Cestino, vai a un preferito, **apri una cartella o un file specifico** (lo scegli quando selezioni questa azione), il menu laterale e le Impostazioni.

**Tornare indietro:** quando un gesto ti porta da qualche parte (Impostazioni, Cerca, il menu laterale, Cestino, Home, Sfoglia, un'altra scheda o una cartella scelta), un gesto ti riporta dove eri. Quale si sceglie per ogni gesto: apri il menu del gesto e scegli, sotto **Tornare indietro**, lo **stesso gesto**, quello **opposto** (predefinito), **entrambi** oppure **nessuno**. La riga lo mostra, per esempio *Impostazioni · indietro: opposto*. Per esempio, se scorrere in su apre le Impostazioni, scorrendo giù in cima alle Impostazioni le chiudi (oppure scorrendo di nuovo in su alla fine, con "Stesso gesto").

I gesti sono disattivati mentre selezioni file o riorganizzi la Home. **Ripristina** in fondo riporta ogni gesto al valore predefinito.

## Impostazioni

<img src="img/settings.jpg" width="300" align="right" alt="Impostazioni">

Le impostazioni sono divise in gruppi. Tocca un gruppo per aprirlo; ne resta aperto solo uno alla volta.

Per trovare subito un'impostazione, scrivi in **Cerca nelle impostazioni** in alto. Ogni risultato indica dove si trova (per esempio *Gesti › Scheda Sfoglia*); toccalo per aprire quel gruppo e quella scheda, scorrere fino all'impostazione ed evidenziarla per un attimo.

- **Aspetto**: tema, nero puro, colore di accento, icona dell'app che segue l'accento, animazioni (Normali, Leggere, Disattivate).
- **File e cartelle**: vista a griglia, righe compatte, file nascosti, prima le cartelle, miniature, dettagli delle righe, dimensioni delle cartelle, formato della data (predefinito del telefono, numerico, prima il giorno, ISO), mostra l'ora e il suo formato (predefinito del telefono, 24 ore, 12 ore).
- **Icone e pulsanti**: stile delle icone dei file (Minimali, Dettagliate, Piene), se scrivere il tipo di file (PDF, JPG…) nell'icona o sotto il simbolo, dimensione delle icone, i pulsanti della barra in alto, i pulsanti della barra in basso (Icone, Icone + testo, Testo).
- **Home**: tieni premuto per riorganizzare e la sua durata, quali sezioni mostrare, file recenti (quanti, dimensione dei riquadri, anteprime, lunghezza dell'elenco completo).
- **Gesti**: quattro schede (Home, Cartelle, File, Scheda Sfoglia), vedi [Gesti](#gesti).
- **Azioni sulla selezione**: scorri per selezionare e quali azioni stanno nella barra in basso o nel menu ⋮.
- **Eliminazione e cestino**: conferma eliminazione, cestino e quando si svuota da solo.
- **Archivi di rete**: connessioni salvate (toccane una per modificarla o rimuoverla), aggiungerne una nuova e svuotare le copie scaricate dei file di rete.
- **Lingua**: sistema, English, Deutsch, Italiano o Русский.
- **App predefinita** e **Informazioni** (con un link a questa pagina).

<br clear="right">

## Rendere PFM l'app predefinita

- **Impostazioni > App predefinita** apre una cartella: scegli PFM e tocca **Sempre**. Da quel momento PFM apre i link alle cartelle, “Visualizza download” e i file zip.
- ColorOS mantiene la sua app File. Puoi nasconderla o disattivarla dalla sua pagina di informazioni sull'app.
- Le schermate di Android “Salva in” e “Scegli cartella” non possono essere sostituite da nessuna app, ma PFM compare al loro interno: apri il menu laterale di quella schermata e scegli **PFM** per raggiungere i preferiti e le cartelle più comuni.
