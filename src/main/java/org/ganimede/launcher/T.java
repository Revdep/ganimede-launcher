package org.ganimede.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.LocaleList;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.ganimede.launcher.core.Choices;

/**
 * Translations. Text is written in English in the code and looked up here by that English text.
 * Language comes from the "lang" setting: one of LANGS, or "" for the phone's language (English when the phone's is not
 * offered). Changes apply at once because every screen reads T on each rebuild.
 * Italian: settings-screen strings live in ItSettings.IT; home-screen strings, and those both use, in IT below (once each).
 * French, Spanish and Portuguese: one table each, Fr, Es, Pt.
 */
final class T {
    static final String[] LANGS = {"", "en", "it", "fr", "es", "pt"};
    static final String[] LANG_NAMES = {"Phone language", "English", "Italiano", "Français", "Español", "Português"};

    private static final Map<String, String> IT = new HashMap<>();
    private static final Map<String, Map<String, String>> TABLES = Map.of("it", IT, "fr", Fr.FR, "es", Es.ES, "pt", Pt.PT);
    /**
     * English shown for a key that is not its own English: two screens say "Now", which Italian tells apart (the calendar's
     * «Adesso», the forecast's hour «Ora»), so the hour keeps a key of its own.
     */
    private static final Map<String, String> EN = Map.of("This hour", "Now");

    /** The "lang" setting, read once and kept current by WATCH: every text on screen asks for it. */
    private static volatile String lang;
    // Held here: the settings file keeps only a weak reference to its listeners.
    private static final SharedPreferences.OnSharedPreferenceChangeListener WATCH = (p, k) -> {
        if (k == null || k.equals("lang")) lang = p.getString("lang", ""); // null: everything was cleared (a restore)
    };

    /** The language in use, one of LANGS (never ""). */
    static String language(Context c) {
        if (lang == null) {
            SharedPreferences p = Prefs.of(c);
            p.registerOnSharedPreferenceChangeListener(WATCH);
            lang = p.getString("lang", "");
        }
        return Choices.language(LANGS, lang, lang.isEmpty() ? phoneLanguages() : List.of());
    }

    /** The phone's languages, the one it prefers first. */
    private static List<String> phoneLanguages() {
        LocaleList preferred = LocaleList.getDefault();
        List<String> out = new ArrayList<>();
        for (int i = 0; i < preferred.size(); i++) out.add(preferred.get(i).getLanguage());
        return out;
    }

    /** A language's name for a row or a summary: the phone's said in the language in use, the others each in their own. */
    static String langName(Context c, String value) {
        return value.isEmpty() ? t(c, LANG_NAMES[0]) : Choices.label(LANG_NAMES, LANGS, value);
    }

    static Locale locale(Context c) {
        String l = language(c);
        return Locale.forLanguageTag(l.equals("pt") ? "pt-BR" : l);
    }

    static void refresh(SharedPreferences p) {
        lang = p.getString("lang", "");
    }

    /** The text in the chosen language (falls back to the English text). */
    static String t(Context c, String en) {
        String s = TABLES.getOrDefault(language(c), Map.of()).get(en);
        return s != null ? s : EN.getOrDefault(en, en);
    }

    /** Translated format string: t(c, "Search %s for “%s”") then String.format. */
    static String f(Context c, String en, Object... args) {
        return String.format(locale(c), t(c, en), args);
    }

    private static void it(String en, String it) {
        IT.put(en, it);
    }

