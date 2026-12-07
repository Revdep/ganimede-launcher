package org.ganimede.launcher;

import java.util.HashMap;
import java.util.Map;

/** Italian for every text of the settings screen, looked up by its English text (see T.t). Informal "tu". */
final class ItSettings {
    static final Map<String, String> IT = new HashMap<>();

    private static void it(String en, String it) {
        IT.put(en, it);
    }

    static {
        // Pages and categories
        it("Customize", "Personalizza");
        it("Calendar & productivity", "Calendario e produttività");
        it("Search & shortcuts", "Ricerca e scorciatoie");
        it("Wellbeing", "Benessere");
        it("Privacy & permissions", "Privacy e permessi");
        it("Hidden apps", "App nascoste");
        it("Backup & restore", "Backup e ripristino");
        it("Language", "Lingua");
        it("About", "Informazioni");
        it("My shortcuts", "Le mie scorciatoie");
        it("Preview of your home screen", "Anteprima della tua schermata Home");
        it("Preview: favourites", "Anteprima: preferiti");
        it("Preview: clock", "Anteprima: orologio");
        it("Preview: media player", "Anteprima: lettore musicale");
        it("Preview: next events", "Anteprima: prossimi eventi");
        it("Placeholder: Next event", "Segnaposto: Prossimo evento");
        it("Placeholder: Media player", "Segnaposto: Lettore musicale");
        it("Placeholder: Music apps", "Segnaposto: App musicali");

        // Settings home
        it("Finish setting up", "Completa la configurazione");
        it("Default home app", "App Home predefinita");
        it("Make Ganimede your home screen", "Rendi Ganimede la tua schermata Home");
        it("Notification access", "Accesso alle notifiche");
        it("Waiting for Breezy Weather", "In attesa di Breezy Weather");
        it("received at %s", "ricevuto alle %s");
        it("Next event", "Prossimo evento");
        it("Media player", "Lettore musicale");
        it("Music apps", "App musicali");
        it("All off", "Tutto disattivato");
        it("On", "Acceso");
        it("%s · %d custom shortcut", "%s · %d scorciatoia personale");
        it("%s · %d custom shortcuts", "%s · %d scorciatoie personali");
        it("Quick Lock on", "Blocco rapido attivo");
        it("Quick Lock off", "Blocco rapido disattivato");
        it("vibration on", "vibrazione attiva");
        it("vibration off", "vibrazione disattivata");
        it("Badge, summary, preview", "Badge, riepilogo, anteprima");
        it("Everything you use is allowed", "Tutto ciò che usi è consentito");
        it("Something needs your OK", "Manca qualche autorizzazione");
        it("No hidden apps", "Nessuna app nascosta");
        it("%d hidden", "%d nascoste");
        it("Save or restore everything with a file", "Salva o ripristina tutto con un file");
        it("Version %s · free and open source", "Versione %s · libero e open source");

        // Themes and look controls
        it("Themes", "Temi");
        it("Lavender wave", "Onda lavanda");
        it("Overlapping clock, round tinted icons", "Orologio sovrapposto, icone tonde colorate");
        it("Night rain", "Pioggia notturna");
        it("Weekday clock, white icons, no labels", "Orologio col giorno, icone bianche, senza nomi");
        it("Sakura", "Sakura");
        it("Simple clock, red dots, Ganimede button", "Orologio semplice, pallini rossi, pulsante Ganimede");
        it("Misty forest", "Bosco nebbioso");
        it("Tall vertical clock, square icons", "Orologio alto e verticale, icone quadrate");
        it("Copy my theme", "Copia il mio tema");
        it("Share it in a message", "Condividilo in un messaggio");
        it("Paste a copied theme", "Incolla un tema copiato");
        it("Theme applied. Pick a matching wallpaper to finish the look.", "Tema applicato. Scegli uno sfondo adatto per completare l'aspetto.");
        it("Theme copied: paste it in a message to share it", "Tema copiato: incollalo in un messaggio per condividerlo");
        it("Could not copy the theme", "Impossibile copiare il tema");
        it("The clipboard doesn't hold a Ganimede theme", "Negli appunti non c'è un tema di Ganimede");
        it("Folders", "Cartelle");
        it("Background colour", "Colore dello sfondo");
        it("Automatic", "Automatico");
        it("Background opacity (%)", "Opacità dello sfondo (%)");
        it("Columns", "Colonne");
        it("Opacity", "Opacità");
        it("Labels", "Etichette");
        it("Auto", "Auto");
        it("Overlap", "Sovrapposto");
        it("Basic", "Semplice");
        it("Day of week", "Giorno della settimana");
        it("Vertical", "Verticale");
        it("Horizontal", "Orizzontale");
        it("Words", "A parole");
        it("Flip", "A palette");
        it("Analog", "Analogico");
        it("No clock", "Nessun orologio");
        it("24-hour clock", "Orologio a 24 ore");
        it("Default", "Predefinito");
        it("Light", "Leggero");
        it("Thin", "Sottile");
        it("Medium", "Medio");
        it("Condensed", "Condensato");
        it("Serif", "Con grazie");
        it("Monospace", "Monospaziato");
        it("Casual", "Informale");
        it("Handwriting", "Corsivo");
        it("Small caps", "Maiuscoletto");
        it("Electroharmonix", "Electroharmonix");
        it("Bebas Neue", "Bebas Neue");
        it("Blackout", "Blackout");
        it("Big 3", "Big 3");
        it("iOS 4", "iOS 4");
        it("iOS 5", "iOS 5");
        it("iOS 6", "iOS 6");
        it("Colours", "Colori");
        it("Text colour", "Colore del testo");
        it("Light, for dark wallpapers", "Chiaro, per sfondi scuri");
        it("Dark, for light wallpapers", "Scuro, per sfondi chiari");
        it("Theme colour", "Colore del tema");
        it("Lavender", "Lavanda");
        it("Sky", "Cielo");
        it("Mint", "Menta");
        it("Leaf", "Foglia");
        it("Amber", "Ambra");
        it("Coral", "Corallo");
        it("Red", "Rosso");
        it("White", "Bianco");
        it("Light grey", "Grigio chiaro");
        it("Black", "Nero");
        it("AMOLED black", "Nero AMOLED");
        it("Dark blue", "Blu scuro");
        it("Widget panel", "Pannello widget");
        it("Swipe left on empty Home space to open widgets", "Scorri a sinistra sullo spazio vuoto della Home per aprire i widget");
        it("Icon style", "Stile delle icone");
        it("Plate", "Piastra");
        it("Fill", "Riempimento");
        it("Solid", "Pieno");
        it("Soft", "Tenue");
        it("Colour", "Colore");
        it("Line, Bold, Sharp, Duotone and Hollow change the stroke only for Arcticons (built-in) icons; the others take the same colour and plate.",
                "Linea, Marcato, Spigoloso, Bicolore e Contorno cambiano il tratto solo per le icone di Arcticons (integrate); le altre prendono lo stesso colore e la stessa piastra.");
        it("Hide app names of favourites", "Nascondi i nomi delle app preferite");
        it("None (apps' own icons)", "Nessuno (icone delle app)");
        it("Arcticons (built-in)", "Arcticons (integrato)");
        it("Category icons", "Icone per categoria");
        it("A glyph for apps that have no icon in the set", "Un glifo per le app che non hanno un'icona nel set");
        it("Change wallpaper", "Cambia sfondo");
        it("Pick one that suits your theme", "Scegline uno adatto al tuo tema");

        // Home screen
        it("Show date", "Mostra la data");
        it("Show weather", "Mostra il meteo");
        it("Show battery percentage", "Mostra la percentuale della batteria");
        it("Show the alphabet", "Mostra l'alfabeto");
        it("Touch the letters to jump through your apps", "Tocca le lettere per scorrere tra le tue app");
        it("A round button in the bottom corner with its own pop-up", "Un pulsante tondo nell'angolo in basso con il suo pop-up");
        it("Hide status bar", "Nascondi la barra di stato");
        it("Allow home screen rotation", "Consenti la rotazione della schermata Home");
        it("Dim the wallpaper behind the app list", "Scurisci lo sfondo dietro l'elenco app");
        it("Darken the wallpaper on the home screen", "Scurisci lo sfondo della Home");
        it("Blur the wallpaper", "Applica blur allo sfondo");
        it("Enable blur", "Attiva blur");
        it("Blur strength", "Intensità blur");
        it("Blur turned off by the system: battery saver is on", "Blur disattivato dal sistema: risparmio energetico attivo");
        it("Blur turned off by the system: blurs are off in Developer options", "Blur disattivato dal sistema: sfocature spente nelle Opzioni sviluppatore");
        it("Blur turned off by the system: this phone does not support blur", "Blur disattivato dal sistema: il telefono non supporta il blur");
        it("Strong", "Forte");
        // Weather
        it("No weather received yet", "Ancora nessun meteo ricevuto");
        it("Switch on sharing in Breezy Weather, as explained below.", "Attiva la condivisione in Breezy Weather, come spiegato qui sotto.");
        it("%s · received at %s", "%s · ricevuto alle %s");
        it("How it works", "Come funziona");
        it("Ganimede never connects to the internet. The weather comes only from the Breezy Weather app on this phone, which passes it to Ganimede through Android's internal sharing every time it updates.",
                "Ganimede non si collega mai a internet. Il meteo arriva solo dall'app Breezy Weather su questo telefono, che lo passa a Ganimede tramite la condivisione interna di Android ogni volta che si aggiorna.");
        it("To switch it on, in Breezy Weather open:\n1. Settings\n2. Widgets & notifications (or “Data sharing”)\n3. “Send Gadgetbridge data”\n4. Choose Ganimede\nThe names may be slightly different in your version of Breezy.",
                "Per attivarlo, in Breezy Weather apri:\n1. Impostazioni\n2. Widget e notifiche (o “Condivisione dati”)\n3. “Invia dati a Gadgetbridge”\n4. Scegli Ganimede\nI nomi possono essere un po' diversi nella tua versione di Breezy.");
        it("Open Breezy Weather", "Apri Breezy Weather");
        it("Get Breezy Weather", "Scarica Breezy Weather");
        it("Free and open source. Opens the download page in your browser.", "Libera e open source. Apre la pagina di download nel browser.");
        it("Options", "Opzioni");
        it("Show weather on the home screen", "Mostra il meteo nella schermata Home");
        it("Show °F instead of °C", "Mostra °F invece di °C");
        it("Tapping the weather opens", "Toccando il meteo si apre");
        it("Forecast", "Previsioni");

        // Calendar & productivity
        it("Calendar access", "Accesso al calendario");
        it("Needed for the agenda and the next event", "Serve per l'agenda e il prossimo evento");
        it("Agenda when tapping the date", "Agenda toccando la data");
        it("Show the next event on the home screen", "Mostra il prossimo evento nella schermata Home");
        it("Choose calendars", "Scegli i calendari");
        it("All calendars shown", "Tutti i calendari visibili");
        it("Calendars to show", "Calendari da mostrare");
        it("No calendars on this phone", "Nessun calendario su questo telefono");
        it("Music", "Musica");
        it("Media player on the home screen", "Lettore musicale nella schermata Home");
        it("Needed for the media player", "Serve per il lettore musicale");
        it("Needs notification access", "Serve l'accesso alle notifiche");
        it("Show music apps when headphones or speakers connect", "Mostra le app musicali quando colleghi cuffie o altoparlanti");
        it("Also for hearing aids", "Anche per gli apparecchi acustici");
        it("Choose music apps", "Scegli le app musicali");
        it("Smart lists", "Elenchi intelligenti");
        it("Suggest often-used apps under favourites", "Suggerisci le app più usate sotto i preferiti");
        it("Sort the app list by usage within each letter", "Ordina l'elenco app per utilizzo dentro ogni lettera");
        it("Pop-up folders can hold apps and widgets; the Ganimede button has its own. Long-press an empty part of the home screen to make one.",
                "Le cartelle pop-up possono contenere app e widget; il pulsante Ganimede ha la sua. Tieni premuto un punto vuoto della schermata Home per crearne una.");
        it("None chosen", "Nessuna scelta");
        it("%d chosen", "%d scelte");

        // Search & shortcuts
        it("Swipe up on the home screen to search", "Scorri in su nella schermata Home per cercare");
        it("Find contacts", "Trova i contatti");
        it("Asks to read your contacts", "Chiede di leggere i tuoi contatti");
        it("Search inside apps' shortcuts", "Cerca nelle scorciatoie delle app");
        it("Like “new message” or “navigate home” from your apps", "Come “nuovo messaggio” o “naviga verso casa” dalle tue app");
        it("Search Android settings", "Cerca nelle impostazioni di Android");
        it("Find pages like Wi-Fi or Bluetooth by name", "Trova pagine come Wi-Fi o Bluetooth per nome");
        it("%d saved · web pages, numbers, places, app links", "%d salvate · pagine web, numeri, luoghi, link alle app");
        it("Web search engine", "Motore di ricerca web");
        it("Web searches open in your browser. Ganimede itself never goes online.", "Le ricerche web si aprono nel browser. Ganimede non va mai online.");
        it("Your own shortcuts show up when you search. One can open a web page, call someone, write an email, show a place on the map or open any app link.",
                "Le tue scorciatoie compaiono quando cerchi. Possono aprire una pagina web, chiamare qualcuno, scrivere un'email, mostrare un luogo sulla mappa o aprire qualsiasi link di un'app.");
        it("No shortcuts yet.", "Ancora nessuna scorciatoia.");
        it("Add a shortcut", "Aggiungi una scorciatoia");
        it("Edit shortcut", "Modifica scorciatoia");
        it("Name, e.g. Home", "Nome, per esempio Casa");
        it("Link", "Link");
        it("Examples:\nhttps://example.org — a web page\ntel:+390212345678 — call a number\nmailto:me@example.org — write an email\ngeo:0,0?q=Milano — a place on the map\nor any app link, like spotify:… or whatsapp://…\nhttps://it.wikipedia.org/w/index.php?search=%s — a search shortcut: %s becomes what you type in search",
                "Esempi:\nhttps://example.org — una pagina web\ntel:+390212345678 — chiama un numero\nmailto:io@example.org — scrivi un'email\ngeo:0,0?q=Milano — un luogo sulla mappa\no qualsiasi link di un'app, come spotify:… o whatsapp://…\nhttps://it.wikipedia.org/w/index.php?search=%s — una scorciatoia di ricerca: %s diventa quello che scrivi nella ricerca");
        it("Delete", "Elimina");
        it("Give it a name", "Dagli un nome");
        it("That doesn't look like a link. See the examples below.", "Non sembra un link. Guarda gli esempi qui sotto.");

        // Gestures
        it("Double-tap the home screen or the alphabet to turn the screen off", "Tocca due volte la schermata Home o l'alfabeto per spegnere lo schermo");
        it("Accessibility for Quick Lock", "Accessibilità per il blocco rapido");
        it("It only runs system actions (lock, screenshot, recent apps…) and reads nothing on screen", "Esegue solo azioni di sistema (blocco, screenshot, app recenti…) e non legge niente sullo schermo");
        it("Vibration feedback", "Vibrazione al tocco");

        // Notifications, Wellbeing
        it("Needed for the summary and the notification dots", "Serve per il riepilogo e i pallini delle notifiche");
        it("Non-urgent notifications arrive together, about every six hours", "Le notifiche non urgenti arrivano tutte insieme, circa ogni sei ore");
        it("Notification preview under favourites", "Anteprima delle notifiche sotto i preferiti");
        it("Otherwise slide a favourite sideways to see them", "Altrimenti fai scorrere di lato un preferito per vederle");
        it("Calls, alarms, reminders and other urgent notifications always come through at once. %d notifications batched so far.",
                "Chiamate, sveglie, promemoria e altre notifiche urgenti arrivano sempre subito. Finora %d notifiche raggruppate.");
        it("Next summary around %s.", "Prossimo riepilogo verso le %s.");
        it("Deliver conversations right away", "Consegna subito le conversazioni");
        it("Also summarize silent notifications", "Raggruppa anche le notifiche silenziose");
        it("Apps to summarize", "App da raggruppare nel riepilogo");
        it("Remind me to take a break after", "Ricordami di fare una pausa dopo");
        it("%d min", "%d min");
        it("1 hour", "1 ora");
        it("Apps for break reminders", "App per i promemoria pausa");
        it("Post notifications", "Invia notifiche");
        it("%s · break reminders", "%s · promemoria pausa");
        it("Not allowed", "Non consentito");
        it("Needed to show break reminders", "Serve per mostrare i promemoria pausa");
        it("Voice notes", "Note vocali");

        // Badge look (issue 161)
        it("Badge look", "Aspetto del badge");
        it("Shape and colours", "Forma e colori");
        it("Preview", "Anteprima");
        it("The chosen colour applies to every badge.", "Il colore scelto si applica a tutti i badge.");
        it("Shape", "Forma");
        it("Round", "Tonda");
        it("Square", "Quadrata");
        it("Bubble colour", "Colore della bolla");
        it("Colour by count", "Colore secondo il numero");
        it("Uses the bubble colour", "Usa il colore della bolla");
        it("Add band", "Aggiungi fascia");
        it("Edit band", "Modifica fascia");
        it("Delete band", "Elimina fascia");
        it("Notification range", "Intervallo di notifiche");
        it("From", "Da");
        it("To", "A");
        it("Follows the band before (%s)", "Segue la fascia prima (%s)");
        it("The next band starts from %d", "La fascia dopo parte da %d");
        it("End of band", "Fine della fascia");
        it("Band %s", "Fascia %s");
        it("All bands", "Tutte le fasce");
        it("The band before grows up to %d", "La fascia prima si allunga fino a %d");
        it("The band before becomes “and more”", "La fascia prima diventa «e oltre»");
        it("The only band stays", "L'unica fascia resta");
        it("Band colour", "Colore della fascia");
        it("Green", "Verde");
        it("Yellow", "Giallo");
        it("Orange", "Arancione");
        it("Light red", "Rosso chiaro");

        // Privacy & permissions
        it("Permissions", "Permessi");
        it("Dots, previews, media player and summary", "Pallini, anteprime, lettore musicale e riepilogo");
        it("Agenda and next event", "Agenda e prossimo evento");
        it("Find contacts in search", "Trova i contatti nella ricerca");
        it("Accessibility (Quick Lock and button actions)", "Accessibilità (blocco rapido e azioni del pulsante)");
        it("Turns the screen off with a double-tap", "Spegne lo schermo con un doppio tocco");
        it("Ganimede is a system app", "Ganimede è un'app di sistema");
        it("Ganimede never connects to the internet: it doesn't even have permission to. No accounts, no ads, no analytics. The weather comes from Breezy Weather on your phone, and backups stay where you save them.",
                "Ganimede non si collega mai a internet: non ha nemmeno il permesso di farlo. Niente account, niente pubblicità, niente statistiche. Il meteo arriva da Breezy Weather sul tuo telefono e i backup restano dove li salvi.");
        it("Voice notes in notifications are played by Ganimede, not by the chat app, so no “listened” receipt is sent. A copy of each note stays on this phone, out of backups, while its notification is shown or held for the summary, then it is deleted.",
                "Le note vocali nelle notifiche le riproduce Ganimede, non l'app di chat: nessuna conferma di ascolto viene inviata. Una copia di ogni nota resta su questo telefono, fuori dai backup, finché la sua notifica è mostrata o in attesa del riepilogo, poi viene cancellata.");
        it("Android's page for Ganimede: permissions and restricted settings", "La pagina di Android per Ganimede: permessi e impostazioni con restrizioni");
        it("Allowed", "Consentito");
        it("Allow", "Consenti");
        it("Allow it under Permissions in App info", "Consentilo in Info app → Permessi");
        it("Switch on \"Ganimede\" on the next screen. Message text never leaves your phone.",
                "Attiva \"Ganimede\" nella prossima schermata. Il testo dei messaggi non lascia mai il tuo telefono.");
        it("Switch on \"%s\" under Accessibility. It only runs system actions (lock, screenshot, recent apps…) and reads nothing on screen.",
                "Attiva \"%s\" in Accessibilità. Esegue solo azioni di sistema (blocco, screenshot, app recenti…) e non legge niente sullo schermo.");
        it("1. Open and switch it on.\n2. If Android blocks it, press OK.\n3. App info → ⋮ (top right) → \"Allow restricted settings\".\n4. Come back and switch it on again.\nAndroid asks this of every app installed from a file instead of a store.",
                "1. Apri e attivala.\n2. Se Android la blocca, premi OK.\n3. Info app → ⋮ (in alto a destra) → \"Consenti impostazioni con restrizioni\".\n4. Torna qui e attivala di nuovo.\nAndroid lo chiede per ogni app installata da un file invece che da uno store.");

        // Hidden apps
        it("No hidden apps. Long-press an app and choose Hide. Hidden apps still show up when you search for them.",
                "Nessuna app nascosta. Tieni premuta un'app e scegli Nascondi. Le app nascoste compaiono comunque quando le cerchi.");

        // Backup & restore
        it("Saves favourites, pop-ups, names, hidden apps and every setting to a file you choose. Widgets and pinned shortcuts have to be added again after a restore. Keep the file private: it lists your apps.",
                "Salva preferiti, pop-up, nomi, app nascoste e tutte le impostazioni in un file che scegli tu. Dopo un ripristino widget e scorciatoie fissate vanno aggiunti di nuovo. Tieni il file per te: contiene l'elenco delle tue app.");
        it("Create backup", "Crea un backup");
        it("Choose where to save the file", "Scegli dove salvare il file");
        it("Restore a backup", "Ripristina un backup");
        it("Replaces your current setup", "Sostituisce la configurazione attuale");
        it("No file picker on this phone", "Su questo telefono non c'è un selettore di file");
        it("Wait until the file operation under way has finished", "Aspetta che finisca l'operazione sui file in corso");
        it("Backup created", "Backup creato");
        it("Could not write the backup", "Impossibile scrivere il backup");
        it("Restore backup?", "Ripristinare il backup?");
        it("This replaces your current setup and can't be undone.", "Sostituisce la configurazione attuale e non si può annullare.");
        it("Restore", "Ripristina");
        it("Backup restored", "Backup ripristinato");
        it("That file isn't a Ganimede backup", "Quel file non è un backup di Ganimede");

        // Language and about
        it("Phone language", "Lingua del telefono");
        it("The whole launcher switches language right away.", "Tutto il launcher cambia lingua all'istante.");
        it("Version %s · GPL-3.0 licence", "Versione %s · licenza GPL-3.0");
        it("A free, minimalist home screen without Google: no ads, no tracking, no internet.",
                "Una schermata Home libera e minimalista, senza Google: niente pubblicità, niente tracciamento, niente internet.");
        it("Weather by Breezy Weather, sent from your own phone.", "Meteo di Breezy Weather, inviato dal tuo stesso telefono.");
        it("Built-in icons: Arcticons by Donnnno and contributors (github.com/Arcticons-Team/Arcticons), CC BY-SA 4.0 (https://creativecommons.org/licenses/by-sa/4.0/), converted and algorithmically restyled.",
                "Icone integrate: Arcticons di Donnnno e collaboratori (github.com/Arcticons-Team/Arcticons), CC BY-SA 4.0 (https://creativecommons.org/licenses/by-sa/4.0/), convertite e ridisegnate in modo algoritmico.");
        it("Built-in fonts: Roboto, Roboto Mono, Carrois Gothic SC, Bebas Neue, Blackout, Outward Block, Tulpen One and Saira ExtraCondensed ExtraBold, SIL Open Font License 1.1 (https://openfontlicense.org); Electroharmonix by Ray Larabie, CC0 1.0 (https://creativecommons.org/publicdomain/zero/1.0/).",
                "Caratteri integrati: Roboto, Roboto Mono, Carrois Gothic SC, Bebas Neue, Blackout, Outward Block, Tulpen One e Saira ExtraCondensed ExtraBold, SIL Open Font License 1.1 (https://openfontlicense.org); Electroharmonix di Ray Larabie, CC0 1.0 (https://creativecommons.org/publicdomain/zero/1.0/).");
        // Home screen: per-mode positions, edges and sizes
        it("Date and weather", "Data e meteo");
        it("Next events", "Prossimi eventi");
        it("Background", "Sfondo");
        it("Widgets", "Widget");
        it("Move left", "Sposta a sinistra");
        it("Move right", "Sposta a destra");

        // Home screen: the bricks
        it("Your home", "La tua Home");
        it("What it shows", "Cosa mostra");
        it("How it behaves", "Come si comporta");
        it("This phone", "Questo telefono");
        it("Undo", "Annulla");
        it("Decrease", "Diminuisci");
        it("Increase", "Aumenta");
        it("Whole screen", "Tutto lo schermo");
        it("Screen", "Schermo");
        it("Weather", "Meteo");
        it("Line it up", "Allinea");
        it("Left", "Sinistra");
        it("Centre", "Centro");
        it("Right", "Destra");
        it("Space between apps", "Spazio tra le app");
        it("Try it: drag a part next to another (it snaps), then onto another; touch the clock and pull the green dot.",
                "Prova: trascina un pezzo accanto a un altro (si aggancia), poi sopra un altro; tocca l'orologio e tira il pallino verde.");
        it("Restore position", "Ripristina posizione");
        it("or pull the dot",
                "oppure tira il pallino");
        it("More for %s", "Altro per %s");
        it("Icon · Gestures", "Icona · Gesti");
        it("Drag the button or use the arrows.", "Trascina il pulsante o usa le frecce.");
        it("Height of the column (%)", "Altezza della colonna (%)");
        it("Hand · Status bar · Wallpaper", "Mano · Barra di stato · Sfondo");
        it("Style · Align · 24-hour clock", "Stile · Allinea · 24 ore");
        it("Date · Weather · Battery", "Data · Meteo · Batteria");
        it("Player · Music apps", "Lettore · App musicali");
        it("Calendar · Background", "Calendario · Sfondo");
        it("Space · Names · Column", "Spazio · Nomi · Colonna");
        it("Show · Letter colour", "Mostra · Colore lettere");
        it("Background · Columns · Rows", "Sfondo · Colonne · Righe");
        it("Font · Colours · Icons", "Font · Colori · Icone");
        it("Screen options", "Opzioni dello schermo");
        it("Clock options", "Opzioni dell'orologio");
        it("Date and weather options", "Opzioni di data e meteo");
        it("Media player options", "Opzioni del lettore musicale");
        it("Next events options", "Opzioni dei prossimi eventi");
        it("Apps options", "Opzioni delle app");
        it("Alphabet options", "Opzioni dell'alfabeto");
        it("Folder options", "Opzioni delle cartelle");
        it("Theme options", "Opzioni dei temi");
        it("Size",
                "Dimensione");
        it("Smaller",
                "Più piccolo");
        it("Bigger",
                "Più grande");
        it("Reset",
                "Reset");
        it("Undone.",
                "Annullato.");
        it("at the centre",
                "al centro");
        it("snapped to",
                "agganciato a");
        it("Taken by «%s»: release it and it goes to the nearest free place (dashed).",
                "Occupato da «%s»: se rilasci va nel posto libero più vicino (tratteggio).");
        it("Done: the other parts did not move.",
                "Fatto: gli altri pezzi non si sono mossi.");
        it("Blocked: edge of the screen.",
                "Bloccato: bordo dello schermo.");
        it("Blocked: it would touch «%s». Nothing overlaps.",
                "Bloccato: toccherebbe «%s». Niente si sovrappone.");
    }

    private ItSettings() {}
}
