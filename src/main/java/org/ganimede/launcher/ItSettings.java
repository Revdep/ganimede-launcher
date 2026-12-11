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
        it("Customise", "Personalizza");
        it("Calendar & productivity", "Calendario e produttività");
        it("Search & shortcuts", "Ricerca e scorciatoie");
        it("Wellbeing", "Benessere");
        it("Privacy & permissions", "Privacy e permessi");
        it("Hidden apps", "App nascoste");
        it("Backup & restore", "Backup e ripristino");
        it("Language", "Lingua");
        it("About", "Informazioni");
        it("My shortcuts", "Le mie scorciatoie");
        it("Home screen preview", "Anteprima della Home");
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
        it("Use Ganimede as default Home app", "Usa Ganimede come Home predefinita");
        it("Notification access", "Accesso alle notifiche");
        it("No data from Breezy Weather", "Nessun dato da Breezy Weather");
        it("updated at %s", "aggiornato alle %s");
        it("Next event", "Prossimo evento");
        it("Media player", "Lettore musicale");
        it("Music apps", "App musicali");
        it("All off", "Disattivato");
        it("On", "Attivo");
        it("%s · %d shortcut", "%s · %d scorciatoia");
        it("%s · %d shortcuts", "%s · %d scorciatoie");
        it("Quick Lock on", "Blocco rapido attivo");
        it("Quick Lock off", "Blocco rapido disattivato");
        it("vibration on", "vibrazione attiva");
        it("vibration off", "vibrazione disattivata");
        it("All allowed", "Tutto consentito");
        it("Missing permission: %s", "Manca il permesso %s");
        it("Missing permissions: %s", "Mancano i permessi %s");
        it("Clock style, font, theme colour", "Stile orologio, font, colore del tema");
        it("No hidden apps", "Nessuna app nascosta");
        it("%d hidden", "%d nascoste");
        it("Save or restore everything with a file", "Salva o ripristina tutto con un file");
        it("Version %s", "Versione %s");

        // Themes and look controls
        it("Themes", "Temi");
        it("Lavender wave", "Onda lavanda");
        it("Overlapping clock, round coloured icons", "Orologio sovrapposto, icone tonde colorate");
        it("Night rain", "Pioggia notturna");
        it("Weekday clock, white icons, no labels", "Orologio col giorno, icone bianche, senza nomi");
        it("Sakura", "Sakura");
        it("Simple clock, red dots, Ganimede button", "Orologio semplice, pallini rossi, pulsante Ganimede");
        it("Misty forest", "Bosco nebbioso");
        it("Tall vertical clock, square icons", "Orologio alto e verticale, icone quadrate");
        it("Copy theme", "Copia tema");
        it("Paste theme", "Incolla tema");
        it("Theme applied", "Tema applicato");
        it("Theme copied", "Tema copiato");
        it("Copy failed", "Copia non riuscita");
        it("No theme on the clipboard", "Negli appunti non c'è un tema");
        it("Folders", "Cartelle");
        it("Background colour", "Colore dello sfondo");
        it("Notification panel", "Tendina delle notifiche");
        it("Text size (%)", "Dimensione del testo (%)");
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
        it("Outline colour", "Colore del contorno");
        it("Light (dark wallpapers)", "Chiaro (sfondi scuri)");
        it("Dark (light wallpapers)", "Scuro (sfondi chiari)");
        it("Theme colour", "Colore del tema");
        it("Lavender", "Lavanda");
        it("Sky", "Azzurro");
        it("Mint", "Verde acqua");
        it("Leaf", "Verde foglia");
        it("Amber", "Ambra");
        it("Coral", "Corallo");
        it("Red", "Rosso");
        it("White", "Bianco");
        it("Light grey", "Grigio chiaro");
        it("Black", "Nero");
        it("AMOLED black", "Nero AMOLED");
        it("Dark blue", "Blu scuro");
        it("Widget panel", "Pannello widget");
        it("Swipe left on Home to open widgets", "Scorri a sinistra sulla Home per aprire i widget");
        it("Icon style", "Stile delle icone");
        it("Icon shape", "Forma icona");
        it("Fill", "Riempimento");
        it("Solid", "Pieno");
        it("Soft", "Tenue");
        it("Colour", "Colore");
        it("Line, Bold, Sharp, Duotone and Hollow only apply to Arcticons icons.",
                "Linea, Marcato, Spigoloso, Bicolore e Contorno valgono solo per le icone Arcticons.");
        it("Hide names of favourites", "Nascondi i nomi dei preferiti");
        it("None (original icons)", "Nessuno (icone originali)");
        it("Arcticons (built-in)", "Arcticons (integrato)");
        it("Category icons", "Icone per categoria");
        it("For apps with no icon in the pack", "Per le app senza icona nel pacchetto");
        it("Change wallpaper", "Cambia sfondo");

        // Home screen
        it("Show date", "Mostra la data");
        it("Show weather", "Mostra il meteo");
        it("Show battery percentage", "Mostra la percentuale della batteria");
        it("Show alphabet", "Mostra l'alfabeto");
        it("Tap a letter to jump to apps", "Tocca una lettera per saltare alle app");
        it("The launcher's customisable button", "Il pulsante personalizzabile del launcher");
        it("Allow home screen rotation", "Consenti la rotazione della schermata Home");
        it("Darken wallpaper behind the app list", "Scurisci lo sfondo dietro l'elenco app");
        it("Darken Home wallpaper", "Scurisci lo sfondo della Home");
        it("Blur the wallpaper", "Sfoca lo sfondo");
        it("Blur", "Sfocatura");
        it("Blur strength", "Intensità sfocatura");
        it("Blur off: battery saver is on", "Sfocatura spenta: risparmio energetico attivo");
        it("Blur off: disabled in Developer options", "Sfocatura spenta nelle Opzioni sviluppatore");
        it("This phone doesn't support blur", "Questo telefono non supporta la sfocatura");
        it("Strong", "Forte");
        // Weather
        it("No weather data received", "Nessun dato meteo ricevuto");
        it("Turn on sharing in Breezy Weather (see below).", "Attiva la condivisione in Breezy Weather (vedi sotto).");
        it("%s · updated at %s", "%s · aggiornato alle %s");
        it("How it works", "Come funziona");
        it("Ganimede is offline. The weather is read from Breezy Weather, installed on this phone, at every update.",
                "Ganimede è offline. Il meteo viene letto da Breezy Weather, installata su questo telefono, a ogni aggiornamento.");
        it("To turn it on, in Breezy Weather open:\n1. Settings\n2. Widgets & notifications (or “Data sharing”)\n3. “Send Gadgetbridge data”\n4. Choose Ganimede\nNames may differ slightly in your version of Breezy.",
                "Per attivarlo, in Breezy Weather apri:\n1. Impostazioni\n2. Widget e notifiche (o “Condivisione dati”)\n3. “Invia dati a Gadgetbridge”\n4. Scegli Ganimede\nI nomi possono essere un po' diversi nella tua versione di Breezy.");
        it("Open Breezy Weather", "Apri Breezy Weather");
        it("Get Breezy Weather", "Scarica Breezy Weather");
        it("Standard version", "Versione standard");
        it("Recommended by Breezy · IzzyOnDroid", "Consigliata da Breezy · IzzyOnDroid");
        it("FOSS version", "Versione FOSS");
        it("Free sources only · F-Droid", "Solo fonti libere · F-Droid");
        it("Options", "Opzioni");
        it("Show weather on the home screen", "Mostra il meteo nella schermata Home");
        it("Show °F instead of °C", "Mostra °F invece di °C");
        it("Tapping the weather opens", "Toccando il meteo si apre");
        it("Ganimede pop-up", "Pop-up Ganimede");

        // Calendar & productivity
        it("Calendar access", "Accesso al calendario");
        it("Needed for the agenda and the next event", "Serve per l'agenda e il prossimo evento");
        it("Date opens Ganimede's agenda", "La data apre l'agenda di Ganimede");
        it("Show the next event on the home screen", "Mostra il prossimo evento nella schermata Home");
        it("Choose calendars", "Scegli i calendari");
        it("All calendars shown", "Tutti");
        it("Calendars to show", "Calendari da mostrare");
        it("No calendars on this phone", "Nessun calendario su questo telefono");
        it("Music", "Musica");
        it("Media player on the home screen", "Lettore musicale nella schermata Home");
        it("Needed for the media player", "Serve per il lettore musicale");
        it("Needs notification access", "Serve l'accesso alle notifiche");
        it("Show music apps when headphones or speakers connect", "Mostra le app musicali quando colleghi cuffie o casse");
        it("Also with hearing aids", "Anche con apparecchi acustici");
        it("Choose music apps", "Scegli le app musicali");
        it("App order", "Ordine delle app");
        it("Show most-used apps under favourites", "Mostra le app più usate sotto i preferiti");
        it("Most-used apps first within each letter", "In ogni lettera, prima le app più usate");
        it("Long-press the home screen to create a folder. It can hold apps and widgets.",
                "Tieni premuto sulla Home per creare una cartella. Può contenere app e widget.");
        it("None chosen", "Nessuna");
        it("%d chosen", "%d scelte");

        // Search & shortcuts
        it("Swipe up on Home to search", "Scorri in su sulla Home per cercare");
        it("Find contacts", "Trova i contatti");
        it("Needs contacts permission", "Serve il permesso contatti");
        it("Search app shortcuts", "Cerca nelle scorciatoie delle app");
        it("Like “new message” or “navigate home” from your apps", "Come “nuovo messaggio” o “naviga verso casa” dalle tue app");
        it("Search Android settings", "Cerca nelle impostazioni di Android");
        it("Find pages like Wi-Fi or Bluetooth by name", "Trova pagine come Wi-Fi o Bluetooth per nome");
        it("%d saved · web pages, numbers, places, app links", "%d salvate · pagine web, numeri, luoghi, link alle app");
        it("Web search engine", "Motore di ricerca web");
        it("Web searches open in your browser.", "Le ricerche web si aprono nel browser.");
        it("They show up in search. They open a website, number, email, place or app link.",
                "Compaiono nella ricerca. Aprono un sito, un numero, un'email, un luogo o il link di un'app.");
        it("No shortcuts yet.", "Ancora nessuna scorciatoia.");
        it("Add a shortcut", "Aggiungi una scorciatoia");
        it("Edit shortcut", "Modifica scorciatoia");
        it("Name, e.g. Home", "Nome, per esempio Casa");
        it("Link", "Link");
        it("Examples:\nhttps://example.org — a web page\ntel:+390212345678 — call a number\nmailto:me@example.org — write an email\ngeo:0,0?q=Milano — a place on the map\nor any app link, like spotify:… or whatsapp://…\nhttps://it.wikipedia.org/w/index.php?search=%s — a search shortcut: %s becomes what you type in search",
                "Esempi:\nhttps://example.org — una pagina web\ntel:+390212345678 — chiama un numero\nmailto:io@example.org — scrivi un'email\ngeo:0,0?q=Milano — un luogo sulla mappa\no qualsiasi link di un'app, come spotify:… o whatsapp://…\nhttps://it.wikipedia.org/w/index.php?search=%s — una scorciatoia di ricerca: %s diventa quello che scrivi nella ricerca");
        it("Delete", "Elimina");
        it("Name missing", "Manca il nome");
        it("Invalid link", "Link non valido");

        // Gestures
        it("Double-tap Home or the alphabet to turn the screen off", "Doppio tocco sulla Home o sull'alfabeto spegne lo schermo");
        it("Accessibility for Quick Lock", "Accessibilità per il blocco rapido");
        it("Only for system actions: lock, screenshot, recent apps, power menu, notifications and quick settings. It doesn't read the screen.",
                "Serve solo per le azioni di sistema: blocco, screenshot, app recenti, spegnimento, notifiche e impostazioni rapide. Non legge lo schermo.");
        it("Vibrate on touch", "Vibrazione al tocco");

        // Notifications, Wellbeing
        it("Needed for the summary and the notification dots", "Serve per il riepilogo e i pallini delle notifiche");
        it("Non-urgent notifications arrive together, about every 6 hours", "Le notifiche non urgenti arrivano insieme, ogni 6 ore circa");
        it("Notification preview under favourites", "Anteprima delle notifiche sotto i preferiti");
        it("Or swipe right on an icon to see the app's notifications", "Oppure fai swipe a destra su un'icona per vedere le notifiche dell'app");
        it("Swipe down on the right for quick settings", "Scorri giù a destra per le impostazioni rapide");
        it("For phones with a split shade", "Per i telefoni con tendina divisa");
        it("Calls, alarms and reminders always arrive immediately. %d notifications grouped so far.",
                "Chiamate, sveglie e promemoria arrivano sempre subito. %d notifiche raggruppate finora.");
        it("Next summary around %s.", "Prossimo riepilogo verso le %s.");
        it("Real-time notifications", "Notifiche in tempo reale");
        it("Also group silent notifications", "Raggruppa anche le notifiche silenziose");
        it("Apps in the summary", "App nel riepilogo");
        it("Break after", "Pausa dopo");
        it("%d min", "%d min");
        it("1 hour", "1 ora");
        it("Apps for break reminders", "App per i promemoria pausa");
        it("Notifications permission", "Permesso notifiche");
        it("%s · break reminders", "%s · promemoria pausa");
        it("Not allowed", "Non consentito");
        it("Needed to show break reminders", "Serve per mostrare i promemoria pausa");
        it("Voice notes", "Note vocali");

        // Badge look (issue 161)
        it("Badge appearance", "Aspetto del badge");
        it("Shape and colours", "Forma e colori");
        it("Preview", "Anteprima");
        it("Shape", "Forma");
        it("Round", "Tonda");
        it("Square", "Quadrata");
        it("Dot colour", "Colore del pallino");
        it("Colour by number of notifications", "Colore per numero di notifiche");
        it("Uses the bubble colour", "Usa il colore della bolla");
        it("Add band", "Aggiungi fascia");
        it("Edit band", "Modifica fascia");
        it("Delete band", "Elimina fascia");
        it("Notification range", "Intervallo di notifiche");
        it("From", "Da");
        it("To", "A");
        it("Follows the previous band (%s)", "Segue la fascia prima (%s)");
        it("The next band starts from %d", "La fascia dopo parte da %d");
        it("End of band", "Fine della fascia");
        it("Band %s", "Fascia %s");
        it("All bands", "Tutte le fasce");
        it("The previous band extends to %d", "La fascia prima si allunga fino a %d");
        it("The previous band becomes “and more”", "La fascia prima diventa «e oltre»");
        it("The only band is kept", "L'unica fascia resta");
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
        it("Ganimede is an offline launcher. No accounts, ads or analytics. The weather comes from Breezy Weather, and backups stay in your local storage.",
                "Ganimede è un launcher offline. Niente account, pubblicità o statistiche. Il meteo arriva da Breezy Weather, i backup restano nella tua memoria locale.");
        it("Voice messages played from Ganimede's notifications aren't marked as listened in the original chat.",
                "I messaggi vocali riprodotti dalle notifiche di Ganimede non vengono segnati come ascoltati nella chat di origine.");
        it("Ganimede's app info", "Info app di Ganimede");
        it("Allowed", "Consentito");
        it("Allow", "Consenti");
        it("Allow it in App info → Permissions", "Consentilo in Info app → Permessi");
        it("Turn on \"Ganimede\" on the next screen.",
                "Attiva «Ganimede» nella schermata che si apre.");
        it("Turn on \"%s\" in Accessibility.",
                "Attiva «%s» in Accessibilità.");
        it("1. Open and turn it on.\n2. If Android blocks it, press OK.\n3. App info → ⋮ (top right) → \"Allow restricted settings\".\n4. Come back and turn it on again.\nAndroid asks this for every app installed from a file instead of a store.",
                "1. Apri e attivala.\n2. Se Android la blocca, premi OK.\n3. Info app → ⋮ (in alto a destra) → \"Consenti impostazioni con restrizioni\".\n4. Torna qui e attivala di nuovo.\nAndroid lo chiede per ogni app installata da un file invece che da uno store.");

        // Hidden apps
        it("No hidden apps. Long-press an app and choose Hide. Search still finds hidden apps.",
                "Nessuna app nascosta. Tieni premuta un'app e scegli Nascondi. La ricerca la trova comunque.");

        // Backup & restore
        it("Saves favourites, folders, names, hidden apps and settings to a file. Widgets and pinned shortcuts must be added again by hand.",
                "Salva preferiti, cartelle, nomi, app nascoste e impostazioni in un file. Widget e scorciatoie fissate vanno rimessi a mano.");
        it("Create backup", "Crea un backup");
        it("Restore a backup", "Ripristina un backup");
        it("Replaces your current setup", "Sostituisce la configurazione attuale");
        it("No file picker on this phone", "Su questo telefono non c'è un selettore di file");
        it("Wait: another operation is in progress", "Attendi: c'è già un'operazione in corso");
        it("Backup created", "Backup creato");
        it("Could not write the backup", "Impossibile scrivere il backup");
        it("Restore backup?", "Ripristinare il backup?");
        it("This replaces your current setup and can't be undone.", "Sostituisce la configurazione attuale e non si può annullare.");
        it("Restore", "Ripristina");
        it("Backup restored", "Backup ripristinato");
        it("That file isn't a Ganimede backup", "Quel file non è un backup di Ganimede");

        // Language and about
        it("Phone language", "Lingua del telefono");
        it("Version %s · GPL-3.0 licence", "Versione %s · licenza GPL-3.0");
        it("A free launcher, without Google, ads or internet.",
                "Launcher libero, senza Google, pubblicità né internet.");
        it("Weather: Breezy Weather.", "Meteo: Breezy Weather.");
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
        it("Your Home", "La tua Home");
        it("What it shows", "Cosa mostra");
        it("Behaviour", "Comportamento");
        it("This phone", "Questo telefono");
        it("Undo", "Annulla");
        it("Decrease", "Diminuisci");
        it("Increase", "Aumenta");
        it("Whole screen", "Tutto lo schermo");
        it("Screen", "Schermo");
        it("Weather", "Meteo");
        it("Align", "Allinea");
        it("Left", "Sinistra");
        it("Centre", "Centro");
        it("Right", "Destra");
        it("Space between apps", "Spazio tra le app");
        it("Drag an item: it snaps to the others. Tap the clock and pull the green dot to resize it.",
                "Trascina un elemento: si aggancia agli altri. Tocca l'orologio e tira il pallino verde per ridimensionarlo.");
        it("Restore position", "Ripristina posizione");
        it("or pull the dot",
                "oppure tira il pallino");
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
        it("Ganimede button options", "Opzioni del pulsante Ganimede");
        it("Size",
                "Dimensione");
        it("Smaller",
                "Più piccolo");
        it("Bigger",
                "Più grande");
        it("Reset",
                "Ripristina");
        it("Undone.",
                "Annullato.");
        it("at the centre",
                "al centro");
        it("snapped to",
                "agganciato a");
        it("Taken by «%s»: release it and it goes to the nearest free spot.",
                "Occupato da «%s»: rilascia e va nel posto libero più vicino.");
        it("Done",
                "Fatto");
        it("Screen edge",
                "Bordo dello schermo");
        it("Blocked: it would touch «%s». Nothing overlaps.",
                "Bloccato: toccherebbe «%s». Niente si sovrappone.");
    }

    private ItSettings() {}
}