    static {
        // Home screen, list and search
        it("Home screen", "Schermata Home");
        it("All apps", "Tutte le app");
        it("Search apps, contacts, shortcuts…", "Cerca app, contatti, scorciatoie…");
        it("Launcher settings", "Impostazioni launcher");
        it("Long-press an app in the list to add it here.",
                "Tieni premuta un'app nell'elenco per aggiungerla qui.");
        it("Hidden", "Nascoste");
        it("Recently installed apps", "App installate di recente");
        it("Contacts", "Contatti");
        it("Show all (%d)", "Mostra tutti (%d)");
        it("Shortcuts", "Scorciatoie");
        it("Settings pages", "Pagine impostazioni");
        it("Web", "Web");
        it("Search %s for “%s”", "Cerca “%2$s” con %1$s");
        it("No browser found", "Nessun browser trovato");
        it("Open agenda", "Apri agenda");
        it("Open calendar", "Apri calendario");
        it("No app can open this", "Nessuna app può aprirlo");
        it("Could not open %s", "Impossibile aprire %s");
        it("set weather", "imposta meteo");
        it("weather", "meteo");
        // App menu
        it("Add to favourites", "Aggiungi ai preferiti");
        it("Remove from favourites", "Rimuovi dai preferiti");
        it("Move up", "Sposta su");
        it("Move down", "Sposta giù");
        it("Pin a shortcut to favourites…", "Fissa una scorciatoia nei preferiti…");
        it("Add to pop-up folder…", "Aggiungi a una cartella pop-up…");
        it("Rename", "Rinomina");
        it("Hide", "Nascondi");
        it("Unhide", "Mostra di nuovo");
        it("Music app (show with headphones)", "App musicale (mostra con le cuffie)");
        it("Break reminder", "Promemoria pausa");
        it("Notification summary", "Riepilogo notifiche");
        it("App info", "Info app");
        it("Uninstall", "Disinstalla");
        it("Ganimede settings", "Impostazioni Ganimede");
        it("Pin shortcut", "Fissa scorciatoia");
        it("This shortcut can't be opened", "Questa scorciatoia non si può aprire");
        it("This shortcut is no longer available", "Questa scorciatoia non è più disponibile");
        it("Remove", "Rimuovi");
        it("Cancel", "Annulla");
        it("Save", "Salva");
        it("Close", "Chiudi");
        it("Original name", "Nome originale");
        it("%s is back in the list.", "%s è di nuovo nell'elenco.");
        it("%s hidden. Search still finds it.", "%s nascosta. La ricerca la trova comunque.");
        // Home menu, pop-ups, widgets
        it("Widget", "Widget");
        it("Add widget", "Aggiungi widget");
        it("Remove widget", "Rimuovi widget");
        it("Edit widget", "Modifica widget");
        it("Remove this widget from the panel?", "Togliere questo widget dal pannello?");
        it("Remove this widget from the pop-up?", "Togliere questo widget dal pop-up?");
        it("Resize", "Ridimensiona");
        it("Move to…", "Sposta in…");
        it("Moved to %s", "Spostato in %s");
        it("Moved to the widget panel", "Spostato nel pannello widget");
        it("The widget panel is off. Turn it on now?", "Il pannello widget non è attivo. Vuoi attivarlo ora?");
        it("No more room here, use another folder", "Non hai più spazio qui, usa un'altra cartella");
        it("Taller", "Più alto");
        it("Shorter", "Più basso");
        it("Move to the next page", "Sposta alla pagina successiva");
        it("Move to the previous page", "Sposta alla pagina precedente");
        it("Page %d of %d", "Pagina %d di %d");
        it("Create pop-up folder", "Crea cartella pop-up");
        it("Notifications", "Notifiche");
        it("Wallpaper", "Sfondo");
        it("Settings", "Impostazioni");
        it("Folder name", "Nome cartella");
        it("Folder", "Cartella");
        it("+ New folder", "+ Nuova cartella");
        it("Choose apps", "Scegli app");
        it("Customise folder", "Personalizza cartella");
        it("Use the defaults", "Usa i valori predefiniti");
        it("Rows", "Righe");
        it("None", "Nessuno");
        it("Delete folder", "Elimina cartella");
        it("Apps in this pop-up", "App in questo pop-up");
        it("This pop-up is empty. Add apps or a widget below.", "Questo pop-up è vuoto. Aggiungi app o un widget qui sotto.");
        it("✎ Edit pop-up", "✎ Modifica pop-up");
        it("Position %1$d of %2$d", "Posizione %1$d di %2$d");
        // Notifications pop-up
        it("No notifications", "Nessuna notifica");
        it("%s, 1 notification", "%s, 1 notifica");
        it("%s, %d notifications", "%s, %d notifiche");
        it("Notifications disconnected: turn notification access off and on again for Ganimede", "Notifiche scollegate: disattiva e riattiva l'accesso alle notifiche per Ganimede");
        it("Allow notification access in settings first", "Prima consenti l'accesso alle notifiche nelle impostazioni");
        it("Clear all", "Cancella tutte");
        it("You", "Tu");
        it("Open in %s", "Apri in %s");
        it("Dismiss", "Ignora");
        it("now", "ora");
        it("%d h", "%d h");
        // Calendar and weather
        it("Your agenda", "La tua agenda");
        it("No events in the next two weeks.", "Nessun evento nelle prossime due settimane.");
        it("New event", "Nuovo evento");
        it("Calendar", "Calendario");
        it("Today", "Oggi");
        it("Tomorrow", "Domani");
        it("Now", "Adesso");
        it("All day", "Tutto il giorno");
        it("updated %s · %s", "aggiornato %s · %s");
        it("Feels like %s", "Percepita %s");
        it("rain at %s", "pioggia alle %s");
        it("from %s to %s", "da %s a %s");
        it("now %s", "adesso %s");
        it("rain %d%%", "pioggia %d%%");
        it("Next hours", "Prossime ore");
        it("This hour", "Ora");
        it("Days", "Giorni");
        it("Humidity", "Umidità");
        it("Wind", "Vento");
        it("UV", "UV");
        it("Sunrise · Sunset", "Alba · Tramonto");
        // UV levels on the WHO scale (Wx.uvTxt), shown lowercase after the index
        it("Low", "Basso");
        it("Moderate", "Moderato");
        it("High", "Alto");
        it("Very high", "Molto alto");
        it("Extreme", "Estremo");
        it("Breezy Weather", "Breezy Weather");
        it("Weather", "Meteo");
        it("Clear", "Sereno");
        it("Mostly clear", "Poco nuvoloso");
        it("Partly cloudy", "Parzialmente nuvoloso");
        it("Cloudy", "Nuvoloso");
        it("Fog", "Nebbia");
        it("Drizzle", "Pioviggine");
        it("Rain", "Pioggia");
        it("Snow", "Neve");
        it("Thunderstorm", "Temporale");
        // Quick lock and break reminders
        it("Quick Lock", "Blocco rapido");
        it("Time for a break?", "È ora di una pausa?");
        it("You've been on %s for %d minutes.", "Sei su %s da %d minuti.");
        it("Break reminders", "Promemoria pausa");
        it("Break reminders need the notification permission", "I promemoria pausa richiedono il permesso notifiche");
        // Settings pages found by search
        it("Android settings", "Impostazioni Android");
        it("Mobile data", "Dati mobili");
        it("Airplane mode", "Modalità aereo");
        it("Hotspot and tethering", "Hotspot e tethering");
        it("Display and brightness", "Display e luminosità");
        it("Sound and vibration", "Suoni e vibrazione");
        it("Do Not Disturb", "Non disturbare");
        it("Battery", "Batteria");
        it("Storage", "Spazio di archiviazione");
        it("Apps", "App");
        it("Default apps", "App predefinite");
        it("App notifications", "Notifiche app");
        it("Location", "Posizione");
        it("Security", "Sicurezza");
        it("Privacy", "Privacy");
        it("Accessibility", "Accessibilità");
        it("Language and keyboard", "Lingua e tastiera");
        it("Date and time", "Data e ora");
        it("Accounts", "Account");
        it("Developer options", "Opzioni sviluppatore");
        it("About phone", "Info telefono");
        it("Wallpaper and style", "Sfondo e stile");
        it("Cast", "Trasmetti");
        it("Night Light", "Luminosità notturna");
        it("Data usage", "Utilizzo dati");
        // Menus, folders, pinned shortcuts and web apps
        it("More", "Altro");
        it("Create", "Crea");
        it("Add apps to this folder now?", "Vuoi aggiungere app a questa cartella adesso?");
        it("Yes, choose apps", "Sì, scegli le app");
        it("Later", "Più tardi");
        it("Added to %s", "Aggiunta a %s");
        it("Remove from this folder", "Rimuovi dalla cartella");
        it("Add “%s”", "Aggiungi “%s”");
        it("Added", "Aggiunto");
        it("Add", "Aggiungi");
        it("Couldn't add widget", "Non è stato possibile aggiungere il widget");
        // Ganimede button
        it("Ganimede button", "Pulsante Ganimede");
        it("Button icon", "Icona del pulsante");
        it("Default icon", "Predefinita");
        it("Grey", "Grigia");
        it("Grey on black", "Grigia su nero");
        it("Colours on black", "Colori su nero");
        it("Choose image", "Scegli immagine");
        it("That image could not be used", "Non è stato possibile usare quell'immagine");
        it("Tap", "Tocco");
        it("Double tap", "Doppio tocco");
        it("Triple tap", "Triplo tocco");
        it("Long press", "Pressione lunga");
        it("Nothing", "Niente");
        it("Open the button's pop-up", "Apri il pop-up del pulsante");
        it("Search", "Cerca");
        it("Notifications (Ganimede)", "Notifiche (Ganimede)");
        it("Notification shade", "Tendina notifiche");
        it("Quick settings", "Impostazioni rapide");
        it("Switch light / dark mode", "Cambia aspetto chiaro / scuro");
        it("Screenshot", "Screenshot");
        it("Camera", "Fotocamera");
        it("Video camera", "Videocamera");
        it("Flashlight on / off", "Torcia accesa / spenta");
        it("Play / pause music", "Riproduci / metti in pausa la musica");
        it("Lock the screen", "Blocca lo schermo");
        it("Recent apps", "App recenti");
        it("Power menu", "Menu di spegnimento");
        it("Agenda", "Agenda");
        it("Weather forecast", "Previsioni meteo");
        it("Wi-Fi panel", "Pannello Wi-Fi");
        it("Volume panel", "Pannello volume");
        it("Open %s", "Apri %s");
        it("An app that is no longer installed", "Un'app non più installata");
        it("This phone has no flashlight", "Questo telefono non ha la torcia");
        it("Off", "Disattivato");
        it("Show the Ganimede button", "Mostra il pulsante Ganimede");
        it("A customisable button", "Un pulsante personalizzabile");
        it("Gestures", "Gesti");
        it("With double or triple tap on, a single tap responds with a slight delay.",
                "Con doppio o triplo tocco attivi, il tocco singolo risponde con un attimo di ritardo.");
        it("Screenshot, lock, recent apps, power menu and quick settings need Quick Lock (Settings → Gestures).",
                "Screenshot, blocco, app recenti, spegnimento e impostazioni rapide richiedono Blocco rapido (Impostazioni → Gesti).");
        it("Open an app…", "Apri un'app…");
        it("An app's shortcut…", "Una scorciatoia di un'app…");
        it("One of my shortcuts…", "Una delle mie scorciatoie…");
        it("This app has no shortcuts", "Questa app non ha scorciatoie");
        it("To use app shortcuts, set Ganimede as your default Home app", "Per usare le scorciatoie delle app, imposta Ganimede come Home predefinita");
        it("No shortcuts. Add them in Search & shortcuts → My shortcuts", "Nessuna scorciatoia. Aggiungile in Ricerca e scorciatoie → Le mie scorciatoie");
        // Layout and alphabet
        it("Ganimede is now your Home screen", "Ganimede ora è la tua schermata Home");
        // Setup wizard
        it("Back", "Indietro");
        it("Next", "Avanti");
        it("Previous", "Precedente");
        it("Back 10 seconds", "Indietro di 10 secondi");
        it("Forward 10 seconds", "Avanti di 10 secondi");
        it("Next player", "Lettore successivo");
        it("Previous player", "Lettore precedente");
        it("Play", "Riproduci");
        it("(No title)", "(Senza titolo)");
        it("Needs Android 9 or newer", "Richiede Android 9 o successivo");
        it("Start", "Inizia");
        it("Welcome", "Benvenuto");
        it("Make it your home", "Rendila la tua Home");
        it("Make it yours", "Personalizzala");
        it("Your favourite apps", "Le tue app preferite");
        it("Icons", "Icone");
        it("Font", "Carattere");
        it("Clock", "Orologio");
        it("The Ganimede button", "Il pulsante Ganimede");
        it("All set", "Tutto pronto");
        it("Welcome to Ganimede", "Benvenuto in Ganimede");
        it("Choose your language.",
                "Scegli la lingua.");
        it("Set Ganimede as your Home app.",
                "Imposta Ganimede come app Home.");
        it("Ganimede opens when you press Home", "Ganimede si apre quando premi Home");
        it("You can do it later in Settings.", "Puoi farlo più tardi nelle Impostazioni.");
        it("Choose your apps, icons, font, clock and button now, or start with the default settings.",
                "Scegli ora app, icone, carattere, orologio e pulsante, o parti dalle impostazioni standard.");
        it("Customise now", "Personalizza adesso");
        it("5 steps", "5 passi");
        it("Use default settings", "Usa le impostazioni standard");
        it("Tick the apps you use most: they go on Home.",
                "Spunta le app che usi di più: andranno sulla Home.");
        it("Icon pack", "Pacchetto icone");
        it("Overwrite your customised icons with the new icon pack?", "Vuoi sovrascrivere le icone che hai personalizzato col nuovo icon pack?");
        it("Yes", "Sì");
        it("No", "No");
        it("Make a backup", "Fai un backup");
        it("A button that does what you choose with a tap, double or triple tap and long-press: open an app, take a screenshot, turn on the flashlight and more. Drag it wherever you like.",
                "Un pulsante che fa quello che scegli con tocco, doppio o triplo tocco e pressione lunga: aprire un'app, fare uno screenshot, accendere la torcia e altro. Trascinalo dove vuoi.");
        it("Use the Ganimede button", "Usa il pulsante Ganimede");
        it("You can turn it on later in Settings → Ganimede button.", "Puoi attivarlo più tardi in Impostazioni → Pulsante Ganimede.");
        it("Swipe up to search apps, contacts and shortcuts. Long-press Home for folders and settings. Long-press an app for its options.",
                "Scorri in su per cercare app, contatti e scorciatoie. Tieni premuto sulla Home per cartelle e impostazioni. Tieni premuta un'app per le sue opzioni.");
        it("Long-press Home → Ganimede settings", "Tieni premuto sulla Home → Impostazioni Ganimede");
        it("Repeat the initial setup", "Ripeti la configurazione iniziale");
        // Layout
        it("Icon size", "Dimensione icone");
        it("Default size", "Dimensione standard");
        it("Reset to default size?", "Tornare alla dimensione standard?");
        it("Yes", "Sì");
        it("No", "No");
        it("Arrange pages", "Ordina pagine");
        it("App name size (%)", "Dimensione nomi delle app (%)");
        it("Original", "Originale");
        it("Squircle", "Squircle");
        it("Circle", "Cerchio");
        it("Rounded square", "Quadrato arrotondato");
        it("Teardrop", "Goccia");
        it("No shape", "Nessuna forma");
        it("Line", "Linea");
        it("Bold", "Marcato");
        it("Sharp", "Spigoloso");
        it("Duotone", "Bicolore");
        it("Hollow", "Contorno");
        it("Dots", "Puntini");
        it("Add to home screen", "Aggiungi alla Home");
        it("Clock, tap for alarms", "Orologio, tocca per le sveglie");
        it("Tap to open", "Tocca per aprire");
        it("Open link", "Apri link");
        it("Voice message", "Messaggio vocale");
        it("Play voice message", "Riproduci il messaggio vocale");
        it("Pause", "Pausa");
        it("Loading…", "Caricamento…");
        it("Can't play this voice message", "Impossibile riprodurre questo messaggio vocale");
        it("Open", "Apri");
        it("Call %s", "Chiama %s");
        it("Message %s", "Messaggio a %s");
        it("Email %s", "Email a %s");
        it("Choose favourites", "Scegli i preferiti");
        it("App icon…", "Icona dell'app…");
        it("Original icon", "Icona originale");
        it("Icon for %s", "Icona per %s");
        it("Icon…", "Icona…");
        it("All icon packs", "Tutti i pacchetti di icone");
        it("Search icons", "Cerca icone");
        it("Left-hand use (mirrored)", "Uso con la mano sinistra (specchiato)");
        it("Alphabet on the left, everything aligned to the right", "Alfabeto a sinistra, tutto allineato a destra");
        it("Alphabet", "Alfabeto");
        it("Alphabet: touch and slide to jump to apps", "Alfabeto: tocca e scorri per saltare alle app");
        it("Letter colour", "Colore lettere");
        it("Same as the text", "Come il testo");
        it("The alphabet responds even when hidden. The edge stays free for the Back gesture.",
                "L'alfabeto risponde anche quando è nascosto. Il bordo resta sempre libero per il gesto Indietro.");
        it("Quick actions", "Azioni rapide");
        it("Search “%s” in %s", "Cerca “%s” in %s");
        it("Search “%s” on %s", "Cerca “%s” su %s");
        it("New alarm", "Nuova sveglia");
        it("New timer", "Nuovo timer");
        it("Alarms", "Sveglie");
        it("New contact", "Nuovo contatto");
        it("New email", "Nuova email");
        it("New message", "Nuovo messaggio");
        it("Phone keypad", "Tastierino telefono");
        it("Take a photo", "Scatta una foto");
        it("Record a video", "Registra un video");
        ItSettings.IT.forEach(IT::putIfAbsent);
    }

    private T() {}
}
