package org.ganimede.launcher;

import java.util.HashMap;
import java.util.Map;

/**
 * Spanish for every text of the app, looked up by its English text (see T.t). The home screen's and the settings' texts,
 * in the order of T and ItSettings.
 */
final class Es {
    static final Map<String, String> ES = new HashMap<>();

    private static void es(String en, String es) {
        ES.put(en, es);
    }

    static {
        // Home screen, list and search
        es("Home screen", "Pantalla de inicio");
        es("All apps", "Todas las aplicaciones");
        es("Search apps, contacts, shortcuts…", "Buscar aplicaciones, contactos, accesos directos…");
        es("Launcher settings", "Ajustes del launcher");
        es("Long-press an app in the list to add it here.", "Mantén pulsada una aplicación de la lista para añadirla aquí.");
        es("Hidden", "Ocultas");
        es("Recently installed apps", "Aplicaciones instaladas recientemente");
        es("Contacts", "Contactos");
        es("Show all (%d)", "Mostrar todos (%d)");
        es("Shortcuts", "Accesos directos");
        es("Settings pages", "Páginas de ajustes");
        es("Web", "Web");
        es("Search %s for “%s”", "Buscar «%2$s» con %1$s");
        es("No browser found", "No se ha encontrado ningún navegador");
        es("Open agenda", "Abrir agenda");
        es("Open calendar", "Abrir calendario");
        es("No app can open this", "Ninguna aplicación puede abrirlo");
        es("Could not open %s", "No se pudo abrir %s");
        es("set weather", "ajustar clima");
        es("weather", "clima");

        // App menu
        es("Add to favourites", "Añadir a favoritos");
        es("Remove from favourites", "Quitar de favoritos");
        es("Move up", "Subir");
        es("Move down", "Bajar");
        es("Pin a shortcut to favourites…", "Fijar un acceso directo en favoritos…");
        es("Add to pop-up folder…", "Añadir a una carpeta emergente…");
        es("Rename", "Cambiar nombre");
        es("Hide", "Ocultar");
        es("Unhide", "Mostrar de nuevo");
        es("Music app (show with headphones)", "Aplicación de música (mostrar con auriculares)");
        es("Break reminder", "Recordatorio de descanso");
        es("Notification summary", "Resumen de notificaciones");
        es("App info", "Información de la aplicación");
        es("Uninstall", "Desinstalar");
        es("Ganimede settings", "Ajustes de Ganimede");
        es("Pin shortcut", "Fijar acceso directo");
        es("This shortcut can't be opened", "Este acceso directo no se puede abrir");
        es("This shortcut is no longer available", "Este acceso directo ya no está disponible");
        es("Remove", "Quitar");
        es("Cancel", "Cancelar");
        es("Save", "Guardar");
        es("Close", "Cerrar");
        es("Original name", "Nombre original");
        es("%s is back in the list.", "%s vuelve a estar en la lista.");
        es("%s hidden. Search still finds it.", "Se ha ocultado %s. Seguirá apareciendo en la búsqueda.");

        // Home menu, pop-ups, widgets
        es("Widget", "Widget");
        es("Add widget", "Añadir widget");
        es("Remove widget", "Quitar widget");
        es("Edit widget", "Editar widget");
        es("Remove this widget from the panel?", "¿Quitar este widget del panel?");
        es("Remove this widget from the pop-up?", "¿Quitar este widget de la ventana emergente?");
        es("Resize", "Cambiar tamaño");
        es("Move to…", "Mover a…");
        es("Moved to %s", "Movido a %s");
        es("Moved to the widget panel", "Movido al panel de widgets");
        es("The widget panel is off. Turn it on now?", "El panel de widgets está desactivado. ¿Activarlo ahora?");
        es("Taller", "Más alto");
        es("Shorter", "Más bajo");
        es("Move to the next page", "Mover a la página siguiente");
        es("Move to the previous page", "Mover a la página anterior");
        es("Page %d of %d", "Página %d de %d");
        es("Create pop-up folder", "Crear carpeta emergente");
        es("Notifications", "Notificaciones");
        es("Wallpaper", "Fondo de pantalla");
        es("Settings", "Ajustes");
        es("Folder name", "Nombre de la carpeta");
        es("Folder", "Carpeta");
        es("+ New folder", "+ Nueva carpeta");
        es("Choose apps", "Elegir aplicaciones");
        es("Customise folder", "Personalizar carpeta");
        es("Use the defaults", "Usar los valores predeterminados");
        es("Rows", "Filas");
        es("None", "Ninguno");
        es("Delete folder", "Eliminar carpeta");
        es("Apps in this pop-up", "Aplicaciones de esta ventana emergente");
        es("This pop-up is empty. Add apps or a widget below.",
                "Esta ventana emergente está vacía. Añade aplicaciones o un widget más abajo.");
        es("✎ Edit pop-up", "✎ Editar ventana emergente");
        es("Position %1$d of %2$d", "Posición %1$d de %2$d");

        // Notifications pop-up
        es("No notifications", "Sin notificaciones");
        es("%s, 1 notification", "%s, 1 notificación");
        es("%s, %d notifications", "%s, %d notificaciones");
        es("Notifications disconnected: turn notification access off and on again for Ganimede",
                "Notificaciones desconectadas: desactiva y vuelve a activar el acceso a notificaciones de Ganimede");
        es("Allow notification access in settings first", "Primero permite el acceso a notificaciones en los ajustes");
        es("Clear all", "Borrar todo");
        es("You", "Tú");
        es("Open in %s", "Abrir en %s");
        es("Dismiss", "Descartar");
        es("now", "ahora");
        es("%d h", "%d h");

        // Calendar and weather
        es("Your agenda", "Tu agenda");
        es("No events in the next two weeks.", "No hay eventos en las próximas dos semanas.");
        es("New event", "Nuevo evento");
        es("Calendar", "Calendario");
        es("Today", "Hoy");
        es("Tomorrow", "Mañana");
        es("Now", "Ahora");
        es("All day", "Todo el día");
        es("updated %s · %s", "actualizado %s · %s");
        es("Feels like %s", "Sensación térmica %s");
        es("rain at %s", "lluvia a las %s");
        es("from %s to %s", "de %s a %s");
        es("now %s", "ahora %s");
        es("rain %d%%", "lluvia %d%%");
        es("Next hours", "Próximas horas");
        es("This hour", "Esta hora");
        es("Days", "Días");
        es("Humidity", "Humedad");
        es("Wind", "Viento");
        es("UV", "UV");
        es("Sunrise · Sunset", "Amanecer · Atardecer");

        // UV levels on the WHO scale (Wx.uvTxt), shown lowercase after the index
        es("Low", "Bajo");
        es("Moderate", "Moderado");
        es("High", "Alto");
        es("Very high", "Muy alto");
        es("Extreme", "Extremo");
        es("Breezy Weather", "Breezy Weather");
        es("Weather", "Clima");
        es("Clear", "Despejado");
        es("Mostly clear", "Poco nublado");
        es("Partly cloudy", "Parcialmente nublado");
        es("Cloudy", "Nublado");
        es("Fog", "Niebla");
        es("Drizzle", "Llovizna");
        es("Rain", "Lluvia");
        es("Snow", "Nieve");
        es("Thunderstorm", "Tormenta");

        // Quick lock and break reminders
        es("Quick Lock", "Bloqueo rápido");
        es("Time for a break?", "¿Es hora de descansar?");
        es("You've been on %s for %d minutes.", "Estás en %s desde hace %d minutos.");
        es("Break reminders", "Recordatorios de descanso");
        es("Break reminders need the notification permission", "Los recordatorios de descanso necesitan el permiso de notificaciones");

        // Settings pages found by search
        es("Android settings", "Ajustes de Android");
        es("Mobile data", "Datos móviles");
        es("Airplane mode", "Modo avión");
        es("Hotspot and tethering", "Punto de acceso y conexión compartida");
        es("Display and brightness", "Pantalla y brillo");
        es("Sound and vibration", "Sonido y vibración");
        es("Do Not Disturb", "No molestar");
        es("Battery", "Batería");
        es("Storage", "Almacenamiento");
        es("Apps", "Aplicaciones");
        es("Default apps", "Aplicaciones predeterminadas");
        es("App notifications", "Notificaciones de aplicaciones");
        es("Location", "Ubicación");
        es("Security", "Seguridad");
        es("Privacy", "Privacidad");
        es("Accessibility", "Accesibilidad");
        es("Language and keyboard", "Idioma y teclado");
        es("Date and time", "Fecha y hora");
        es("Accounts", "Cuentas");
        es("Developer options", "Opciones para desarrolladores");
        es("About phone", "Información del teléfono");
        es("Wallpaper and style", "Fondo de pantalla y estilo");
        es("Cast", "Transmitir");
        es("Night Light", "Luz nocturna");
        es("Data usage", "Uso de datos");

        // Menus, folders, pinned shortcuts and web apps
        es("More", "Más");
        es("Create", "Crear");
        es("Add apps to this folder now?", "¿Añadir aplicaciones a esta carpeta ahora?");
        es("Yes, choose apps", "Sí, elegir aplicaciones");
        es("Later", "Más tarde");
        es("Added to %s", "Añadida a %s");
        es("Remove from this folder", "Quitar de esta carpeta");
        es("Add “%s”", "Añadir «%s»");
        es("Added", "Añadido");
        es("Add", "Añadir");
        es("Couldn't add widget", "No se pudo añadir el widget");

        // Ganimede button
        es("Ganimede button", "Botón Ganimede");
        es("Button icon", "Icono del botón");
        es("Default icon", "Por defecto");
        es("Grey", "Gris");
        es("Grey on black", "Gris en negro");
        es("Colours on black", "Colores en negro");
        es("Choose image", "Elegir imagen");
        es("That image could not be used", "No se pudo usar esa imagen");
        es("Tap", "Toque");
        es("Double tap", "Doble toque");
        es("Triple tap", "Triple toque");
        es("Long press", "Pulsación larga");
        es("Nothing", "Nada");
        es("Open the button's pop-up", "Abrir la ventana emergente del botón");
        es("Search", "Buscar");
        es("Notifications (Ganimede)", "Notificaciones (Ganimede)");
        es("Notification shade", "Panel de notificaciones");
        es("Quick settings", "Ajustes rápidos");
        es("Switch light / dark mode", "Cambiar entre modo claro y oscuro");
        es("Screenshot", "Captura de pantalla");
        es("Camera", "Cámara");
        es("Video camera", "Videocámara");
        es("Flashlight on / off", "Linterna encendida / apagada");
        es("Play / pause music", "Reproducir / pausar la música");
        es("Lock the screen", "Bloquear la pantalla");
        es("Recent apps", "Aplicaciones recientes");
        es("Power menu", "Menú de encendido");
        es("Agenda", "Agenda");
        es("Weather forecast", "Previsión del clima");
        es("Wi-Fi panel", "Panel de Wi-Fi");
        es("Volume panel", "Panel de volumen");
        es("Open %s", "Abrir %s");
        es("An app that is no longer installed", "Una aplicación que ya no está instalada");
        es("This phone has no flashlight", "Este teléfono no tiene linterna");
        es("Off", "Desactivado");
        es("Show the Ganimede button", "Mostrar el botón Ganimede");
        es("A customisable button", "Un botón personalizable");
        es("Gestures", "Gestos");
        es("With double or triple tap on, a single tap responds with a slight delay.",
                "Con el doble o el triple toque activados, el toque simple responde con un ligero retraso.");
        es("Screenshot, lock, recent apps, power menu and quick settings need Quick Lock (Settings → Gestures).",
                "Captura de pantalla, bloqueo, aplicaciones recientes, menú de encendido y ajustes rápidos requieren el bloqueo rápido (Ajustes → Gestos).");
        es("Open an app…", "Abrir una aplicación…");
        es("An app's shortcut…", "Un acceso directo de una aplicación…");
        es("One of my shortcuts…", "Uno de mis accesos directos…");
        es("This app has no shortcuts", "Esta aplicación no tiene accesos directos");
        es("To use app shortcuts, set Ganimede as your default Home app",
                "Para usar los accesos directos de las aplicaciones, establece Ganimede como tu aplicación de inicio predeterminada");
        es("No shortcuts. Add them in Search & shortcuts → My shortcuts",
                "No hay accesos directos. Añádelos en Búsqueda y accesos directos → Mis accesos directos");

        // Layout and alphabet
        es("Ganimede is now your Home screen", "Ganimede ya es tu pantalla de inicio");

        // Setup wizard
        es("Back", "Atrás");
        es("Next", "Siguiente");
        es("Previous", "Anterior");
        es("Next player", "Reproductor siguiente");
        es("Previous player", "Reproductor anterior");
        es("Play", "Reproducir");
        es("(No title)", "(Sin título)");
        es("Needs Android 9 or newer", "Requiere Android 9 o posterior");
        es("Start", "Empezar");
        es("Welcome", "Te damos la bienvenida");
        es("Make it your home", "Haz que sea tu pantalla de inicio");
        es("Make it yours", "Hazlo tuyo");
        es("Your favourite apps", "Tus aplicaciones favoritas");
        es("Icons", "Iconos");
        es("Font", "Fuente");
        es("Clock", "Reloj");
        es("The Ganimede button", "El botón Ganimede");
        es("All set", "Todo listo");
        es("Welcome to Ganimede", "Te damos la bienvenida a Ganimede");
        es("Choose your language.", "Elige tu idioma.");
        es("Set Ganimede as your Home app.", "Establece Ganimede como tu aplicación de inicio.");
        es("Ganimede opens when you press Home", "Ganimede se abre al pulsar Inicio");
        es("You can do it later in Settings.", "Puedes hacerlo más tarde en Ajustes.");
        es("Choose your apps, icons, font, clock and button now, or start with the default settings.",
                "Elige ahora tus aplicaciones, iconos, fuente, reloj y botón, o empieza con los ajustes predeterminados.");
        es("Customise now", "Personalizar ahora");
        es("5 steps", "5 pasos");
        es("Use default settings", "Usar los ajustes predeterminados");
        es("Tick the apps you use most: they go on Home.", "Marca las aplicaciones que más usas: irán a la pantalla de inicio.");
        es("Icon pack", "Paquete de iconos");
        es("Overwrite your customised icons with the new icon pack?",
                "¿Sobrescribir los iconos personalizados con el nuevo paquete de iconos?");
        es("Yes", "Sí");
        es("No", "No");
        es("Make a backup", "Hacer una copia de seguridad");
        es("A button that does what you choose with a tap, double or triple tap and long-press: open an app, take a screenshot, turn on the flashlight and more. Drag it wherever you like.",
                "Un botón que hace lo que elijas con un toque, un doble o triple toque y una pulsación larga: abrir una aplicación, hacer una captura de pantalla, encender la linterna y más. Arrástralo adonde quieras.");
        es("Use the Ganimede button", "Usar el botón Ganimede");
        es("You can turn it on later in Settings → Ganimede button.", "Podrás activarlo más tarde en Ajustes → Botón Ganimede.");
        es("Swipe up to search apps, contacts and shortcuts. Long-press Home for folders and settings. Long-press an app for its options.",
                "Desliza hacia arriba para buscar aplicaciones, contactos y accesos directos. Mantén pulsada la pantalla de inicio para ver carpetas y ajustes. Mantén pulsada una aplicación para ver sus opciones.");
        es("Long-press Home → Ganimede settings", "Mantén pulsada la pantalla de inicio → Ajustes de Ganimede");
        es("Repeat the initial setup", "Repetir la configuración inicial");

        // Layout
        es("Icon size", "Tamaño de los iconos");
        es("Default size", "Tamaño predeterminado");
        es("Reset to default size?", "¿Volver al tamaño predeterminado?");
        es("Arrange pages", "Ordenar páginas");
        es("App name size (%)", "Tamaño de los nombres de aplicaciones (%)");
        es("Original", "Original");
        es("Squircle", "Squircle");
        es("Circle", "Círculo");
        es("Rounded square", "Cuadrado redondeado");
        es("Teardrop", "Gota");
        es("No shape", "Sin forma");
        es("Line", "Línea");
        es("Bold", "Negrita");
        es("Sharp", "Angular");
        es("Duotone", "Duotono");
        es("Hollow", "Hueco");
        es("Dots", "Puntos");
        es("Add to home screen", "Añadir a la pantalla de inicio");
        es("Clock, tap for alarms", "Reloj, toca para ver las alarmas");
        es("Tap to open", "Toca para abrir");
        es("Open link", "Abrir enlace");
        es("Voice message", "Mensaje de voz");
        es("Play voice message", "Reproducir mensaje de voz");
        es("Pause", "Pausa");
        es("Loading…", "Cargando…");
        es("Can't play this voice message", "No se puede reproducir este mensaje de voz");
        es("Open", "Abrir");
        es("Call %s", "Llamar a %s");
        es("Message %s", "Mensaje a %s");
        es("Email %s", "Correo a %s");
        es("Choose favourites", "Elegir favoritos");
        es("App icon…", "Icono de la aplicación…");
        es("Original icon", "Icono original");
        es("Icon for %s", "Icono de %s");
        es("Icon…", "Icono…");
        es("All icon packs", "Todos los paquetes de iconos");
        es("Search icons", "Buscar iconos");
        es("Left-hand use (mirrored)", "Uso con la mano izquierda (en espejo)");
        es("Alphabet on the left, everything aligned to the right", "Alfabeto a la izquierda, todo alineado a la derecha");
        es("Alphabet", "Alfabeto");
        es("Alphabet: touch and slide to jump to apps", "Alfabeto: toca y desliza para ir a las aplicaciones");
        es("Letter colour", "Color de las letras");
        es("Same as the text", "Igual que el texto");
        es("The alphabet responds even when hidden. The edge stays free for the Back gesture.",
                "El alfabeto responde aunque esté oculto. El borde queda libre para el gesto Atrás.");
        es("Quick actions", "Acciones rápidas");
        es("Search “%s” in %s", "Buscar «%s» en %s");
        es("Search “%s” on %s", "Buscar «%s» en %s");
        es("New alarm", "Nueva alarma");
        es("New timer", "Nuevo temporizador");
        es("Alarms", "Alarmas");
        es("New contact", "Nuevo contacto");
        es("New email", "Nuevo correo");
        es("New message", "Nuevo mensaje");
        es("Phone keypad", "Teclado del teléfono");
        es("Take a photo", "Hacer una foto");
        es("Record a video", "Grabar un vídeo");

        // Pages and categories
        es("Customise", "Personalizar");
        es("Calendar & productivity", "Calendario y productividad");
        es("Search & shortcuts", "Búsqueda y accesos directos");
        es("Wellbeing", "Bienestar digital");
        es("Privacy & permissions", "Privacidad y permisos");
        es("Hidden apps", "Aplicaciones ocultas");
        es("Backup & restore", "Copia de seguridad y restauración");
        es("Language", "Idioma");
        es("About", "Acerca de");
        es("My shortcuts", "Mis accesos directos");
        es("Home screen preview", "Vista previa de la pantalla de inicio");
        es("Preview: favourites", "Vista previa: favoritos");
        es("Preview: clock", "Vista previa: reloj");
        es("Preview: media player", "Vista previa: reproductor multimedia");
        es("Preview: next events", "Vista previa: próximos eventos");
        es("Placeholder: Next event", "Marcador: Próximo evento");
        es("Placeholder: Media player", "Marcador: Reproductor multimedia");
        es("Placeholder: Music apps", "Marcador: Aplicaciones de música");

        // Settings home
        es("Finish setting up", "Completa la configuración");
        es("Default home app", "Aplicación de inicio predeterminada");
        es("Use Ganimede as default Home app", "Usar Ganimede como aplicación de inicio predeterminada");
        es("Notification access", "Acceso a notificaciones");
        es("No data from Breezy Weather", "Sin datos de Breezy Weather");
        es("updated at %s", "actualizado a las %s");
        es("Next event", "Próximo evento");
        es("Media player", "Reproductor multimedia");
        es("Music apps", "Aplicaciones de música");
        es("All off", "Todo desactivado");
        es("On", "Activado");
        es("%s · %d shortcut", "%s · %d acceso directo");
        es("%s · %d shortcuts", "%s · %d accesos directos");
        es("Quick Lock on", "Bloqueo rápido activado");
        es("Quick Lock off", "Bloqueo rápido desactivado");
        es("vibration on", "vibración activada");
        es("vibration off", "vibración desactivada");
        es("All allowed", "Todo permitido");
        es("Missing permission: %s", "Falta el permiso: %s");
        es("Missing permissions: %s", "Faltan los permisos: %s");
        es("Clock style, font, theme colour", "Estilo del reloj, fuente, color del tema");
        es("No hidden apps", "Ninguna aplicación oculta");
        es("%d hidden", "%d ocultas");
        es("Save or restore everything with a file", "Guarda o restaura todo con un archivo");
        es("Version %s", "Versión %s");

        // Themes and look controls
        es("Themes", "Temas");
        es("Lavender wave", "Ola lavanda");
        es("Overlapping clock, round coloured icons", "Reloj superpuesto, iconos redondos de colores");
        es("Night rain", "Lluvia nocturna");
        es("Weekday clock, white icons, no labels", "Reloj con día, iconos blancos, sin nombres");
        es("Sakura", "Sakura");
        es("Simple clock, red dots, Ganimede button", "Reloj sencillo, puntos rojos, botón Ganimede");
        es("Misty forest", "Bosque brumoso");
        es("Tall vertical clock, square icons", "Reloj alto y vertical, iconos cuadrados");
        es("Copy theme", "Copiar tema");
        es("Paste theme", "Pegar tema");
        es("Theme applied", "Tema aplicado");
        es("Theme copied", "Tema copiado");
        es("Copy failed", "No se pudo copiar");
        es("No theme on the clipboard", "No hay ningún tema en el portapapeles");
        es("Folders", "Carpetas");
        es("Background colour", "Color de fondo");
        es("Notification panel", "Panel de notificaciones");
        es("Text size (%)", "Tamaño del texto (%)");
        es("Automatic", "Automático");
        es("Background opacity (%)", "Opacidad del fondo (%)");
        es("Columns", "Columnas");
        es("Opacity", "Opacidad");
        es("Labels", "Etiquetas");
        es("Auto", "Auto");
        es("Overlap", "Superpuesto");
        es("Basic", "Básico");
        es("Day of week", "Día de la semana");
        es("Vertical", "Vertical");
        es("Horizontal", "Horizontal");
        es("Words", "Con palabras");
        es("Flip", "Flip");
        es("Analog", "Analógico");
        es("No clock", "Sin reloj");
        es("24-hour clock", "Reloj de 24 horas");
        es("Default", "Predeterminada");
        es("Light", "Ligera");
        es("Thin", "Fina");
        es("Medium", "Media");
        es("Condensed", "Condensada");
        es("Serif", "Serif");
        es("Monospace", "Monoespacio");
        es("Casual", "Informal");
        es("Handwriting", "Manuscrita");
        es("Small caps", "Versalitas");
        es("Electroharmonix", "Electroharmonix");
        es("Bebas Neue", "Bebas Neue");
        es("Blackout", "Blackout");
        es("Big 3", "Big 3");
        es("iOS 4", "iOS 4");
        es("iOS 5", "iOS 5");
        es("iOS 6", "iOS 6");
        es("Colours", "Colores");
        es("Text colour", "Color del texto");
        es("Outline colour", "Color del contorno");
        es("Light (dark wallpapers)", "Claro (fondos oscuros)");
        es("Dark (light wallpapers)", "Oscuro (fondos claros)");
        es("Theme colour", "Color del tema");
        es("Lavender", "Lavanda");
        es("Sky", "Cielo");
        es("Mint", "Menta");
        es("Leaf", "Verde hoja");
        es("Amber", "Ámbar");
        es("Coral", "Coral");
        es("Red", "Rojo");
        es("White", "Blanco");
        es("Light grey", "Gris claro");
        es("Black", "Negro");
        es("AMOLED black", "Negro AMOLED");
        es("Dark blue", "Azul oscuro");
        es("Widget panel", "Panel de widgets");
        es("Swipe left on Home to open widgets", "Desliza hacia la izquierda en la pantalla de inicio para abrir los widgets");
        es("Icon style", "Estilo de los iconos");
        es("Icon shape", "Forma del icono");
        es("Fill", "Relleno");
        es("Solid", "Sólido");
        es("Soft", "Suave");
        es("Colour", "Color");
        es("Line, Bold, Sharp, Duotone and Hollow only apply to Arcticons icons.",
                "Línea, Negrita, Angular, Duotono y Hueco solo se aplican a los iconos de Arcticons.");
        es("Hide names of favourites", "Ocultar los nombres de los favoritos");
        es("None (original icons)", "Ninguno (iconos originales)");
        es("Arcticons (built-in)", "Arcticons (integrado)");
        es("Category icons", "Iconos por categoría");
        es("For apps with no icon in the pack", "Para aplicaciones sin icono en el paquete");
        es("Change wallpaper", "Cambiar fondo de pantalla");

        // Home screen
        es("Show date", "Mostrar la fecha");
        es("Show weather", "Mostrar el clima");
        es("Show battery percentage", "Mostrar el porcentaje de batería");
        es("Show alphabet", "Mostrar el alfabeto");
        es("Tap a letter to jump to apps", "Toca una letra para ir a las aplicaciones");
        es("The launcher's customisable button", "El botón personalizable del launcher");
        es("Allow home screen rotation", "Permitir girar la pantalla de inicio");
        es("Darken wallpaper behind the app list", "Oscurecer el fondo de pantalla detrás de la lista de aplicaciones");
        es("Darken Home wallpaper", "Oscurecer el fondo de pantalla de inicio");
        es("Blur the wallpaper", "Desenfocar el fondo de pantalla");
        es("Blur", "Desenfoque");
        es("Blur strength", "Intensidad del desenfoque");
        es("Blur off: battery saver is on", "Desenfoque desactivado: el ahorro de batería está activado");
        es("Blur off: disabled in Developer options", "Desenfoque desactivado en Opciones para desarrolladores");
        es("This phone doesn't support blur", "Este teléfono no admite el desenfoque");
        es("Strong", "Fuerte");

        // Weather
        es("No weather data received", "No se han recibido datos del clima");
        es("Turn on sharing in Breezy Weather (see below).", "Activa el uso compartido en Breezy Weather (ver abajo).");
        es("%s · updated at %s", "%s · actualizado a las %s");
        es("How it works", "Cómo funciona");
        es("Ganimede is offline. The weather is read from Breezy Weather, installed on this phone, at every update.",
                "Ganimede funciona sin conexión. El clima se lee de Breezy Weather, instalada en este teléfono, en cada actualización.");
        es("To turn it on, in Breezy Weather open:\n1. Settings\n2. Widgets & notifications (or “Data sharing”)\n3. “Send Gadgetbridge data”\n4. Choose Ganimede\nNames may differ slightly in your version of Breezy.",
                "Para activarlo, abre en Breezy Weather:\n1. Ajustes\n2. Widgets y notificaciones (o «Compartir datos»)\n3. «Enviar datos de Gadgetbridge»\n4. Elige Ganimede\nLos nombres pueden variar un poco según tu versión de Breezy.");
        es("Open Breezy Weather", "Abrir Breezy Weather");
        es("Get Breezy Weather", "Obtener Breezy Weather");
        es("Standard version", "Versión estándar");
        es("Recommended by Breezy · IzzyOnDroid", "Recomendada por Breezy · IzzyOnDroid");
        es("FOSS version", "Versión FOSS");
        es("Free sources only · F-Droid", "Solo fuentes libres · F-Droid");
        es("Options", "Opciones");
        es("Show weather on the home screen", "Mostrar el clima en la pantalla de inicio");
        es("Show °F instead of °C", "Mostrar °F en lugar de °C");
        es("Tapping the weather opens", "Al tocar el clima se abre");
        es("Ganimede pop-up", "Ventana emergente de Ganimede");

        // Calendar & productivity
        es("Calendar access", "Acceso al calendario");
        es("Needed for the agenda and the next event", "Necesario para la agenda y el próximo evento");
        es("Date opens Ganimede's agenda", "La fecha abre la agenda de Ganimede");
        es("Show the next event on the home screen", "Mostrar el próximo evento en la pantalla de inicio");
        es("Choose calendars", "Elegir calendarios");
        es("All calendars shown", "Todos");
        es("Calendars to show", "Calendarios para mostrar");
        es("No calendars on this phone", "No hay calendarios en este teléfono");
        es("Music", "Música");
        es("Media player on the home screen", "Reproductor multimedia en la pantalla de inicio");
        es("Needed for the media player", "Necesario para el reproductor multimedia");
        es("Needs notification access", "Requiere acceso a notificaciones");
        es("Show music apps when headphones or speakers connect", "Mostrar aplicaciones de música al conectar auriculares o altavoces");
        es("Also with hearing aids", "También con audífonos");
        es("Choose music apps", "Elegir aplicaciones de música");
        es("App order", "Orden de las aplicaciones");
        es("Show most-used apps under favourites", "Mostrar las aplicaciones más usadas bajo los favoritos");
        es("Most-used apps first within each letter", "Dentro de cada letra, primero las aplicaciones más usadas");
        es("Long-press the home screen to create a folder. It can hold apps and widgets.",
                "Mantén pulsada la pantalla de inicio para crear una carpeta. Puede contener aplicaciones y widgets.");
        es("None chosen", "Ninguna");
        es("%d chosen", "%d elegidas");

        // Search & shortcuts
        es("Swipe up on Home to search", "Desliza hacia arriba en la pantalla de inicio para buscar");
        es("Find contacts", "Buscar contactos");
        es("Needs contacts permission", "Requiere el permiso de contactos");
        es("Search app shortcuts", "Buscar en los accesos directos de las aplicaciones");
        es("Like “new message” or “navigate home” from your apps", "Como «mensaje nuevo» o «ir a casa» de tus aplicaciones");
        es("Search Android settings", "Buscar en los ajustes de Android");
        es("Find pages like Wi-Fi or Bluetooth by name", "Encuentra páginas como Wi-Fi o Bluetooth por su nombre");
        es("%d saved · web pages, numbers, places, app links", "%d guardados · páginas web, números, lugares, enlaces de aplicaciones");
        es("Web search engine", "Buscador web");
        es("Web searches open in your browser.", "Las búsquedas web se abren en el navegador.");
        es("They show up in search. They open a website, number, email, place or app link.",
                "Aparecen en la búsqueda. Abren un sitio web, un número, un correo, un lugar o el enlace de una aplicación.");
        es("No shortcuts yet.", "Aún no hay accesos directos.");
        es("Add a shortcut", "Añadir un acceso directo");
        es("Edit shortcut", "Editar acceso directo");
        es("Name, e.g. Home", "Nombre, p. ej. Casa");
        es("Link", "Enlace");
        es("Examples:\nhttps://example.org — a web page\ntel:+390212345678 — call a number\nmailto:me@example.org — write an email\ngeo:0,0?q=Milano — a place on the map\nor any app link, like spotify:… or whatsapp://…\nhttps://it.wikipedia.org/w/index.php?search=%s — a search shortcut: %s becomes what you type in search",
                "Ejemplos:\nhttps://example.org — una página web\ntel:+390212345678 — llamar a un número\nmailto:me@example.org — escribir un correo\ngeo:0,0?q=Milano — un lugar en el mapa\no cualquier enlace de una aplicación, como spotify:… o whatsapp://…\nhttps://it.wikipedia.org/w/index.php?search=%s — un acceso directo de búsqueda: %s se sustituye por lo que escribes en la búsqueda");
        es("Delete", "Eliminar");
        es("Name missing", "Falta el nombre");
        es("Invalid link", "Enlace no válido");

        // Gestures
        es("Double-tap Home or the alphabet to turn the screen off",
                "Toca dos veces la pantalla de inicio o el alfabeto para apagar la pantalla");
        es("Accessibility for Quick Lock", "Accesibilidad para el bloqueo rápido");
        es("Only for system actions: lock, screenshot, recent apps, power menu, notifications and quick settings. It doesn't read the screen.",
                "Solo para acciones del sistema: bloqueo, captura de pantalla, aplicaciones recientes, menú de encendido, notificaciones y ajustes rápidos. No lee la pantalla.");
        es("Vibrate on touch", "Vibrar al tocar");

        // Notifications, Wellbeing
        es("Needed for the summary and the notification dots", "Necesario para el resumen y los puntos de notificación");
        es("Non-urgent notifications arrive together, about every 6 hours",
                "Las notificaciones no urgentes llegan juntas, cada 6 horas aproximadamente");
        es("Notification preview under favourites", "Vista previa de notificaciones bajo los favoritos");
        es("Or swipe right on an icon to see the app's notifications",
                "O desliza hacia la derecha sobre un icono para ver las notificaciones de la aplicación");
        es("Swipe down on the right for quick settings", "Desliza hacia abajo a la derecha para los ajustes rápidos");
        es("For phones with a split shade", "Para teléfonos con el panel dividido");
        es("Calls, alarms and reminders always arrive immediately. %d notifications grouped so far.",
                "Las llamadas, alarmas y recordatorios llegan siempre al momento. %d notificaciones agrupadas hasta ahora.");
        es("Next summary around %s.", "Próximo resumen hacia las %s.");
        es("Real-time notifications", "Notificaciones en tiempo real");
        es("Also group silent notifications", "Agrupar también las notificaciones silenciosas");
        es("Apps in the summary", "Aplicaciones del resumen");
        es("Break after", "Descanso tras");
        es("%d min", "%d min");
        es("1 hour", "1 hora");
        es("Apps for break reminders", "Aplicaciones con recordatorios de descanso");
        es("Notifications permission", "Permiso de notificaciones");
        es("%s · break reminders", "%s · recordatorios de descanso");
        es("Not allowed", "No permitido");
        es("Needed to show break reminders", "Necesario para mostrar los recordatorios de descanso");
        es("Voice notes", "Notas de voz");

        // Badge look (issue 161)
        es("Badge appearance", "Aspecto de la insignia");
        es("Shape and colours", "Forma y colores");
        es("Preview", "Vista previa");
        es("Shape", "Forma");
        es("Round", "Redonda");
        es("Square", "Cuadrada");
        es("Dot colour", "Color del punto");
        es("Colour by number of notifications", "Color según el número de notificaciones");
        es("Uses the bubble colour", "Usa el color de la burbuja");
        es("Add band", "Añadir franja");
        es("Edit band", "Editar franja");
        es("Delete band", "Eliminar franja");
        es("Notification range", "Intervalo de notificaciones");
        es("From", "Desde");
        es("To", "Hasta");
        es("Follows the previous band (%s)", "Sigue a la franja anterior (%s)");
        es("The next band starts from %d", "La franja siguiente empieza en %d");
        es("End of band", "Fin de la franja");
        es("Band %s", "Franja %s");
        es("All bands", "Todas las franjas");
        es("The previous band extends to %d", "La franja anterior se amplía hasta %d");
        es("The previous band becomes “and more”", "La franja anterior pasa a ser «y más»");
        es("The only band is kept", "Se conserva la única franja");
        es("Band colour", "Color de la franja");
        es("Green", "Verde");
        es("Yellow", "Amarillo");
        es("Orange", "Naranja");
        es("Light red", "Rojo claro");

        // Privacy & permissions
        es("Permissions", "Permisos");
        es("Dots, previews, media player and summary", "Puntos, vistas previas, reproductor multimedia y resumen");
        es("Agenda and next event", "Agenda y próximo evento");
        es("Find contacts in search", "Buscar contactos en la búsqueda");
        es("Accessibility (Quick Lock and button actions)", "Accesibilidad (bloqueo rápido y acciones del botón)");
        es("Turns the screen off with a double-tap", "Apaga la pantalla con un doble toque");
        es("Ganimede is a system app", "Ganimede es una aplicación del sistema");
        es("Ganimede is an offline launcher. No accounts, ads or analytics. The weather comes from Breezy Weather, and backups stay in your local storage.",
                "Ganimede es un launcher sin conexión. Sin cuentas, anuncios ni analíticas. El clima procede de Breezy Weather y las copias de seguridad se quedan en tu almacenamiento local.");
        es("Voice messages played from Ganimede's notifications aren't marked as listened in the original chat.",
                "Los mensajes de voz reproducidos desde las notificaciones de Ganimede no se marcan como escuchados en el chat original.");
        es("Ganimede's app info", "Información de la aplicación de Ganimede");
        es("Allowed", "Permitido");
        es("Allow", "Permitir");
        es("Allow it in App info → Permissions", "Permítelo en Información de la aplicación → Permisos");
        es("Turn on \"Ganimede\" on the next screen.", "Activa «Ganimede» en la pantalla siguiente.");
        es("Turn on \"%s\" in Accessibility.",
                "Activa «%s» en Accesibilidad.");
        es("1. Open and turn it on.\n2. If Android blocks it, press OK.\n3. App info → ⋮ (top right) → \"Allow restricted settings\".\n4. Come back and turn it on again.\nAndroid asks this for every app installed from a file instead of a store.",
                "1. Ábrela y actívala.\n2. Si Android la bloquea, pulsa Aceptar.\n3. Información de la aplicación → ⋮ (arriba a la derecha) → «Permitir ajustes restringidos».\n4. Vuelve aquí y actívala de nuevo.\nAndroid lo pide para cada aplicación instalada desde un archivo en lugar de una tienda.");

        // Hidden apps
        es("No hidden apps. Long-press an app and choose Hide. Search still finds hidden apps.",
                "No hay aplicaciones ocultas. Mantén pulsada una aplicación y elige Ocultar. La búsqueda las sigue encontrando.");

        // Backup & restore
        es("Saves favourites, folders, names, hidden apps and settings to a file. Widgets and pinned shortcuts must be added again by hand.",
                "Guarda favoritos, carpetas, nombres, aplicaciones ocultas y ajustes en un archivo. Los widgets y los accesos directos fijados hay que volver a añadirlos a mano.");
        es("Create backup", "Crear copia de seguridad");
        es("Restore a backup", "Restaurar una copia de seguridad");
        es("Replaces your current setup", "Sustituye tu configuración actual");
        es("No file picker on this phone", "Este teléfono no tiene selector de archivos");
        es("Wait: another operation is in progress", "Espera: hay otra operación en curso");
        es("Backup created", "Copia de seguridad creada");
        es("Could not write the backup", "No se pudo escribir la copia de seguridad");
        es("Restore backup?", "¿Restaurar la copia de seguridad?");
        es("This replaces your current setup and can't be undone.", "Se sustituirá tu configuración actual y no se puede deshacer.");
        es("Restore", "Restaurar");
        es("Backup restored", "Copia de seguridad restaurada");
        es("That file isn't a Ganimede backup", "Ese archivo no es una copia de seguridad de Ganimede");

        // Language and about
        es("Phone language", "Idioma del teléfono");
        es("Version %s · GPL-3.0 licence", "Versión %s · licencia GPL-3.0");
        es("A free launcher, without Google, ads or internet.", "Un launcher libre, sin Google, anuncios ni internet.");
        es("Weather: Breezy Weather.", "Clima: Breezy Weather.");
        es("Built-in icons: Arcticons by Donnnno and contributors (github.com/Arcticons-Team/Arcticons), CC BY-SA 4.0 (https://creativecommons.org/licenses/by-sa/4.0/), converted and algorithmically restyled.",
                "Iconos integrados: Arcticons de Donnnno y colaboradores (github.com/Arcticons-Team/Arcticons), CC BY-SA 4.0 (https://creativecommons.org/licenses/by-sa/4.0/), convertidos y rediseñados algorítmicamente.");
        es("Built-in fonts: Roboto, Roboto Mono, Carrois Gothic SC, Bebas Neue, Blackout, Outward Block, Tulpen One and Saira ExtraCondensed ExtraBold, SIL Open Font License 1.1 (https://openfontlicense.org); Electroharmonix by Ray Larabie, CC0 1.0 (https://creativecommons.org/publicdomain/zero/1.0/).",
                "Fuentes integradas: Roboto, Roboto Mono, Carrois Gothic SC, Bebas Neue, Blackout, Outward Block, Tulpen One y Saira ExtraCondensed ExtraBold, SIL Open Font License 1.1 (https://openfontlicense.org); Electroharmonix de Ray Larabie, CC0 1.0 (https://creativecommons.org/publicdomain/zero/1.0/).");

        // Home screen: per-mode positions, edges and sizes
        es("Date and weather", "Fecha y clima");
        es("Next events", "Próximos eventos");
        es("Background", "Fondo");
        es("Widgets", "Widgets");
        es("Move left", "Mover a la izquierda");
        es("Move right", "Mover a la derecha");

        // Home screen: the bricks
        es("Your Home", "Tu pantalla de inicio");
        es("What it shows", "Qué muestra");
        es("Behaviour", "Comportamiento");
        es("This phone", "Este teléfono");
        es("Undo", "Deshacer");
        es("Decrease", "Disminuir");
        es("Increase", "Aumentar");
        es("Whole screen", "Toda la pantalla");
        es("Screen", "Pantalla");
        es("Align", "Alinear");
        es("Left", "Izquierda");
        es("Centre", "Centro");
        es("Right", "Derecha");
        es("Space between apps", "Espacio entre aplicaciones");
        es("Drag an item: it snaps to the others. Tap the clock and pull the green dot to resize it.",
                "Arrastra un elemento: se ajusta a los demás. Toca el reloj y tira del punto verde para cambiar su tamaño.");
        es("Restore position", "Restablecer posición");
        es("or pull the dot", "o tira del punto");
        es("Icon · Gestures", "Icono · Gestos");
        es("Drag the button or use the arrows.", "Arrastra el botón o usa las flechas.");
        es("Height of the column (%)", "Altura de la columna (%)");
        es("Hand · Status bar · Wallpaper", "Mano · Barra de estado · Fondo de pantalla");
        es("Style · Align · 24-hour clock", "Estilo · Alinear · Reloj de 24 horas");
        es("Date · Weather · Battery", "Fecha · Clima · Batería");
        es("Player · Music apps", "Reproductor · Aplicaciones de música");
        es("Calendar · Background", "Calendario · Fondo");
        es("Space · Names · Column", "Espacio · Nombres · Columna");
        es("Show · Letter colour", "Mostrar · Color de las letras");
        es("Background · Columns · Rows", "Fondo · Columnas · Filas");
        es("Font · Colours · Icons", "Fuente · Colores · Iconos");
        es("Screen options", "Opciones de pantalla");
        es("Clock options", "Opciones del reloj");
        es("Date and weather options", "Opciones de fecha y clima");
        es("Media player options", "Opciones del reproductor multimedia");
        es("Next events options", "Opciones de próximos eventos");
        es("Apps options", "Opciones de aplicaciones");
        es("Alphabet options", "Opciones del alfabeto");
        es("Folder options", "Opciones de carpetas");
        es("Theme options", "Opciones de temas");
        es("Ganimede button options", "Opciones del botón Ganimede");
        es("Back 10 seconds", "Retroceder 10 segundos");
        es("Forward 10 seconds", "Avanzar 10 segundos");
        es("No more room here, use another folder", "No queda espacio aquí, usa otra carpeta");
        es("Size", "Tamaño");
        es("Smaller", "Más pequeño");
        es("Bigger", "Más grande");
        es("Reset", "Restablecer");
        es("Undone.", "Deshecho.");
        es("at the centre", "en el centro");
        es("snapped to", "ajustado a");
        es("Taken by «%s»: release it and it goes to the nearest free spot.",
                "Ocupado por «%s»: suéltalo y irá al hueco libre más cercano.");
        es("Done", "Hecho");
        es("Screen edge", "Borde de la pantalla");
        es("Blocked: it would touch «%s». Nothing overlaps.", "Bloqueado: tocaría «%s». Nada se superpone.");
    }

    private Es() {}
}
