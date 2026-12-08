# Guida a PFM

*[Read in English](TUTORIAL.md)*

PFM (Plain Files Manager) è un gestore file per Android 8.0 e successivi, veloce e senza fronzoli. Non ha pubblicità, tracker né permesso di accesso a internet. Questa pagina spiega tutto quello che sa fare.

- [Installazione e primo avvio](#installazione-e-primo-avvio)
- [Home](#home)
- [Riorganizzare la home](#riorganizzare-la-home)
- [Sfogliare le cartelle](#sfogliare-le-cartelle)
- [Ordinamento e viste](#ordinamento-e-viste)
- [Cerca](#cerca)
- [Selezionare i file](#selezionare-i-file)
- [Preferiti e colori delle cartelle](#preferiti-e-colori-delle-cartelle)
- [File zip](#file-zip)
- [Cestino](#cestino)
- [Gesti](#gesti)
- [Impostazioni](#impostazioni)
- [Rendere PFM l'app predefinita](#rendere-pfm-lapp-predefinita)

## Installazione e primo avvio

1. Scarica l'ultimo `PFM-x.y.z.apk` da [Releases](https://github.com/nannolo45/lite-files/releases) e aprilo sul telefono.
2. Al primo avvio PFM chiede l'**accesso a tutti i file**. Gli serve per sfogliare, copiare, spostare ed eliminare file in tutto il telefono. Nulla lascia il dispositivo.
3. Gli aggiornamenti si installano sopra la versione precedente e mantengono le impostazioni.

## Home

<img src="img/home.jpg" width="300" align="right" alt="Schermata Home">

La Home è la schermata iniziale. Ogni parte è una sezione con un suo titolo, separata da una linea spessa:

- **Preferiti**: le cartelle che hai fissato. Toccane una per aprirla.
- **Archiviazione**: spazio usato e libero della memoria interna e della scheda SD. Tocca per sfogliarla.
- **Categorie**: Immagini, Video, Audio, Documenti, Download, Archivi, APK e File grandi, raccolti da tutto il telefono.
- **File recenti**: gli ultimi file del telefono. **Tutti →** apre l'elenco completo, che puoi ordinare come qualsiasi cartella.
- **Cestino**: i file eliminati, conservati per il numero di giorni che scegli.

La barra nera in basso ha **Home**, **Sfoglia** e **Cerca**. Le Impostazioni sono l'ingranaggio in alto a destra.

Dentro una cartella la scheda Sfoglia mostra il nome della cartella. **Scorri a destra per salire** di una cartella e **a sinistra per tornare giù** da dove eri venuto; i segni ‹ › indicano quando è possibile. Cosa fanno il tocco, lo scorrimento e la pressione prolungata su Sfoglia si può cambiare in **Impostazioni > Gesti**.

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
- **+** crea una nuova cartella o un nuovo file. PFM scorre fino al nuovo elemento.
- **⋮** contiene mostra/nascondi file nascosti, aggiungi ai preferiti, colore cartella e aggiorna.
- Il menu laterale (☰) elenca le memorie, i percorsi più comuni, i preferiti, il Cestino e le Impostazioni.
- Le cartelle si aggiornano da sole quando qualcosa cambia, per esempio al termine di un download.

## Ordinamento e viste

Sotto il titolo ci sono due colonne:

- **ORDINA** mostra l'ordine attuale. Toccalo per aprire il pannello di ordinamento. Puoi concatenare più regole, per esempio *Data, prima i più recenti* e poi *Nome, dalla A alla Z*. Usa **+** per aggiungere una regola e le frecce per cambiarne l'ordine.
- In fondo al pannello scegli **Ricorda per: Tutte le cartelle**, oppure **Solo “questa cartella”** per dare a una cartella un ordine tutto suo. PFM ricorda sempre la tua scelta.
- **VISTA** passa da **Elenco** a **Griglia**.

Categorie, File recenti, Cestino e risultati della ricerca hanno le stesse opzioni ORDINA e VISTA, e ognuno ricorda il proprio ordine. I risultati della ricerca partono dai **più pertinenti** (prima i nomi che iniziano con quello che hai scritto).

## Cerca

La ricerca guarda nella cartella in cui sei e in tutto quello che contiene. La prima ricerca in una cartella elenca i file in sottofondo, così i risultati compaiono mentre scrivi e diventano più veloci a ogni lettera. Per andare dove si trova un risultato, selezionalo e scegli **Vai alla posizione** in **⋮**: PFM apre la sua cartella e lo evidenzia per un attimo. La stessa azione funziona nelle categorie e nei File recenti, e si può assegnare a uno scorrimento su un file.

## Selezionare i file

- **Tieni premuto** un file o una cartella per selezionarlo. Tieni il dito appoggiato e **scorri sugli altri elementi** per selezionare anche quelli. L'elenco scorre quando arrivi al bordo.
- Durante la selezione tocca gli elementi per aggiungerli o toglierli, scorri di lato su un elemento per aggiungerlo insieme a tutto quello su cui passi, oppure trascina su o giù lungo le icone a sinistra. Gli altri trascinamenti su e giù scorrono l'elenco come sempre. Ogni passata si aggiunge a quello che è già selezionato, quindi puoi lasciare dei buchi.
- Il pulsante seleziona tutto seleziona ogni elemento.
- La barra in basso mostra le azioni principali: **Copia in, Sposta in, Preferiti, Condividi, Elimina**. Le altre (Comprimi, Taglia, Copia, Rinomina, Apri con, Colore, Info) sono in **⋮**.
- **Impostazioni > Azioni sulla selezione > Scorri per selezionare** attiva o disattiva la selezione scorrendo e regola quanto deve essere deciso il movimento.
- Puoi scegliere quali azioni mettere nella barra e in che ordine: **Impostazioni > Azioni sulla selezione**. Trascina ≡ per spostare un'azione sopra o sotto la linea.

## Preferiti e colori delle cartelle

- Per aggiungere una cartella ai preferiti, selezionala e tocca **Preferiti**, oppure aprila e scegli **⋮ > Aggiungi ai preferiti**. I preferiti compaiono in cima alla Home e nel menu laterale.
- Qualsiasi cartella può avere un colore, che sia tra i preferiti o no: **⋮ > Colore cartella…**. Il colore compare sulla sua icona ovunque.

## File zip

- Tocca un file `.zip` per **estrarlo**: in una nuova cartella (la scelta evidenziata), direttamente nella cartella attuale, oppure lascialo a un'altra app.
- Seleziona dei file e scegli **Comprimi** per creare uno zip.
- Si possono estrarre anche gli zip aperti da altre app (per esempio da un download).

## Cestino

Se il Cestino è attivo in **Impostazioni > File**, i file eliminati finiscono prima lì. Dal Cestino puoi **Ripristinare** i file oppure **Eliminarli per sempre**. Il Cestino si svuota da solo dopo 7, 14, 30 o 90 giorni, oppure mai.

## Gesti

**Impostazioni > Gesti** ti permette di assegnare un'azione a ogni gesto. La Home e le altre schermate (cartelle, categorie, Recenti, Cestino) hanno gesti separati: scegli **Home** o **Cartelle ed elenchi** in alto. La tabella mostra i valori predefiniti per cartelle ed elenchi; nella Home, trascina giù avvia la ricerca e scorri a destra apre il menu laterale.

| Gesto | Predefinito |
| --- | --- |
| Trascina giù in cima a un elenco | Cerca |
| Scorri in su (sul titolo, su uno spazio vuoto o alla fine di un elenco) | Ordina |
| Scorri a sinistra | Nulla |
| Scorri a destra | Cartella superiore |
| Doppio tocco su uno spazio vuoto | Cambia elenco / griglia |
| Tieni premuto Sfoglia | Vai a un preferito |

Tra le azioni ci sono cerca, cartella superiore, torna giù di una cartella, Home, Sfoglia, scheda successiva e scheda precedente (Home → Sfoglia → Cerca), nuova cartella, ordina, elenco/griglia, file nascosti, aggiorna, seleziona tutto, Cestino, vai a un preferito, **apri una cartella o un file specifico** (lo scegli quando selezioni questa azione), il menu laterale e le Impostazioni. Gli scorrimenti funzionano sul titolo e sugli spazi vuoti (ogni elenco ne ha un po' in fondo), mentre quelli laterali che partono proprio dal bordo dello schermo vengono ignorati, così il gesto Indietro di sistema continua a funzionare. Impostazioni > Gesti ha quattro schede: **Home**, **Cartelle** (cartelle, categorie, Recenti e Cestino), **File** (pressione prolungata e scorrimenti su un file) e **Scheda Sfoglia** (tocco, scorri a sinistra, scorri a destra e pressione prolungata su Sfoglia, uguali in ogni schermata). Ognuna ha la sua sensibilità e ogni gesto ha un piccolo disegno accanto.

**Scorri su un file:** negli elenchi puoi scorrere un file a sinistra o a destra per eseguire un'azione. Di base, scorrere a sinistra lo condivide; puoi scegliere altre azioni (elimina, preferiti, copia in, sposta in, rinomina, info e altre), disattivarlo o cambiarne la sensibilità in **Impostazioni > Gesti > File**. Di base la pressione prolungata seleziona, ma può eseguire una qualsiasi di queste azioni, e **Seleziona** si può assegnare a uno scorrimento.

Quando un gesto ti porta da qualche parte (Impostazioni, Cerca, Cestino, Home o una cartella scelta), ripetendo lo stesso gesto, o quello opposto, torni dove eri. Per esempio, se scorrere in su apre le Impostazioni, trascinando giù in cima alle Impostazioni (o scorrendo di nuovo in su alla fine) le chiudi.

La **Sensibilità** rende i gesti più difficili (Bassa) o più facili (Alta) da attivare. I gesti sono disattivati mentre selezioni file o riorganizzi la Home.

## Impostazioni

<img src="img/settings.jpg" width="300" align="right" alt="Impostazioni">

Le impostazioni sono divise in gruppi. Tocca un gruppo per aprirlo; ne resta aperto solo uno alla volta.

- **Aspetto**: tema, nero puro, colore di accento, icona dell'app che segue l'accento, animazioni (Normali, Leggere, Disattivate), righe compatte, vista a griglia.
- **Icone e pulsanti**: stile delle icone dei file (Minimali, Dettagliate, Piene), dimensione delle icone, pulsanti della barra in basso (Icone, Icone + testo, Testo), miniature negli elenchi e nei File recenti.
- **Home**: tieni premuto per riorganizzare e la sua durata, quali sezioni mostrare, quanti file recenti mostrano la Home e l'elenco completo.
- **Gesti**: vedi sopra.
- **Azioni sulla selezione**: barra in basso e menu ⋮.
- **File**: file nascosti, prima le cartelle, conferma eliminazione, cestino.
- **Lingua**: sistema, English o Italiano.
- **App predefinita** e **Informazioni** (con un link a questa pagina).

<br clear="right">

## Rendere PFM l'app predefinita

- **Impostazioni > App predefinita** apre una cartella: scegli PFM e tocca **Sempre**. Da quel momento PFM apre i link alle cartelle, “Visualizza download” e i file zip.
- ColorOS mantiene la sua app File. Puoi nasconderla o disattivarla dalla sua pagina di informazioni sull'app.
- Le schermate di Android “Salva in” e “Scegli cartella” non possono essere sostituite da nessuna app, ma PFM compare al loro interno: apri il menu laterale di quella schermata e scegli **PFM** per raggiungere i preferiti e le cartelle più comuni.
