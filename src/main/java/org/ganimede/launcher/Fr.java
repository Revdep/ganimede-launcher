package org.ganimede.launcher;

import java.util.HashMap;
import java.util.Map;

/**
 * French for every text of the app, looked up by its English text (see T.t). The home screen's and the settings' texts,
 * in the order of T and ItSettings.
 */
final class Fr {
    static final Map<String, String> FR = new HashMap<>();

    private static void fr(String en, String fr) {
        FR.put(en, fr);
    }

    static {
        // Home screen, list and search
        fr("Home screen", "Écran d'accueil");
        fr("All apps", "Toutes les applis");
        fr("Search apps, contacts, shortcuts…", "Rechercher applis, contacts, raccourcis…");
        fr("Launcher settings", "Paramètres du lanceur");
        fr("Long-press an app in the list to add it here.", "Appuyez longuement sur une appli de la liste pour l'ajouter ici.");
        fr("Hidden", "Masquées");
        fr("Recently installed apps", "Applis installées récemment");
        fr("Contacts", "Contacts");
        fr("Show all (%d)", "Tout afficher (%d)");
        fr("Shortcuts", "Raccourcis");
        fr("Settings pages", "Pages de paramètres");
        fr("Web", "Web");
        fr("Search %s for “%s”", "Rechercher « %2$s » avec %1$s");
        fr("No browser found", "Aucun navigateur trouvé");
        fr("Open agenda", "Ouvrir l'agenda");
        fr("Open calendar", "Ouvrir le calendrier");
        fr("No app can open this", "Aucune appli ne peut l'ouvrir");
        fr("Could not open %s", "Impossible d'ouvrir %s");
        fr("set weather", "définir la météo");
        fr("weather", "météo");

        // App menu
        fr("Add to favourites", "Ajouter aux favoris");
        fr("Remove from favourites", "Retirer des favoris");
        fr("Move up", "Monter");
        fr("Move down", "Descendre");
        fr("Pin a shortcut to favourites…", "Épingler un raccourci aux favoris…");
        fr("Add to pop-up folder…", "Ajouter à un dossier pop-up…");
        fr("Rename", "Renommer");
        fr("Hide", "Masquer");
        fr("Unhide", "Afficher");
        fr("Music app (show with headphones)", "Appli musicale (afficher avec un casque)");
        fr("Break reminder", "Rappel de pause");
        fr("Notification summary", "Résumé des notifications");
        fr("App info", "Infos sur l'appli");
        fr("Uninstall", "Désinstaller");
        fr("Ganimede settings", "Paramètres de Ganimede");
        fr("Pin shortcut", "Épingler le raccourci");
        fr("This shortcut can't be opened", "Ce raccourci ne peut pas être ouvert");
        fr("This shortcut is no longer available", "Ce raccourci n'est plus disponible");
        fr("Remove", "Retirer");
        fr("Cancel", "Annuler");
        fr("Save", "Enregistrer");
        fr("Close", "Fermer");
        fr("Original name", "Nom d'origine");
        fr("%s is back in the list.", "%s est de retour dans la liste.");
        fr("%s hidden. Search still finds it.", "%s masquée. La recherche la trouve quand même.");

        // Home menu, pop-ups, widgets
        fr("Widget", "Widget");
        fr("Add widget", "Ajouter un widget");
        fr("Remove widget", "Retirer le widget");
        fr("Edit widget", "Modifier le widget");
        fr("Remove this widget from the panel?", "Retirer ce widget du panneau ?");
        fr("Remove this widget from the pop-up?", "Retirer ce widget du pop-up ?");
        fr("Resize", "Redimensionner");
        fr("Move to…", "Déplacer vers…");
        fr("Moved to %s", "Déplacé vers %s");
        fr("Moved to the widget panel", "Déplacé vers le panneau de widgets");
        fr("The widget panel is off. Turn it on now?", "Le panneau de widgets est désactivé. L'activer maintenant ?");
        fr("Taller", "Plus haut");
        fr("Shorter", "Moins haut");
        fr("Move to the next page", "Déplacer vers la page suivante");
        fr("Move to the previous page", "Déplacer vers la page précédente");
        fr("Page %d of %d", "Page %d sur %d");
        fr("Create pop-up folder", "Créer un dossier pop-up");
        fr("Notifications", "Notifications");
        fr("Wallpaper", "Fond d'écran");
        fr("Settings", "Paramètres");
        fr("Folder name", "Nom du dossier");
        fr("Folder", "Dossier");
        fr("+ New folder", "+ Nouveau dossier");
        fr("Choose apps", "Choisir des applis");
        fr("Customise folder", "Personnaliser le dossier");
        fr("Use the defaults", "Utiliser les valeurs par défaut");
        fr("Rows", "Lignes");
        fr("None", "Aucun");
        fr("Delete folder", "Supprimer le dossier");
        fr("Apps in this pop-up", "Applis de ce pop-up");
        fr("This pop-up is empty. Add apps or a widget below.", "Ce pop-up est vide. Ajoutez des applis ou un widget ci-dessous.");
        fr("✎ Edit pop-up", "✎ Modifier le pop-up");
        fr("Position %1$d of %2$d", "Position %1$d sur %2$d");

        // Notifications pop-up
        fr("No notifications", "Aucune notification");
        fr("%s, 1 notification", "%s, 1 notification");
        fr("%s, %d notifications", "%s, %d notifications");
        fr("Notifications disconnected: turn notification access off and on again for Ganimede",
                "Notifications déconnectées : désactivez puis réactivez l'accès aux notifications pour Ganimede");
        fr("Allow notification access in settings first", "Autorisez d'abord l'accès aux notifications dans les paramètres");
        fr("Clear all", "Tout effacer");
        fr("You", "Vous");
        fr("Open in %s", "Ouvrir dans %s");
        fr("Dismiss", "Ignorer");
        fr("now", "à l'instant");
        fr("%d h", "%d h");

        // Calendar and weather
        fr("Your agenda", "Votre agenda");
        fr("No events in the next two weeks.", "Aucun événement dans les deux prochaines semaines.");
        fr("New event", "Nouvel événement");
        fr("Calendar", "Calendrier");
        fr("Today", "Aujourd'hui");
        fr("Tomorrow", "Demain");
        fr("Now", "Maintenant");
        fr("All day", "Toute la journée");
        fr("updated %s · %s", "mis à jour %s · %s");
        fr("Feels like %s", "Ressenti %s");
        fr("rain at %s", "pluie à %s");
        fr("from %s to %s", "de %s à %s");
        fr("now %s", "maintenant %s");
        fr("rain %d%%", "pluie %d %%");
        fr("Next hours", "Heures suivantes");
        fr("This hour", "Cette heure");
        fr("Days", "Jours");
        fr("Humidity", "Humidité");
        fr("Wind", "Vent");
        fr("UV", "UV");
        fr("Sunrise · Sunset", "Lever · Coucher du soleil");

        // UV levels on the WHO scale (Wx.uvTxt), shown lowercase after the index
        fr("Low", "Faible");
        fr("Moderate", "Modéré");
        fr("High", "Élevé");
        fr("Very high", "Très élevé");
        fr("Extreme", "Extrême");
        fr("Breezy Weather", "Breezy Weather");
        fr("Weather", "Météo");
        fr("Clear", "Dégagé");
        fr("Mostly clear", "Peu nuageux");
        fr("Partly cloudy", "Partiellement nuageux");
        fr("Cloudy", "Nuageux");
        fr("Fog", "Brouillard");
        fr("Drizzle", "Bruine");
        fr("Rain", "Pluie");
        fr("Snow", "Neige");
        fr("Thunderstorm", "Orage");

        // Quick lock and break reminders
        fr("Quick Lock", "Verrouillage rapide");
        fr("Time for a break?", "C'est l'heure de faire une pause ?");
        fr("You've been on %s for %d minutes.", "Vous êtes sur %s depuis %d minutes.");
        fr("Break reminders", "Rappels de pause");
        fr("Break reminders need the notification permission", "Les rappels de pause nécessitent l'autorisation des notifications");

        // Settings pages found by search
        fr("Android settings", "Paramètres Android");
        fr("Mobile data", "Données mobiles");
        fr("Airplane mode", "Mode Avion");
        fr("Hotspot and tethering", "Point d'accès et partage de connexion");
        fr("Display and brightness", "Affichage et luminosité");
        fr("Sound and vibration", "Son et vibration");
        fr("Do Not Disturb", "Ne pas déranger");
        fr("Battery", "Batterie");
        fr("Storage", "Stockage");
        fr("Apps", "Applis");
        fr("Default apps", "Applis par défaut");
        fr("App notifications", "Notifications des applis");
        fr("Location", "Localisation");
        fr("Security", "Sécurité");
        fr("Privacy", "Confidentialité");
        fr("Accessibility", "Accessibilité");
        fr("Language and keyboard", "Langues et saisie");
        fr("Date and time", "Date et heure");
        fr("Accounts", "Comptes");
        fr("Developer options", "Options pour les développeurs");
        fr("About phone", "À propos du téléphone");
        fr("Wallpaper and style", "Fond d'écran et style");
        fr("Cast", "Diffuser");
        fr("Night Light", "Éclairage nocturne");
        fr("Data usage", "Utilisation des données");

        // Menus, folders, pinned shortcuts and web apps
        fr("More", "Plus");
        fr("Create", "Créer");
        fr("Add apps to this folder now?", "Ajouter des applis à ce dossier maintenant ?");
        fr("Yes, choose apps", "Oui, choisir des applis");
        fr("Later", "Plus tard");
        fr("Added to %s", "Ajoutée à %s");
        fr("Remove from this folder", "Retirer de ce dossier");
        fr("Add “%s”", "Ajouter « %s »");
        fr("Added", "Ajouté");
        fr("Add", "Ajouter");
        fr("Couldn't add widget", "Impossible d'ajouter le widget");

        // Ganimede button
        fr("Ganimede button", "Bouton Ganimede");
        fr("Button icon", "Icône du bouton");
        fr("Default icon", "Par défaut");
        fr("Grey", "Grise");
        fr("Grey on black", "Grise sur noir");
        fr("Colours on black", "Couleurs sur noir");
        fr("Choose image", "Choisir une image");
        fr("That image could not be used", "Cette image n'a pas pu être utilisée");
        fr("Tap", "Appui");
        fr("Double tap", "Double appui");
        fr("Triple tap", "Triple appui");
        fr("Long press", "Appui long");
        fr("Nothing", "Rien");
        fr("Open the button's pop-up", "Ouvrir le pop-up du bouton");
        fr("Search", "Rechercher");
        fr("Notifications (Ganimede)", "Notifications (Ganimede)");
        fr("Notification shade", "Volet des notifications");
        fr("Quick settings", "Réglages rapides");
        fr("Switch light / dark mode", "Basculer entre thème clair et sombre");
        fr("Screenshot", "Capture d'écran");
        fr("Camera", "Appareil photo");
        fr("Video camera", "Caméra vidéo");
        fr("Flashlight on / off", "Lampe de poche allumée / éteinte");
        fr("Play / pause music", "Lire / mettre en pause la musique");
        fr("Lock the screen", "Verrouiller l'écran");
        fr("Recent apps", "Applis récentes");
        fr("Power menu", "Menu d'alimentation");
        fr("Agenda", "Agenda");
        fr("Weather forecast", "Prévisions météo");
        fr("Wi-Fi panel", "Panneau Wi-Fi");
        fr("Volume panel", "Panneau du volume");
        fr("Open %s", "Ouvrir %s");
        fr("An app that is no longer installed", "Une appli qui n'est plus installée");
        fr("This phone has no flashlight", "Ce téléphone n'a pas de lampe de poche");
        fr("Off", "Désactivé");
        fr("Show the Ganimede button", "Afficher le bouton Ganimede");
        fr("A customisable button", "Un bouton personnalisable");
        fr("Gestures", "Gestes");
        fr("With double or triple tap on, a single tap responds with a slight delay.",
                "Quand le double ou le triple appui est activé, l'appui simple répond avec un léger délai.");
        fr("Screenshot, lock, recent apps, power menu and quick settings need Quick Lock (Settings → Gestures).",
                "La capture d'écran, le verrouillage, les applis récentes, le menu d'alimentation et les réglages rapides nécessitent le Verrouillage rapide (Paramètres → Gestes).");
        fr("Open an app…", "Ouvrir une appli…");
        fr("An app's shortcut…", "Un raccourci d'appli…");
        fr("One of my shortcuts…", "Un de mes raccourcis…");
        fr("This app has no shortcuts", "Cette appli n'a pas de raccourcis");
        fr("To use app shortcuts, set Ganimede as your default Home app",
                "Pour utiliser les raccourcis des applis, définissez Ganimede comme appli d'accueil par défaut");
        fr("No shortcuts. Add them in Search & shortcuts → My shortcuts",
                "Aucun raccourci. Ajoutez-en dans Recherche et raccourcis → Mes raccourcis");

        // Layout and alphabet
        fr("Ganimede is now your Home screen", "Ganimede est maintenant votre écran d'accueil");

        // Setup wizard
        fr("Back", "Retour");
        fr("Next", "Suivant");
        fr("Previous", "Précédent");
        fr("Next player", "Lecteur suivant");
        fr("Previous player", "Lecteur précédent");
        fr("Play", "Lire");
        fr("(No title)", "(Sans titre)");
        fr("Needs Android 9 or newer", "Nécessite Android 9 ou version ultérieure");
        fr("Start", "Commencer");
        fr("Welcome", "Bienvenue");
        fr("Make it your home", "Faites-en votre accueil");
        fr("Make it yours", "Personnalisez-le");
        fr("Your favourite apps", "Vos applis préférées");
        fr("Icons", "Icônes");
        fr("Font", "Police");
        fr("Clock", "Horloge");
        fr("The Ganimede button", "Le bouton Ganimede");
        fr("All set", "Tout est prêt");
        fr("Welcome to Ganimede", "Bienvenue dans Ganimede");
        fr("Choose your language.", "Choisissez votre langue.");
        fr("Set Ganimede as your Home app.", "Définissez Ganimede comme appli d'accueil.");
        fr("Ganimede opens when you press Home", "Ganimede s'ouvre quand vous appuyez sur Accueil");
        fr("You can do it later in Settings.", "Vous pourrez le faire plus tard dans les Paramètres.");
        fr("Choose your apps, icons, font, clock and button now, or start with the default settings.",
                "Choisissez dès maintenant vos applis, icônes, police, horloge et bouton, ou commencez avec les paramètres par défaut.");
        fr("Customise now", "Personnaliser maintenant");
        fr("5 steps", "5 étapes");
        fr("Use default settings", "Utiliser les paramètres par défaut");
        fr("Tick the apps you use most: they go on Home.",
                "Cochez les applis que vous utilisez le plus : elles iront sur l'écran d'accueil.");
        fr("Icon pack", "Pack d'icônes");
        fr("Overwrite your customised icons with the new icon pack?", "Remplacer vos icônes personnalisées par le nouveau pack d'icônes ?");
        fr("Yes", "Oui");
        fr("No", "Non");
        fr("Make a backup", "Faire une sauvegarde");
        fr("A button that does what you choose with a tap, double or triple tap and long-press: open an app, take a screenshot, turn on the flashlight and more. Drag it wherever you like.",
                "Un bouton qui fait ce que vous choisissez par appui, double appui, triple appui et appui long : ouvrir une appli, faire une capture d'écran, allumer la lampe de poche et plus encore. Faites-le glisser où vous voulez.");
        fr("Use the Ganimede button", "Utiliser le bouton Ganimede");
        fr("You can turn it on later in Settings → Ganimede button.",
                "Vous pourrez l'activer plus tard dans Paramètres → Bouton Ganimede.");
        fr("Swipe up to search apps, contacts and shortcuts. Long-press Home for folders and settings. Long-press an app for its options.",
                "Balayez vers le haut pour rechercher applis, contacts et raccourcis. Appuyez longuement sur l'écran d'accueil pour les dossiers et les paramètres. Appuyez longuement sur une appli pour ses options.");
        fr("Long-press Home → Ganimede settings", "Appui long sur l'écran d'accueil → Paramètres de Ganimede");
        fr("Repeat the initial setup", "Refaire la configuration initiale");

        // Layout
        fr("Icon size", "Taille des icônes");
        fr("Default size", "Taille par défaut");
        fr("Reset to default size?", "Revenir à la taille par défaut ?");
        fr("Arrange pages", "Organiser les pages");
        fr("App name size (%)", "Taille des noms d'applis (%)");
        fr("Original", "Original");
        fr("Squircle", "Squircle");
        fr("Circle", "Cercle");
        fr("Rounded square", "Carré arrondi");
        fr("Teardrop", "Goutte");
        fr("No shape", "Aucune forme");
        fr("Line", "Ligne");
        fr("Bold", "Gras");
        fr("Sharp", "Angulaire");
        fr("Duotone", "Bicolore");
        fr("Hollow", "Contour");
        fr("Dots", "Points");
        fr("Add to home screen", "Ajouter à l'écran d'accueil");
        fr("Clock, tap for alarms", "Horloge, appuyez pour les alarmes");
        fr("Tap to open", "Appuyez pour ouvrir");
        fr("Open link", "Ouvrir le lien");
        fr("Voice message", "Message vocal");
        fr("Play voice message", "Lire le message vocal");
        fr("Pause", "Pause");
        fr("Loading…", "Chargement…");
        fr("Can't play this voice message", "Impossible de lire ce message vocal");
        fr("Open", "Ouvrir");
        fr("Call %s", "Appeler %s");
        fr("Message %s", "Message à %s");
        fr("Email %s", "E-mail à %s");
        fr("Choose favourites", "Choisir les favoris");
        fr("App icon…", "Icône de l'appli…");
        fr("Original icon", "Icône d'origine");
        fr("Icon for %s", "Icône de %s");
        fr("Icon…", "Icône…");
        fr("All icon packs", "Tous les packs d'icônes");
        fr("Search icons", "Rechercher des icônes");
        fr("Left-hand use (mirrored)", "Utilisation à la main gauche (en miroir)");
        fr("Alphabet on the left, everything aligned to the right", "Alphabet à gauche, tout aligné à droite");
        fr("Alphabet", "Alphabet");
        fr("Alphabet: touch and slide to jump to apps", "Alphabet : touchez et faites glisser pour accéder aux applis");
        fr("Letter colour", "Couleur des lettres");
        fr("Same as the text", "Comme le texte");
        fr("The alphabet responds even when hidden. The edge stays free for the Back gesture.",
                "L'alphabet répond même masqué. Le bord reste libre pour le geste Retour.");
        fr("Quick actions", "Actions rapides");
        fr("Search “%s” in %s", "Rechercher « %s » dans %s");
        fr("Search “%s” on %s", "Rechercher « %s » sur %s");
        fr("New alarm", "Nouvelle alarme");
        fr("New timer", "Nouveau minuteur");
        fr("Alarms", "Alarmes");
        fr("New contact", "Nouveau contact");
        fr("New email", "Nouvel e-mail");
        fr("New message", "Nouveau message");
        fr("Phone keypad", "Clavier du téléphone");
        fr("Take a photo", "Prendre une photo");
        fr("Record a video", "Enregistrer une vidéo");

        // Pages and categories
        fr("Customise", "Personnaliser");
        fr("Calendar & productivity", "Calendrier et productivité");
        fr("Search & shortcuts", "Recherche et raccourcis");
        fr("Wellbeing", "Bien-être");
        fr("Privacy & permissions", "Confidentialité et autorisations");
        fr("Hidden apps", "Applis masquées");
        fr("Backup & restore", "Sauvegarde et restauration");
        fr("Language", "Langue");
        fr("About", "À propos");
        fr("My shortcuts", "Mes raccourcis");
        fr("Home screen preview", "Aperçu de l'écran d'accueil");
        fr("Preview: favourites", "Aperçu : favoris");
        fr("Preview: clock", "Aperçu : horloge");
        fr("Preview: media player", "Aperçu : lecteur multimédia");
        fr("Preview: next events", "Aperçu : prochains événements");
        fr("Placeholder: Next event", "Espace réservé : Prochain événement");
        fr("Placeholder: Media player", "Espace réservé : Lecteur multimédia");
        fr("Placeholder: Music apps", "Espace réservé : Applis musicales");

        // Settings home
        fr("Finish setting up", "Terminer la configuration");
        fr("Default home app", "Appli d'accueil par défaut");
        fr("Use Ganimede as default Home app", "Définir Ganimede comme appli d'accueil par défaut");
        fr("Notification access", "Accès aux notifications");
        fr("No data from Breezy Weather", "Aucune donnée de Breezy Weather");
        fr("updated at %s", "mis à jour à %s");
        fr("Next event", "Prochain événement");
        fr("Media player", "Lecteur multimédia");
        fr("Music apps", "Applis musicales");
        fr("All off", "Tout désactivé");
        fr("On", "Activé");
        fr("%s · %d shortcut", "%s · %d raccourci");
        fr("%s · %d shortcuts", "%s · %d raccourcis");
        fr("Quick Lock on", "Verrouillage rapide activé");
        fr("Quick Lock off", "Verrouillage rapide désactivé");
        fr("vibration on", "vibration activée");
        fr("vibration off", "vibration désactivée");
        fr("All allowed", "Tout autorisé");
        fr("Missing permission: %s", "Autorisation manquante : %s");
        fr("Missing permissions: %s", "Autorisations manquantes : %s");
        fr("Clock style, font, theme colour", "Style d'horloge, police, couleur du thème");
        fr("No hidden apps", "Aucune appli masquée");
        fr("%d hidden", "%d masquées");
        fr("Save or restore everything with a file", "Tout enregistrer ou restaurer avec un fichier");
        fr("Version %s", "Version %s");

        // Themes and look controls
        fr("Themes", "Thèmes");
        fr("Lavender wave", "Vague lavande");
        fr("Overlapping clock, round coloured icons", "Horloge superposée, icônes rondes colorées");
        fr("Night rain", "Pluie nocturne");
        fr("Weekday clock, white icons, no labels", "Horloge avec jour, icônes blanches, sans noms");
        fr("Sakura", "Sakura");
        fr("Simple clock, red dots, Ganimede button", "Horloge simple, pastilles rouges, bouton Ganimede");
        fr("Misty forest", "Forêt brumeuse");
        fr("Tall vertical clock, square icons", "Horloge verticale haute, icônes carrées");
        fr("Copy theme", "Copier le thème");
        fr("Paste theme", "Coller le thème");
        fr("Theme applied", "Thème appliqué");
        fr("Theme copied", "Thème copié");
        fr("Copy failed", "Échec de la copie");
        fr("No theme on the clipboard", "Aucun thème dans le presse-papiers");
        fr("Folders", "Dossiers");
        fr("Background colour", "Couleur d'arrière-plan");
        fr("Notification panel", "Volet des notifications");
        fr("Text size (%)", "Taille du texte (%)");
        fr("Automatic", "Automatique");
        fr("Background opacity (%)", "Opacité de l'arrière-plan (%)");
        fr("Columns", "Colonnes");
        fr("Opacity", "Opacité");
        fr("Labels", "Noms");
        fr("Auto", "Auto");
        fr("Overlap", "Superposé");
        fr("Basic", "Simple");
        fr("Day of week", "Jour de la semaine");
        fr("Vertical", "Vertical");
        fr("Horizontal", "Horizontal");
        fr("Words", "En lettres");
        fr("Flip", "À volets");
        fr("Analog", "Analogique");
        fr("No clock", "Aucune horloge");
        fr("24-hour clock", "Horloge 24 heures");
        fr("Default", "Par défaut");
        fr("Light", "Léger");
        fr("Thin", "Fin");
        fr("Medium", "Moyen");
        fr("Condensed", "Condensé");
        fr("Serif", "Serif");
        fr("Monospace", "Monospace");
        fr("Casual", "Informel");
        fr("Handwriting", "Manuscrit");
        fr("Small caps", "Petites capitales");
        fr("Electroharmonix", "Electroharmonix");
        fr("Bebas Neue", "Bebas Neue");
        fr("Blackout", "Blackout");
        fr("Big 3", "Big 3");
        fr("iOS 4", "iOS 4");
        fr("iOS 5", "iOS 5");
        fr("iOS 6", "iOS 6");
        fr("Colours", "Couleurs");
        fr("Text colour", "Couleur du texte");
        fr("Outline colour", "Couleur du contour");
        fr("Light (dark wallpapers)", "Clair (fonds d'écran sombres)");
        fr("Dark (light wallpapers)", "Sombre (fonds d'écran clairs)");
        fr("Theme colour", "Couleur du thème");
        fr("Lavender", "Lavande");
        fr("Sky", "Bleu ciel");
        fr("Mint", "Menthe");
        fr("Leaf", "Vert feuille");
        fr("Amber", "Ambre");
        fr("Coral", "Corail");
        fr("Red", "Rouge");
        fr("White", "Blanc");
        fr("Light grey", "Gris clair");
        fr("Black", "Noir");
        fr("AMOLED black", "Noir AMOLED");
        fr("Dark blue", "Bleu foncé");
        fr("Widget panel", "Panneau de widgets");
        fr("Swipe left on Home to open widgets", "Balayez vers la gauche sur l'écran d'accueil pour ouvrir les widgets");
        fr("Icon style", "Style des icônes");
        fr("Icon shape", "Forme des icônes");
        fr("Fill", "Remplissage");
        fr("Solid", "Plein");
        fr("Soft", "Doux");
        fr("Colour", "Couleur");
        fr("Line, Bold, Sharp, Duotone and Hollow only apply to Arcticons icons.",
                "Ligne, Gras, Angulaire, Bicolore et Contour ne s'appliquent qu'aux icônes Arcticons.");
        fr("Hide names of favourites", "Masquer les noms des favoris");
        fr("None (original icons)", "Aucun (icônes d'origine)");
        fr("Arcticons (built-in)", "Arcticons (intégré)");
        fr("Category icons", "Icônes par catégorie");
        fr("For apps with no icon in the pack", "Pour les applis sans icône dans le pack");
        fr("Change wallpaper", "Changer le fond d'écran");

        // Home screen
        fr("Show date", "Afficher la date");
        fr("Show weather", "Afficher la météo");
        fr("Show battery percentage", "Afficher le pourcentage de batterie");
        fr("Show alphabet", "Afficher l'alphabet");
        fr("Tap a letter to jump to apps", "Appuyez sur une lettre pour accéder aux applis");
        fr("The launcher's customisable button", "Le bouton personnalisable du lanceur");
        fr("Allow home screen rotation", "Autoriser la rotation de l'écran d'accueil");
        fr("Darken wallpaper behind the app list", "Assombrir le fond d'écran derrière la liste des applis");
        fr("Darken Home wallpaper", "Assombrir le fond d'écran de l'accueil");
        fr("Blur the wallpaper", "Flouter le fond d'écran");
        fr("Blur", "Flou");
        fr("Blur strength", "Intensité du flou");
        fr("Blur off: battery saver is on", "Flou désactivé : économiseur de batterie activé");
        fr("Blur off: disabled in Developer options", "Flou désactivé dans les Options pour les développeurs");
        fr("This phone doesn't support blur", "Ce téléphone ne prend pas en charge le flou");
        fr("Strong", "Fort");

        // Weather
        fr("No weather data received", "Aucune donnée météo reçue");
        fr("Turn on sharing in Breezy Weather (see below).", "Activez le partage dans Breezy Weather (voir ci-dessous).");
        fr("%s · updated at %s", "%s · mis à jour à %s");
        fr("How it works", "Comment ça marche");
        fr("Ganimede is offline. The weather is read from Breezy Weather, installed on this phone, at every update.",
                "Ganimede fonctionne hors ligne. La météo est lue depuis Breezy Weather, installée sur ce téléphone, à chaque mise à jour.");
        fr("To turn it on, in Breezy Weather open:\n1. Settings\n2. Widgets & notifications (or “Data sharing”)\n3. “Send Gadgetbridge data”\n4. Choose Ganimede\nNames may differ slightly in your version of Breezy.",
                "Pour l'activer, ouvrez dans Breezy Weather :\n1. Paramètres\n2. Widgets et notifications (ou « Partage de données »)\n3. « Envoyer les données Gadgetbridge »\n4. Choisissez Ganimede\nLes noms peuvent différer légèrement selon votre version de Breezy.");
        fr("Open Breezy Weather", "Ouvrir Breezy Weather");
        fr("Get Breezy Weather", "Télécharger Breezy Weather");
        fr("Standard version", "Version standard");
        fr("Recommended by Breezy · IzzyOnDroid", "Recommandée par Breezy · IzzyOnDroid");
        fr("FOSS version", "Version FOSS");
        fr("Free sources only · F-Droid", "Sources libres uniquement · F-Droid");
        fr("Options", "Options");
        fr("Show weather on the home screen", "Afficher la météo sur l'écran d'accueil");
        fr("Show °F instead of °C", "Afficher °F au lieu de °C");
        fr("Tapping the weather opens", "Un appui sur la météo ouvre");
        fr("Ganimede pop-up", "Pop-up de Ganimede");

        // Calendar & productivity
        fr("Calendar access", "Accès au calendrier");
        fr("Needed for the agenda and the next event", "Nécessaire pour l'agenda et le prochain événement");
        fr("Date opens Ganimede's agenda", "La date ouvre l'agenda de Ganimede");
        fr("Show the next event on the home screen", "Afficher le prochain événement sur l'écran d'accueil");
        fr("Choose calendars", "Choisir les calendriers");
        fr("All calendars shown", "Tous les calendriers affichés");
        fr("Calendars to show", "Calendriers à afficher");
        fr("No calendars on this phone", "Aucun calendrier sur ce téléphone");
        fr("Music", "Musique");
        fr("Media player on the home screen", "Lecteur multimédia sur l'écran d'accueil");
        fr("Needed for the media player", "Nécessaire pour le lecteur multimédia");
        fr("Needs notification access", "Nécessite l'accès aux notifications");
        fr("Show music apps when headphones or speakers connect",
                "Afficher les applis musicales à la connexion d'un casque ou d'enceintes");
        fr("Also with hearing aids", "Aussi avec des appareils auditifs");
        fr("Choose music apps", "Choisir les applis musicales");
        fr("App order", "Ordre des applis");
        fr("Show most-used apps under favourites", "Afficher les applis les plus utilisées sous les favoris");
        fr("Most-used apps first within each letter", "Dans chaque lettre, les applis les plus utilisées d'abord");
        fr("Long-press the home screen to create a folder. It can hold apps and widgets.",
                "Appuyez longuement sur l'écran d'accueil pour créer un dossier. Il peut contenir des applis et des widgets.");
        fr("None chosen", "Aucune choisie");
        fr("%d chosen", "%d choisies");

        // Search & shortcuts
        fr("Swipe up on Home to search", "Balayez vers le haut sur l'écran d'accueil pour rechercher");
        fr("Find contacts", "Trouver les contacts");
        fr("Needs contacts permission", "Nécessite l'autorisation Contacts");
        fr("Search app shortcuts", "Rechercher dans les raccourcis des applis");
        fr("Like “new message” or “navigate home” from your apps", "Comme « nouveau message » ou « itinéraire vers la maison » dans vos applis");
        fr("Search Android settings", "Rechercher dans les paramètres Android");
        fr("Find pages like Wi-Fi or Bluetooth by name", "Trouver des pages comme Wi-Fi ou Bluetooth par leur nom");
        fr("%d saved · web pages, numbers, places, app links", "%d enregistrés · pages web, numéros, lieux, liens d'applis");
        fr("Web search engine", "Moteur de recherche web");
        fr("Web searches open in your browser.", "Les recherches web s'ouvrent dans votre navigateur.");
        fr("They show up in search. They open a website, number, email, place or app link.",
                "Ils apparaissent dans la recherche. Ils ouvrent un site, un numéro, un e-mail, un lieu ou un lien d'appli.");
        fr("No shortcuts yet.", "Aucun raccourci pour l'instant.");
        fr("Add a shortcut", "Ajouter un raccourci");
        fr("Edit shortcut", "Modifier le raccourci");
        fr("Name, e.g. Home", "Nom, par exemple Maison");
        fr("Link", "Lien");
        fr("Examples:\nhttps://example.org — a web page\ntel:+390212345678 — call a number\nmailto:me@example.org — write an email\ngeo:0,0?q=Milano — a place on the map\nor any app link, like spotify:… or whatsapp://…\nhttps://it.wikipedia.org/w/index.php?search=%s — a search shortcut: %s becomes what you type in search",
                "Exemples :\nhttps://example.org — une page web\ntel:+390212345678 — appeler un numéro\nmailto:me@example.org — écrire un e-mail\ngeo:0,0?q=Milano — un lieu sur la carte\nou n'importe quel lien d'appli, comme spotify:… ou whatsapp://…\nhttps://it.wikipedia.org/w/index.php?search=%s — un raccourci de recherche : %s devient ce que vous saisissez dans la recherche");
        fr("Delete", "Supprimer");
        fr("Name missing", "Nom manquant");
        fr("Invalid link", "Lien non valide");

        // Gestures
        fr("Double-tap Home or the alphabet to turn the screen off",
                "Appuyez deux fois sur l'écran d'accueil ou l'alphabet pour éteindre l'écran");
        fr("Accessibility for Quick Lock", "Accessibilité pour le verrouillage rapide");
        fr("Only for system actions: lock, screenshot, recent apps, power menu, notifications and quick settings. It doesn't read the screen.",
                "Uniquement pour les actions système : verrouillage, capture d'écran, applis récentes, menu d'alimentation, notifications et réglages rapides. Ne lit pas l'écran.");
        fr("Vibrate on touch", "Vibrer au toucher");

        // Notifications, Wellbeing
        fr("Needed for the summary and the notification dots", "Nécessaire pour le résumé et les pastilles de notification");
        fr("Non-urgent notifications arrive together, about every 6 hours",
                "Les notifications non urgentes arrivent ensemble, environ toutes les 6 heures");
        fr("Notification preview under favourites", "Aperçu des notifications sous les favoris");
        fr("Or swipe right on an icon to see the app's notifications",
                "Ou balayez vers la droite sur une icône pour voir les notifications de l'appli");
        fr("Swipe down on the right for quick settings", "Balayez vers le bas à droite pour les réglages rapides");
        fr("For phones with a split shade", "Pour les téléphones à volet divisé");
        fr("Calls, alarms and reminders always arrive immediately. %d notifications grouped so far.",
                "Les appels, alarmes et rappels arrivent toujours immédiatement. %d notifications regroupées jusqu'ici.");
        fr("Next summary around %s.", "Prochain résumé vers %s.");
        fr("Real-time notifications", "Notifications en temps réel");
        fr("Also group silent notifications", "Regrouper aussi les notifications silencieuses");
        fr("Apps in the summary", "Applis dans le résumé");
        fr("Break after", "Pause après");
        fr("%d min", "%d min");
        fr("1 hour", "1 heure");
        fr("Apps for break reminders", "Applis pour les rappels de pause");
        fr("Notifications permission", "Autorisation des notifications");
        fr("%s · break reminders", "%s · rappels de pause");
        fr("Not allowed", "Non autorisé");
        fr("Needed to show break reminders", "Nécessaire pour afficher les rappels de pause");
        fr("Voice notes", "Notes vocales");

        // Badge look (issue 161)
        fr("Badge appearance", "Apparence du badge");
        fr("Shape and colours", "Forme et couleurs");
        fr("Preview", "Aperçu");
        fr("Shape", "Forme");
        fr("Round", "Ronde");
        fr("Square", "Carrée");
        fr("Dot colour", "Couleur de la pastille");
        fr("Colour by number of notifications", "Couleur selon le nombre de notifications");
        fr("Uses the bubble colour", "Utilise la couleur de la bulle");
        fr("Add band", "Ajouter une tranche");
        fr("Edit band", "Modifier la tranche");
        fr("Delete band", "Supprimer la tranche");
        fr("Notification range", "Plage de notifications");
        fr("From", "De");
        fr("To", "À");
        fr("Follows the previous band (%s)", "Suit la tranche précédente (%s)");
        fr("The next band starts from %d", "La tranche suivante commence à %d");
        fr("End of band", "Fin de la tranche");
        fr("Band %s", "Tranche %s");
        fr("All bands", "Toutes les tranches");
        fr("The previous band extends to %d", "La tranche précédente s'étend jusqu'à %d");
        fr("The previous band becomes “and more”", "La tranche précédente devient « et plus »");
        fr("The only band is kept", "La seule tranche est conservée");
        fr("Band colour", "Couleur de la tranche");
        fr("Green", "Vert");
        fr("Yellow", "Jaune");
        fr("Orange", "Orange");
        fr("Light red", "Rouge clair");

        // Privacy & permissions
        fr("Permissions", "Autorisations");
        fr("Dots, previews, media player and summary", "Pastilles, aperçus, lecteur multimédia et résumé");
        fr("Agenda and next event", "Agenda et prochain événement");
        fr("Find contacts in search", "Trouver les contacts dans la recherche");
        fr("Accessibility (Quick Lock and button actions)", "Accessibilité (verrouillage rapide et actions du bouton)");
        fr("Turns the screen off with a double-tap", "Éteint l'écran avec un double appui");
        fr("Ganimede is a system app", "Ganimede est une appli système");
        fr("Ganimede is an offline launcher. No accounts, ads or analytics. The weather comes from Breezy Weather, and backups stay in your local storage.",
                "Ganimede est un lanceur hors ligne. Pas de compte, pas de publicité, pas de suivi. La météo vient de Breezy Weather et les sauvegardes restent dans votre stockage local.");
        fr("Voice messages played from Ganimede's notifications aren't marked as listened in the original chat.",
                "Les messages vocaux lus depuis les notifications de Ganimede ne sont pas marqués comme écoutés dans la discussion d'origine.");
        fr("Ganimede's app info", "Infos sur l'appli de Ganimede");
        fr("Allowed", "Autorisé");
        fr("Allow", "Autoriser");
        fr("Allow it in App info → Permissions", "Autorisez-la dans Infos sur l'appli → Autorisations");
        fr("Turn on \"Ganimede\" on the next screen.", "Activez « Ganimede » sur l'écran suivant.");
        fr("Turn on \"%s\" in Accessibility.",
                "Activez « %s » dans Accessibilité.");
        fr("1. Open and turn it on.\n2. If Android blocks it, press OK.\n3. App info → ⋮ (top right) → \"Allow restricted settings\".\n4. Come back and turn it on again.\nAndroid asks this for every app installed from a file instead of a store.",
                "1. Ouvrez-la et activez-la.\n2. Si Android la bloque, appuyez sur OK.\n3. Infos sur l'appli → ⋮ (en haut à droite) → « Autoriser les paramètres restreints ».\n4. Revenez ici et activez-la de nouveau.\nAndroid le demande pour toute appli installée depuis un fichier plutôt que depuis une boutique.");

        // Hidden apps
        fr("No hidden apps. Long-press an app and choose Hide. Search still finds hidden apps.",
                "Aucune appli masquée. Appuyez longuement sur une appli et choisissez Masquer. La recherche la trouve quand même.");

        // Backup & restore
        fr("Saves favourites, folders, names, hidden apps and settings to a file. Widgets and pinned shortcuts must be added again by hand.",
                "Enregistre les favoris, dossiers, noms, applis masquées et paramètres dans un fichier. Les widgets et raccourcis épinglés doivent être rajoutés à la main.");
        fr("Create backup", "Créer une sauvegarde");
        fr("Restore a backup", "Restaurer une sauvegarde");
        fr("Replaces your current setup", "Remplace votre configuration actuelle");
        fr("No file picker on this phone", "Aucun sélecteur de fichiers sur ce téléphone");
        fr("Wait: another operation is in progress", "Patientez : une autre opération est en cours");
        fr("Backup created", "Sauvegarde créée");
        fr("Could not write the backup", "Impossible d'écrire la sauvegarde");
        fr("Restore backup?", "Restaurer la sauvegarde ?");
        fr("This replaces your current setup and can't be undone.",
                "Cela remplace votre configuration actuelle et ne peut pas être annulé.");
        fr("Restore", "Restaurer");
        fr("Backup restored", "Sauvegarde restaurée");
        fr("That file isn't a Ganimede backup", "Ce fichier n'est pas une sauvegarde Ganimede");

        // Language and about
        fr("Phone language", "Langue du téléphone");
        fr("Version %s · GPL-3.0 licence", "Version %s · licence GPL-3.0");
        fr("A free launcher, without Google, ads or internet.", "Un lanceur libre, sans Google, sans publicité, sans internet.");
        fr("Weather: Breezy Weather.", "Météo : Breezy Weather.");
        fr("Built-in icons: Arcticons by Donnnno and contributors (github.com/Arcticons-Team/Arcticons), CC BY-SA 4.0 (https://creativecommons.org/licenses/by-sa/4.0/), converted and algorithmically restyled.",
                "Icônes intégrées : Arcticons par Donnnno et contributeurs (github.com/Arcticons-Team/Arcticons), CC BY-SA 4.0 (https://creativecommons.org/licenses/by-sa/4.0/), converties et restylisées par algorithme.");
        fr("Built-in fonts: Roboto, Roboto Mono, Carrois Gothic SC, Bebas Neue, Blackout, Outward Block, Tulpen One and Saira ExtraCondensed ExtraBold, SIL Open Font License 1.1 (https://openfontlicense.org); Electroharmonix by Ray Larabie, CC0 1.0 (https://creativecommons.org/publicdomain/zero/1.0/).",
                "Polices intégrées : Roboto, Roboto Mono, Carrois Gothic SC, Bebas Neue, Blackout, Outward Block, Tulpen One et Saira ExtraCondensed ExtraBold, SIL Open Font License 1.1 (https://openfontlicense.org) ; Electroharmonix par Ray Larabie, CC0 1.0 (https://creativecommons.org/publicdomain/zero/1.0/).");

        // Home screen: per-mode positions, edges and sizes
        fr("Date and weather", "Date et météo");
        fr("Next events", "Prochains événements");
        fr("Background", "Arrière-plan");
        fr("Widgets", "Widgets");
        fr("Move left", "Déplacer vers la gauche");
        fr("Move right", "Déplacer vers la droite");

        // Home screen: the bricks
        fr("Your Home", "Votre écran d'accueil");
        fr("What it shows", "Ce qui s'affiche");
        fr("Behaviour", "Comportement");
        fr("This phone", "Ce téléphone");
        fr("Undo", "Annuler");
        fr("Decrease", "Diminuer");
        fr("Increase", "Augmenter");
        fr("Whole screen", "Tout l'écran");
        fr("Screen", "Écran");
        fr("Align", "Aligner");
        fr("Left", "Gauche");
        fr("Centre", "Centre");
        fr("Right", "Droite");
        fr("Space between apps", "Espacement des applis");
        fr("Drag an item: it snaps to the others. Tap the clock and pull the green dot to resize it.",
                "Faites glisser un élément : il s'aimante aux autres. Appuyez sur l'horloge et tirez la pastille verte pour la redimensionner.");
        fr("Restore position", "Rétablir la position");
        fr("or pull the dot", "ou tirez la pastille");
        fr("Icon · Gestures", "Icône · Gestes");
        fr("Drag the button or use the arrows.", "Faites glisser le bouton ou utilisez les flèches.");
        fr("Height of the column (%)", "Hauteur de la colonne (%)");
        fr("Hand · Status bar · Wallpaper", "Main · Barre d'état · Fond d'écran");
        fr("Style · Align · 24-hour clock", "Style · Alignement · Horloge 24 h");
        fr("Date · Weather · Battery", "Date · Météo · Batterie");
        fr("Player · Music apps", "Lecteur · Applis musicales");
        fr("Calendar · Background", "Calendrier · Arrière-plan");
        fr("Space · Names · Column", "Espacement · Noms · Colonne");
        fr("Show · Letter colour", "Afficher · Couleur des lettres");
        fr("Background · Columns · Rows", "Arrière-plan · Colonnes · Lignes");
        fr("Font · Colours · Icons", "Police · Couleurs · Icônes");
        fr("Screen options", "Options de l'écran");
        fr("Clock options", "Options de l'horloge");
        fr("Date and weather options", "Options de date et météo");
        fr("Media player options", "Options du lecteur multimédia");
        fr("Next events options", "Options des prochains événements");
        fr("Apps options", "Options des applis");
        fr("Alphabet options", "Options de l'alphabet");
        fr("Folder options", "Options des dossiers");
        fr("Theme options", "Options des thèmes");
        fr("Ganimede button options", "Options du bouton Ganimede");
        fr("Back 10 seconds", "Reculer de 10 secondes");
        fr("Forward 10 seconds", "Avancer de 10 secondes");
        fr("No more room here, use another folder", "Plus de place ici, utilisez un autre dossier");
        fr("Size", "Taille");
        fr("Smaller", "Plus petit");
        fr("Bigger", "Plus grand");
        fr("Reset", "Réinitialiser");
        fr("Undone.", "Annulé.");
        fr("at the centre", "au centre");
        fr("snapped to", "aimanté à");
        fr("Taken by «%s»: release it and it goes to the nearest free spot.",
                "Occupé par « %s » : relâchez et il ira à l'emplacement libre le plus proche.");
        fr("Done", "Terminé");
        fr("Screen edge", "Bord de l'écran");
        fr("Blocked: it would touch «%s». Nothing overlaps.", "Bloqué : il toucherait « %s ». Rien ne se chevauche.");
    }

    private Fr() {}
}
