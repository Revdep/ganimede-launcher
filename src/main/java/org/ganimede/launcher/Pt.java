package org.ganimede.launcher;

import java.util.HashMap;
import java.util.Map;

/**
 * Brazilian Portuguese for every text of the app, looked up by its English text (see T.t). The home screen's and the settings' texts,
 * in the order of T and ItSettings.
 */
final class Pt {
    static final Map<String, String> PT = new HashMap<>();

    private static void pt(String en, String pt) {
        PT.put(en, pt);
    }

    static {
        // Home screen, list and search
        pt("Home screen", "Tela inicial");
        pt("All apps", "Todos os apps");
        pt("Search apps, contacts, shortcuts…", "Pesquisar apps, contatos, atalhos…");
        pt("Launcher settings", "Configurações do launcher");
        pt("Long-press an app in the list to add it here.", "Toque e mantenha pressionado um app da lista para adicioná-lo aqui.");
        pt("Hidden", "Ocultos");
        pt("Recently installed apps", "Apps instalados recentemente");
        pt("Contacts", "Contatos");
        pt("Show all (%d)", "Mostrar todos (%d)");
        pt("Shortcuts", "Atalhos");
        pt("Settings pages", "Páginas de configurações");
        pt("Web", "Web");
        pt("Search %s for “%s”", "Pesquisar “%2$s” com %1$s");
        pt("No browser found", "Nenhum navegador encontrado");
        pt("Open agenda", "Abrir compromissos");
        pt("Open calendar", "Abrir agenda");
        pt("No app can open this", "Nenhum app pode abrir isto");
        pt("Could not open %s", "Não foi possível abrir %s");
        pt("set weather", "definir clima");
        pt("weather", "clima");

        // App menu
        pt("Add to favourites", "Adicionar aos favoritos");
        pt("Remove from favourites", "Remover dos favoritos");
        pt("Move up", "Mover para cima");
        pt("Move down", "Mover para baixo");
        pt("Pin a shortcut to favourites…", "Fixar um atalho nos favoritos…");
        pt("Add to pop-up folder…", "Adicionar a uma pasta pop-up…");
        pt("Rename", "Renomear");
        pt("Hide", "Ocultar");
        pt("Unhide", "Reexibir");
        pt("Music app (show with headphones)", "App de música (mostrar com fones de ouvido)");
        pt("Break reminder", "Lembrete de pausa");
        pt("Notification summary", "Resumo de notificações");
        pt("App info", "Informações do app");
        pt("Uninstall", "Desinstalar");
        pt("Ganimede settings", "Configurações do Ganimede");
        pt("Pin shortcut", "Fixar atalho");
        pt("This shortcut can't be opened", "Não é possível abrir este atalho");
        pt("This shortcut is no longer available", "Este atalho não está mais disponível");
        pt("Remove", "Remover");
        pt("Cancel", "Cancelar");
        pt("Save", "Salvar");
        pt("Close", "Fechar");
        pt("Original name", "Nome original");
        pt("%s is back in the list.", "%s voltou para a lista.");
        pt("%s hidden. Search still finds it.", "%s oculto. A pesquisa ainda o encontra.");

        // Home menu, pop-ups, widgets
        pt("Widget", "Widget");
        pt("Add widget", "Adicionar widget");
        pt("Remove widget", "Remover widget");
        pt("Edit widget", "Editar widget");
        pt("Remove this widget from the panel?", "Remover este widget do painel?");
        pt("Remove this widget from the pop-up?", "Remover este widget do pop-up?");
        pt("Resize", "Redimensionar");
        pt("Move to…", "Mover para…");
        pt("Moved to %s", "Movido para %s");
        pt("Moved to the widget panel", "Movido para o painel de widgets");
        pt("The widget panel is off. Turn it on now?", "O painel de widgets está desativado. Ativar agora?");
        pt("Taller", "Mais alto");
        pt("Shorter", "Mais baixo");
        pt("Move to the next page", "Mover para a próxima página");
        pt("Move to the previous page", "Mover para a página anterior");
        pt("Page %d of %d", "Página %d de %d");
        pt("Create pop-up folder", "Criar pasta pop-up");
        pt("Notifications", "Notificações");
        pt("Wallpaper", "Plano de fundo");
        pt("Settings", "Configurações");
        pt("Folder name", "Nome da pasta");
        pt("Folder", "Pasta");
        pt("+ New folder", "+ Nova pasta");
        pt("Choose apps", "Escolher apps");
        pt("Customise folder", "Personalizar pasta");
        pt("Use the defaults", "Usar os padrões");
        pt("Rows", "Linhas");
        pt("None", "Nenhuma");
        pt("Delete folder", "Excluir pasta");
        pt("Apps in this pop-up", "Apps neste pop-up");
        pt("This pop-up is empty. Add apps or a widget below.", "Este pop-up está vazio. Adicione apps ou um widget abaixo.");
        pt("✎ Edit pop-up", "✎ Editar pop-up");
        pt("Position %1$d of %2$d", "Posição %1$d de %2$d");

        // Notifications pop-up
        pt("No notifications", "Nenhuma notificação");
        pt("%s, 1 notification", "%s, 1 notificação");
        pt("%s, %d notifications", "%s, %d notificações");
        pt("Notifications disconnected: turn notification access off and on again for Ganimede",
                "Notificações desconectadas: desative e ative de novo o acesso às notificações do Ganimede");
        pt("Allow notification access in settings first", "Primeiro permita o acesso às notificações nas configurações");
        pt("Clear all", "Limpar tudo");
        pt("You", "Você");
        pt("Open in %s", "Abrir em %s");
        pt("Dismiss", "Dispensar");
        pt("now", "agora");
        pt("%d h", "%d h");

        // Calendar and weather
        pt("Your agenda", "Seus compromissos");
        pt("No events in the next two weeks.", "Nenhum evento nas próximas duas semanas.");
        pt("New event", "Novo evento");
        pt("Calendar", "Agenda");
        pt("Today", "Hoje");
        pt("Tomorrow", "Amanhã");
        pt("Now", "Agora");
        pt("All day", "O dia todo");
        pt("updated %s · %s", "atualizado %s · %s");
        pt("Feels like %s", "Sensação térmica de %s");
        pt("rain at %s", "chuva às %s");
        pt("from %s to %s", "das %s às %s");
        pt("now %s", "agora %s");
        pt("rain %d%%", "chuva %d%%");
        pt("Next hours", "Próximas horas");
        pt("This hour", "Esta hora");
        pt("Days", "Dias");
        pt("Humidity", "Umidade");
        pt("Wind", "Vento");
        pt("UV", "UV");
        pt("Sunrise · Sunset", "Nascer do sol · Pôr do sol");

        // UV levels on the WHO scale (Wx.uvTxt), shown lowercase after the index
        pt("Low", "Baixo");
        pt("Moderate", "Moderado");
        pt("High", "Alto");
        pt("Very high", "Muito alto");
        pt("Extreme", "Extremo");
        pt("Breezy Weather", "Breezy Weather");
        pt("Weather", "Clima");
        pt("Clear", "Céu limpo");
        pt("Mostly clear", "Poucas nuvens");
        pt("Partly cloudy", "Parcialmente nublado");
        pt("Cloudy", "Nublado");
        pt("Fog", "Neblina");
        pt("Drizzle", "Garoa");
        pt("Rain", "Chuva");
        pt("Snow", "Neve");
        pt("Thunderstorm", "Tempestade");

        // Quick lock and break reminders
        pt("Quick Lock", "Bloqueio rápido");
        pt("Time for a break?", "Hora de uma pausa?");
        pt("You've been on %s for %d minutes.", "Você está em %s há %d minutos.");
        pt("Break reminders", "Lembretes de pausa");
        pt("Break reminders need the notification permission", "Os lembretes de pausa precisam da permissão de notificações");

        // Settings pages found by search
        pt("Android settings", "Configurações do Android");
        pt("Mobile data", "Dados móveis");
        pt("Airplane mode", "Modo avião");
        pt("Hotspot and tethering", "Hotspot e tethering");
        pt("Display and brightness", "Tela e brilho");
        pt("Sound and vibration", "Som e vibração");
        pt("Do Not Disturb", "Não perturbe");
        pt("Battery", "Bateria");
        pt("Storage", "Armazenamento");
        pt("Apps", "Apps");
        pt("Default apps", "Apps padrão");
        pt("App notifications", "Notificações de apps");
        pt("Location", "Localização");
        pt("Security", "Segurança");
        pt("Privacy", "Privacidade");
        pt("Accessibility", "Acessibilidade");
        pt("Language and keyboard", "Idioma e teclado");
        pt("Date and time", "Data e hora");
        pt("Accounts", "Contas");
        pt("Developer options", "Opções do desenvolvedor");
        pt("About phone", "Sobre o telefone");
        pt("Wallpaper and style", "Plano de fundo e estilo");
        pt("Cast", "Transmitir");
        pt("Night Light", "Luz noturna");
        pt("Data usage", "Uso de dados");

        // Menus, folders, pinned shortcuts and web apps
        pt("More", "Mais");
        pt("Create", "Criar");
        pt("Add apps to this folder now?", "Adicionar apps a esta pasta agora?");
        pt("Yes, choose apps", "Sim, escolher apps");
        pt("Later", "Mais tarde");
        pt("Added to %s", "Adicionado a %s");
        pt("Remove from this folder", "Remover desta pasta");
        pt("Add “%s”", "Adicionar “%s”");
        pt("Added", "Adicionado");
        pt("Add", "Adicionar");
        pt("Couldn't add widget", "Não foi possível adicionar o widget");

        // Ganimede button
        pt("Ganimede button", "Botão Ganimede");
        pt("Button icon", "Ícone do botão");
        pt("Default icon", "Ícone padrão");
        pt("Grey", "Cinza");
        pt("Grey on black", "Cinza em preto");
        pt("Colours on black", "Cores em preto");
        pt("Choose image", "Escolher imagem");
        pt("That image could not be used", "Não foi possível usar essa imagem");
        pt("Tap", "Toque");
        pt("Double tap", "Toque duplo");
        pt("Triple tap", "Toque triplo");
        pt("Long press", "Toque longo");
        pt("Nothing", "Nada");
        pt("Open the button's pop-up", "Abrir o pop-up do botão");
        pt("Search", "Pesquisar");
        pt("Notifications (Ganimede)", "Notificações (Ganimede)");
        pt("Notification shade", "Painel de notificações");
        pt("Quick settings", "Configurações rápidas");
        pt("Switch light / dark mode", "Alternar entre modo claro e escuro");
        pt("Screenshot", "Captura de tela");
        pt("Camera", "Câmera");
        pt("Video camera", "Câmera de vídeo");
        pt("Flashlight on / off", "Lanterna ligada / desligada");
        pt("Play / pause music", "Reproduzir / pausar a música");
        pt("Lock the screen", "Bloquear a tela");
        pt("Recent apps", "Apps recentes");
        pt("Power menu", "Menu liga/desliga");
        pt("Agenda", "Compromissos");
        pt("Weather forecast", "Previsão do tempo");
        pt("Wi-Fi panel", "Painel do Wi-Fi");
        pt("Volume panel", "Painel de volume");
        pt("Open %s", "Abrir %s");
        pt("An app that is no longer installed", "Um app que não está mais instalado");
        pt("This phone has no flashlight", "Este telefone não tem lanterna");
        pt("Off", "Desativado");
        pt("Show the Ganimede button", "Mostrar o botão Ganimede");
        pt("A customisable button", "Um botão personalizável");
        pt("Gestures", "Gestos");
        pt("With double or triple tap on, a single tap responds with a slight delay.",
                "Com o toque duplo ou triplo ativado, o toque simples responde com um pequeno atraso.");
        pt("Screenshot, lock, recent apps, power menu and quick settings need Quick Lock (Settings → Gestures).",
                "Captura de tela, bloqueio, apps recentes, menu liga/desliga e configurações rápidas exigem o Bloqueio rápido (Configurações → Gestos).");
        pt("Open an app…", "Abrir um app…");
        pt("An app's shortcut…", "Um atalho de um app…");
        pt("One of my shortcuts…", "Um dos meus atalhos…");
        pt("This app has no shortcuts", "Este app não tem atalhos");
        pt("To use app shortcuts, set Ganimede as your default Home app",
                "Para usar os atalhos dos apps, defina o Ganimede como app de início padrão");
        pt("No shortcuts. Add them in Search & shortcuts → My shortcuts", "Nenhum atalho. Adicione em Pesquisa e atalhos → Meus atalhos");

        // Layout and alphabet
        pt("Ganimede is now your Home screen", "O Ganimede agora é sua tela inicial");

        // Setup wizard
        pt("Back", "Voltar");
        pt("Next", "Avançar");
        pt("Previous", "Anterior");
        pt("Next player", "Próximo player");
        pt("Previous player", "Player anterior");
        pt("Play", "Reproduzir");
        pt("(No title)", "(Sem título)");
        pt("Needs Android 9 or newer", "Requer Android 9 ou superior");
        pt("Start", "Começar");
        pt("Welcome", "Boas-vindas");
        pt("Make it your home", "Torne-o sua tela inicial");
        pt("Make it yours", "Faça do seu jeito");
        pt("Your favourite apps", "Seus apps favoritos");
        pt("Icons", "Ícones");
        pt("Font", "Fonte");
        pt("Clock", "Relógio");
        pt("The Ganimede button", "O botão Ganimede");
        pt("All set", "Tudo pronto");
        pt("Welcome to Ganimede", "Boas-vindas ao Ganimede");
        pt("Choose your language.", "Escolha o idioma.");
        pt("Set Ganimede as your Home app.", "Defina o Ganimede como app de início.");
        pt("Ganimede opens when you press Home", "O Ganimede abre quando você toca em Início");
        pt("You can do it later in Settings.", "Você pode fazer isso depois, nas Configurações.");
        pt("Choose your apps, icons, font, clock and button now, or start with the default settings.",
                "Escolha agora apps, ícones, fonte, relógio e botão, ou comece com as configurações padrão.");
        pt("Customise now", "Personalizar agora");
        pt("5 steps", "5 etapas");
        pt("Use default settings", "Usar configurações padrão");
        pt("Tick the apps you use most: they go on Home.", "Marque os apps que você mais usa: eles vão para a tela inicial.");
        pt("Icon pack", "Pacote de ícones");
        pt("Overwrite your customised icons with the new icon pack?",
                "Substituir os ícones que você personalizou pelo novo pacote de ícones?");
        pt("Yes", "Sim");
        pt("No", "Não");
        pt("Make a backup", "Fazer um backup");
        pt("A button that does what you choose with a tap, double or triple tap and long-press: open an app, take a screenshot, turn on the flashlight and more. Drag it wherever you like.",
                "Um botão que faz o que você escolher com toque, toque duplo, toque triplo e toque longo: abrir um app, capturar a tela, ligar a lanterna e mais. Arraste para onde quiser.");
        pt("Use the Ganimede button", "Usar o botão Ganimede");
        pt("You can turn it on later in Settings → Ganimede button.", "Você pode ativá-lo depois em Configurações → Botão Ganimede.");
        pt("Swipe up to search apps, contacts and shortcuts. Long-press Home for folders and settings. Long-press an app for its options.",
                "Deslize para cima para pesquisar apps, contatos e atalhos. Toque e mantenha pressionada a tela inicial para pastas e configurações. Toque e mantenha pressionado um app para ver as opções dele.");
        pt("Long-press Home → Ganimede settings", "Toque e mantenha pressionada a tela inicial → Configurações do Ganimede");
        pt("Repeat the initial setup", "Repetir a configuração inicial");

        // Layout
        pt("Icon size", "Tamanho dos ícones");
        pt("Default size", "Tamanho padrão");
        pt("Reset to default size?", "Voltar ao tamanho padrão?");
        pt("Arrange pages", "Organizar páginas");
        pt("App name size (%)", "Tamanho dos nomes dos apps (%)");
        pt("Original", "Original");
        pt("Squircle", "Squircle");
        pt("Circle", "Círculo");
        pt("Rounded square", "Quadrado arredondado");
        pt("Teardrop", "Gota");
        pt("No shape", "Sem formato");
        pt("Line", "Linha");
        pt("Bold", "Negrito");
        pt("Sharp", "Anguloso");
        pt("Duotone", "Duotone");
        pt("Hollow", "Contorno");
        pt("Dots", "Pontos");
        pt("Add to home screen", "Adicionar à tela inicial");
        pt("Clock, tap for alarms", "Relógio, toque para ver os alarmes");
        pt("Tap to open", "Toque para abrir");
        pt("Open link", "Abrir link");
        pt("Voice message", "Mensagem de voz");
        pt("Play voice message", "Reproduzir a mensagem de voz");
        pt("Pause", "Pausar");
        pt("Loading…", "Carregando…");
        pt("Can't play this voice message", "Não é possível reproduzir esta mensagem de voz");
        pt("Open", "Abrir");
        pt("Call %s", "Ligar para %s");
        pt("Message %s", "Mensagem para %s");
        pt("Email %s", "E-mail para %s");
        pt("Choose favourites", "Escolher favoritos");
        pt("App icon…", "Ícone do app…");
        pt("Original icon", "Ícone original");
        pt("Icon for %s", "Ícone para %s");
        pt("Icon…", "Ícone…");
        pt("All icon packs", "Todos os pacotes de ícones");
        pt("Search icons", "Pesquisar ícones");
        pt("Left-hand use (mirrored)", "Uso com a mão esquerda (espelhado)");
        pt("Alphabet on the left, everything aligned to the right", "Alfabeto à esquerda, tudo alinhado à direita");
        pt("Alphabet", "Alfabeto");
        pt("Alphabet: touch and slide to jump to apps", "Alfabeto: toque e deslize para ir aos apps");
        pt("Letter colour", "Cor das letras");
        pt("Same as the text", "Igual ao texto");
        pt("The alphabet responds even when hidden. The edge stays free for the Back gesture.",
                "O alfabeto responde mesmo quando oculto. A borda fica sempre livre para o gesto de voltar.");
        pt("Quick actions", "Ações rápidas");
        pt("Search “%s” in %s", "Pesquisar “%s” em %s");
        pt("Search “%s” on %s", "Pesquisar “%s” em %s");
        pt("New alarm", "Novo alarme");
        pt("New timer", "Novo timer");
        pt("Alarms", "Alarmes");
        pt("New contact", "Novo contato");
        pt("New email", "Novo e-mail");
        pt("New message", "Nova mensagem");
        pt("Phone keypad", "Teclado do telefone");
        pt("Take a photo", "Tirar uma foto");
        pt("Record a video", "Gravar um vídeo");

        // Pages and categories
        pt("Customise", "Personalizar");
        pt("Calendar & productivity", "Agenda e produtividade");
        pt("Search & shortcuts", "Pesquisa e atalhos");
        pt("Wellbeing", "Bem-estar");
        pt("Privacy & permissions", "Privacidade e permissões");
        pt("Hidden apps", "Apps ocultos");
        pt("Backup & restore", "Backup e restauração");
        pt("Language", "Idioma");
        pt("About", "Sobre");
        pt("My shortcuts", "Meus atalhos");
        pt("Home screen preview", "Prévia da tela inicial");
        pt("Preview: favourites", "Prévia: favoritos");
        pt("Preview: clock", "Prévia: relógio");
        pt("Preview: media player", "Prévia: player de mídia");
        pt("Preview: next events", "Prévia: próximos eventos");
        pt("Placeholder: Next event", "Espaço reservado: Próximo evento");
        pt("Placeholder: Media player", "Espaço reservado: Player de mídia");
        pt("Placeholder: Music apps", "Espaço reservado: Apps de música");

        // Settings home
        pt("Finish setting up", "Concluir a configuração");
        pt("Default home app", "App de início padrão");
        pt("Use Ganimede as default Home app", "Usar o Ganimede como app de início padrão");
        pt("Notification access", "Acesso às notificações");
        pt("No data from Breezy Weather", "Sem dados do Breezy Weather");
        pt("updated at %s", "atualizado às %s");
        pt("Next event", "Próximo evento");
        pt("Media player", "Player de mídia");
        pt("Music apps", "Apps de música");
        pt("All off", "Tudo desativado");
        pt("On", "Ativado");
        pt("%s · %d shortcut", "%s · %d atalho");
        pt("%s · %d shortcuts", "%s · %d atalhos");
        pt("Quick Lock on", "Bloqueio rápido ativado");
        pt("Quick Lock off", "Bloqueio rápido desativado");
        pt("vibration on", "vibração ativada");
        pt("vibration off", "vibração desativada");
        pt("All allowed", "Tudo permitido");
        pt("Missing permission: %s", "Permissão ausente: %s");
        pt("Missing permissions: %s", "Permissões ausentes: %s");
        pt("Clock style, font, theme colour", "Estilo do relógio, fonte, cor do tema");
        pt("No hidden apps", "Nenhum app oculto");
        pt("%d hidden", "%d ocultos");
        pt("Save or restore everything with a file", "Salve ou restaure tudo com um arquivo");
        pt("Version %s", "Versão %s");

        // Themes and look controls
        pt("Themes", "Temas");
        pt("Lavender wave", "Onda lavanda");
        pt("Overlapping clock, round coloured icons", "Relógio sobreposto, ícones redondos coloridos");
        pt("Night rain", "Chuva noturna");
        pt("Weekday clock, white icons, no labels", "Relógio com dia da semana, ícones brancos, sem nomes");
        pt("Sakura", "Sakura");
        pt("Simple clock, red dots, Ganimede button", "Relógio simples, pontos vermelhos, botão Ganimede");
        pt("Misty forest", "Floresta enevoada");
        pt("Tall vertical clock, square icons", "Relógio alto e vertical, ícones quadrados");
        pt("Copy theme", "Copiar tema");
        pt("Paste theme", "Colar tema");
        pt("Theme applied", "Tema aplicado");
        pt("Theme copied", "Tema copiado");
        pt("Copy failed", "Falha ao copiar");
        pt("No theme on the clipboard", "Nenhum tema na área de transferência");
        pt("Folders", "Pastas");
        pt("Background colour", "Cor do fundo");
        pt("Notification panel", "Painel de notificações");
        pt("Text size (%)", "Tamanho do texto (%)");
        pt("Automatic", "Automático");
        pt("Background opacity (%)", "Opacidade do fundo (%)");
        pt("Columns", "Colunas");
        pt("Opacity", "Opacidade");
        pt("Labels", "Nomes");
        pt("Auto", "Auto");
        pt("Overlap", "Sobreposto");
        pt("Basic", "Básico");
        pt("Day of week", "Dia da semana");
        pt("Vertical", "Vertical");
        pt("Horizontal", "Horizontal");
        pt("Words", "Por extenso");
        pt("Flip", "Flip");
        pt("Analog", "Analógico");
        pt("No clock", "Sem relógio");
        pt("24-hour clock", "Relógio de 24 horas");
        pt("Default", "Padrão");
        pt("Light", "Leve");
        pt("Thin", "Fino");
        pt("Medium", "Médio");
        pt("Condensed", "Condensado");
        pt("Serif", "Serifado");
        pt("Monospace", "Monoespaçado");
        pt("Casual", "Casual");
        pt("Handwriting", "Manuscrito");
        pt("Small caps", "Versaletes");
        pt("Electroharmonix", "Electroharmonix");
        pt("Bebas Neue", "Bebas Neue");
        pt("Blackout", "Blackout");
        pt("Big 3", "Big 3");
        pt("iOS 4", "iOS 4");
        pt("iOS 5", "iOS 5");
        pt("iOS 6", "iOS 6");
        pt("Colours", "Cores");
        pt("Text colour", "Cor do texto");
        pt("Outline colour", "Cor do contorno");
        pt("Light (dark wallpapers)", "Claro (planos de fundo escuros)");
        pt("Dark (light wallpapers)", "Escuro (planos de fundo claros)");
        pt("Theme colour", "Cor do tema");
        pt("Lavender", "Lavanda");
        pt("Sky", "Azul-claro");
        pt("Mint", "Menta");
        pt("Leaf", "Verde-folha");
        pt("Amber", "Âmbar");
        pt("Coral", "Coral");
        pt("Red", "Vermelho");
        pt("White", "Branco");
        pt("Light grey", "Cinza-claro");
        pt("Black", "Preto");
        pt("AMOLED black", "Preto AMOLED");
        pt("Dark blue", "Azul-escuro");
        pt("Widget panel", "Painel de widgets");
        pt("Swipe left on Home to open widgets", "Deslize para a esquerda na tela inicial para abrir os widgets");
        pt("Icon style", "Estilo dos ícones");
        pt("Icon shape", "Formato do ícone");
        pt("Fill", "Preenchimento");
        pt("Solid", "Sólido");
        pt("Soft", "Suave");
        pt("Colour", "Cor");
        pt("Line, Bold, Sharp, Duotone and Hollow only apply to Arcticons icons.",
                "Linha, Negrito, Anguloso, Duotone e Contorno só valem para os ícones Arcticons.");
        pt("Hide names of favourites", "Ocultar os nomes dos favoritos");
        pt("None (original icons)", "Nenhum (ícones originais)");
        pt("Arcticons (built-in)", "Arcticons (integrado)");
        pt("Category icons", "Ícones por categoria");
        pt("For apps with no icon in the pack", "Para apps sem ícone no pacote");
        pt("Change wallpaper", "Alterar plano de fundo");

        // Home screen
        pt("Show date", "Mostrar a data");
        pt("Show weather", "Mostrar o clima");
        pt("Show battery percentage", "Mostrar a porcentagem da bateria");
        pt("Show alphabet", "Mostrar o alfabeto");
        pt("Tap a letter to jump to apps", "Toque em uma letra para ir aos apps");
        pt("The launcher's customisable button", "O botão personalizável do launcher");
        pt("Allow home screen rotation", "Permitir a rotação da tela inicial");
        pt("Darken wallpaper behind the app list", "Escurecer o plano de fundo atrás da lista de apps");
        pt("Darken Home wallpaper", "Escurecer o plano de fundo da tela inicial");
        pt("Blur the wallpaper", "Desfocar o plano de fundo");
        pt("Blur", "Desfoque");
        pt("Blur strength", "Intensidade do desfoque");
        pt("Blur off: battery saver is on", "Desfoque desativado: Economia de bateria ativada");
        pt("Blur off: disabled in Developer options", "Desfoque desativado nas Opções do desenvolvedor");
        pt("This phone doesn't support blur", "Este telefone não é compatível com desfoque");
        pt("Strong", "Forte");

        // Weather
        pt("No weather data received", "Nenhum dado de clima recebido");
        pt("Turn on sharing in Breezy Weather (see below).", "Ative o compartilhamento no Breezy Weather (veja abaixo).");
        pt("%s · updated at %s", "%s · atualizado às %s");
        pt("How it works", "Como funciona");
        pt("Ganimede is offline. The weather is read from Breezy Weather, installed on this phone, at every update.",
                "O Ganimede funciona offline. O clima é lido do Breezy Weather, instalado neste telefone, a cada atualização.");
        pt("To turn it on, in Breezy Weather open:\n1. Settings\n2. Widgets & notifications (or “Data sharing”)\n3. “Send Gadgetbridge data”\n4. Choose Ganimede\nNames may differ slightly in your version of Breezy.",
                "Para ativar, abra no Breezy Weather:\n1. Configurações\n2. Widgets e notificações (ou “Compartilhamento de dados”)\n3. “Enviar dados do Gadgetbridge”\n4. Escolha Ganimede\nOs nomes podem ser um pouco diferentes na sua versão do Breezy.");
        pt("Open Breezy Weather", "Abrir o Breezy Weather");
        pt("Get Breezy Weather", "Baixar o Breezy Weather");
        pt("Standard version", "Versão padrão");
        pt("Recommended by Breezy · IzzyOnDroid", "Recomendada pelo Breezy · IzzyOnDroid");
        pt("FOSS version", "Versão FOSS");
        pt("Free sources only · F-Droid", "Apenas fontes livres · F-Droid");
        pt("Options", "Opções");
        pt("Show weather on the home screen", "Mostrar o clima na tela inicial");
        pt("Show °F instead of °C", "Mostrar °F em vez de °C");
        pt("Tapping the weather opens", "Ao tocar no clima, abrir");
        pt("Ganimede pop-up", "Pop-up do Ganimede");

        // Calendar & productivity
        pt("Calendar access", "Acesso à agenda");
        pt("Needed for the agenda and the next event", "Necessário para os compromissos e o próximo evento");
        pt("Date opens Ganimede's agenda", "A data abre os compromissos do Ganimede");
        pt("Show the next event on the home screen", "Mostrar o próximo evento na tela inicial");
        pt("Choose calendars", "Escolher agendas");
        pt("All calendars shown", "Todas");
        pt("Calendars to show", "Agendas exibidas");
        pt("No calendars on this phone", "Nenhuma agenda neste telefone");
        pt("Music", "Música");
        pt("Media player on the home screen", "Player de mídia na tela inicial");
        pt("Needed for the media player", "Necessário para o player de mídia");
        pt("Needs notification access", "Requer acesso às notificações");
        pt("Show music apps when headphones or speakers connect", "Mostrar apps de música ao conectar fones de ouvido ou caixas de som");
        pt("Also with hearing aids", "Também com aparelhos auditivos");
        pt("Choose music apps", "Escolher apps de música");
        pt("App order", "Ordem dos apps");
        pt("Show most-used apps under favourites", "Mostrar os apps mais usados abaixo dos favoritos");
        pt("Most-used apps first within each letter", "Em cada letra, os apps mais usados primeiro");
        pt("Long-press the home screen to create a folder. It can hold apps and widgets.",
                "Toque e mantenha pressionada a tela inicial para criar uma pasta. Ela pode conter apps e widgets.");
        pt("None chosen", "Nenhum");
        pt("%d chosen", "%d escolhidos");

        // Search & shortcuts
        pt("Swipe up on Home to search", "Deslize para cima na tela inicial para pesquisar");
        pt("Find contacts", "Encontrar contatos");
        pt("Needs contacts permission", "Requer a permissão de contatos");
        pt("Search app shortcuts", "Pesquisar nos atalhos dos apps");
        pt("Like “new message” or “navigate home” from your apps", "Ações dos seus apps, como “nova mensagem” ou “navegar para casa”");
        pt("Search Android settings", "Pesquisar nas configurações do Android");
        pt("Find pages like Wi-Fi or Bluetooth by name", "Encontre páginas como Wi-Fi ou Bluetooth pelo nome");
        pt("%d saved · web pages, numbers, places, app links", "%d salvos · páginas da web, números, lugares, links de apps");
        pt("Web search engine", "Mecanismo de pesquisa na web");
        pt("Web searches open in your browser.", "As pesquisas na web abrem no navegador.");
        pt("They show up in search. They open a website, number, email, place or app link.",
                "Aparecem na pesquisa. Abrem um site, número, e-mail, lugar ou link de app.");
        pt("No shortcuts yet.", "Nenhum atalho ainda.");
        pt("Add a shortcut", "Adicionar um atalho");
        pt("Edit shortcut", "Editar atalho");
        pt("Name, e.g. Home", "Nome, por exemplo: Casa");
        pt("Link", "Link");
        pt("Examples:\nhttps://example.org — a web page\ntel:+390212345678 — call a number\nmailto:me@example.org — write an email\ngeo:0,0?q=Milano — a place on the map\nor any app link, like spotify:… or whatsapp://…\nhttps://it.wikipedia.org/w/index.php?search=%s — a search shortcut: %s becomes what you type in search",
                "Exemplos:\nhttps://example.org — uma página da web\ntel:+390212345678 — ligar para um número\nmailto:eu@example.org — escrever um e-mail\ngeo:0,0?q=Milano — um lugar no mapa\nou qualquer link de app, como spotify:… ou whatsapp://…\nhttps://it.wikipedia.org/w/index.php?search=%s — um atalho de pesquisa: %s vira o que você digita na pesquisa");
        pt("Delete", "Excluir");
        pt("Name missing", "Falta o nome");
        pt("Invalid link", "Link inválido");

        // Gestures
        pt("Double-tap Home or the alphabet to turn the screen off",
                "Toque duas vezes na tela inicial ou no alfabeto para desligar a tela");
        pt("Accessibility for Quick Lock", "Acessibilidade para o Bloqueio rápido");
        pt("Only for system actions: lock, screenshot, recent apps, power menu, notifications and quick settings. It doesn't read the screen.",
                "Só para ações do sistema: bloquear, capturar a tela, apps recentes, menu liga/desliga, notificações e configurações rápidas. Não lê a tela.");
        pt("Vibrate on touch", "Vibrar ao tocar");

        // Notifications, Wellbeing
        pt("Needed for the summary and the notification dots", "Necessário para o resumo e os pontos de notificação");
        pt("Non-urgent notifications arrive together, about every 6 hours",
                "As notificações não urgentes chegam juntas, mais ou menos a cada 6 horas");
        pt("Notification preview under favourites", "Prévia das notificações abaixo dos favoritos");
        pt("Or swipe right on an icon to see the app's notifications",
                "Ou deslize para a direita em um ícone para ver as notificações do app");
        pt("Swipe down on the right for quick settings", "Deslize para baixo à direita para as configurações rápidas");
        pt("For phones with a split shade", "Para celulares com o painel dividido");
        pt("Calls, alarms and reminders always arrive immediately. %d notifications grouped so far.",
                "Chamadas, alarmes e lembretes chegam sempre na hora. %d notificações agrupadas até agora.");
        pt("Next summary around %s.", "Próximo resumo por volta das %s.");
        pt("Real-time notifications", "Notificações em tempo real");
        pt("Also group silent notifications", "Agrupar também as notificações silenciosas");
        pt("Apps in the summary", "Apps no resumo");
        pt("Break after", "Pausa após");
        pt("%d min", "%d min");
        pt("1 hour", "1 hora");
        pt("Apps for break reminders", "Apps para lembretes de pausa");
        pt("Notifications permission", "Permissão de notificações");
        pt("%s · break reminders", "%s · lembretes de pausa");
        pt("Not allowed", "Não permitido");
        pt("Needed to show break reminders", "Necessário para mostrar os lembretes de pausa");
        pt("Voice notes", "Notas de voz");

        // Badge look (issue 161)
        pt("Badge appearance", "Aparência do indicador");
        pt("Shape and colours", "Formato e cores");
        pt("Preview", "Prévia");
        pt("Shape", "Formato");
        pt("Round", "Redondo");
        pt("Square", "Quadrado");
        pt("Dot colour", "Cor do ponto");
        pt("Colour by number of notifications", "Cor por número de notificações");
        pt("Uses the bubble colour", "Usa a cor do balão");
        pt("Add band", "Adicionar faixa");
        pt("Edit band", "Editar faixa");
        pt("Delete band", "Excluir faixa");
        pt("Notification range", "Intervalo de notificações");
        pt("From", "De");
        pt("To", "Até");
        pt("Follows the previous band (%s)", "Segue a faixa anterior (%s)");
        pt("The next band starts from %d", "A próxima faixa começa em %d");
        pt("End of band", "Fim da faixa");
        pt("Band %s", "Faixa %s");
        pt("All bands", "Todas as faixas");
        pt("The previous band extends to %d", "A faixa anterior vai até %d");
        pt("The previous band becomes “and more”", "A faixa anterior passa a ser “e mais”");
        pt("The only band is kept", "A única faixa é mantida");
        pt("Band colour", "Cor da faixa");
        pt("Green", "Verde");
        pt("Yellow", "Amarelo");
        pt("Orange", "Laranja");
        pt("Light red", "Vermelho-claro");

        // Privacy & permissions
        pt("Permissions", "Permissões");
        pt("Dots, previews, media player and summary", "Pontos, prévias, player de mídia e resumo");
        pt("Agenda and next event", "Compromissos e próximo evento");
        pt("Find contacts in search", "Encontrar contatos na pesquisa");
        pt("Accessibility (Quick Lock and button actions)", "Acessibilidade (Bloqueio rápido e ações do botão)");
        pt("Turns the screen off with a double-tap", "Desliga a tela com um toque duplo");
        pt("Ganimede is a system app", "O Ganimede é um app do sistema");
        pt("Ganimede is an offline launcher. No accounts, ads or analytics. The weather comes from Breezy Weather, and backups stay in your local storage.",
                "O Ganimede é um launcher offline. Sem contas, anúncios nem análises de uso. O clima vem do Breezy Weather, e os backups ficam no armazenamento local.");
        pt("Voice messages played from Ganimede's notifications aren't marked as listened in the original chat.",
                "As mensagens de voz reproduzidas pelas notificações do Ganimede não são marcadas como ouvidas no chat original.");
        pt("Ganimede's app info", "Informações do app Ganimede");
        pt("Allowed", "Permitido");
        pt("Allow", "Permitir");
        pt("Allow it in App info → Permissions", "Permita em Informações do app → Permissões");
        pt("Turn on \"Ganimede\" on the next screen.", "Ative “Ganimede” na próxima tela.");
        pt("Turn on \"%s\" in Accessibility.",
                "Ative “%s” em Acessibilidade.");
        pt("1. Open and turn it on.\n2. If Android blocks it, press OK.\n3. App info → ⋮ (top right) → \"Allow restricted settings\".\n4. Come back and turn it on again.\nAndroid asks this for every app installed from a file instead of a store.",
                "1. Abra e ative.\n2. Se o Android bloquear, toque em OK.\n3. Informações do app → ⋮ (canto superior direito) → “Permitir configurações restritas”.\n4. Volte aqui e ative de novo.\nO Android pede isso para todo app instalado de um arquivo, e não de uma loja.");

        // Hidden apps
        pt("No hidden apps. Long-press an app and choose Hide. Search still finds hidden apps.",
                "Nenhum app oculto. Toque e mantenha pressionado um app e escolha Ocultar. A pesquisa ainda encontra apps ocultos.");

        // Backup & restore
        pt("Saves favourites, folders, names, hidden apps and settings to a file. Widgets and pinned shortcuts must be added again by hand.",
                "Salva favoritos, pastas, nomes, apps ocultos e configurações em um arquivo. Widgets e atalhos fixados precisam ser adicionados de novo manualmente.");
        pt("Create backup", "Criar backup");
        pt("Restore a backup", "Restaurar um backup");
        pt("Replaces your current setup", "Substitui a configuração atual");
        pt("No file picker on this phone", "Este telefone não tem um seletor de arquivos");
        pt("Wait: another operation is in progress", "Aguarde: há outra operação em andamento");
        pt("Backup created", "Backup criado");
        pt("Could not write the backup", "Não foi possível gravar o backup");
        pt("Restore backup?", "Restaurar o backup?");
        pt("This replaces your current setup and can't be undone.", "Isso substitui a configuração atual e não pode ser desfeito.");
        pt("Restore", "Restaurar");
        pt("Backup restored", "Backup restaurado");
        pt("That file isn't a Ganimede backup", "Esse arquivo não é um backup do Ganimede");

        // Language and about
        pt("Phone language", "Idioma do telefone");
        pt("Version %s · GPL-3.0 licence", "Versão %s · licença GPL-3.0");
        pt("A free launcher, without Google, ads or internet.", "Um launcher livre, sem Google, anúncios nem internet.");
        pt("Weather: Breezy Weather.", "Clima: Breezy Weather.");
        pt("Built-in icons: Arcticons by Donnnno and contributors (github.com/Arcticons-Team/Arcticons), CC BY-SA 4.0 (https://creativecommons.org/licenses/by-sa/4.0/), converted and algorithmically restyled.",
                "Ícones integrados: Arcticons, de Donnnno e colaboradores (github.com/Arcticons-Team/Arcticons), CC BY-SA 4.0 (https://creativecommons.org/licenses/by-sa/4.0/), convertidos e redesenhados por algoritmo.");
        pt("Built-in fonts: Roboto, Roboto Mono, Carrois Gothic SC, Bebas Neue, Blackout, Outward Block, Tulpen One and Saira ExtraCondensed ExtraBold, SIL Open Font License 1.1 (https://openfontlicense.org); Electroharmonix by Ray Larabie, CC0 1.0 (https://creativecommons.org/publicdomain/zero/1.0/).",
                "Fontes integradas: Roboto, Roboto Mono, Carrois Gothic SC, Bebas Neue, Blackout, Outward Block, Tulpen One e Saira ExtraCondensed ExtraBold, SIL Open Font License 1.1 (https://openfontlicense.org); Electroharmonix, de Ray Larabie, CC0 1.0 (https://creativecommons.org/publicdomain/zero/1.0/).");

        // Home screen: per-mode positions, edges and sizes
        pt("Date and weather", "Data e clima");
        pt("Next events", "Próximos eventos");
        pt("Background", "Plano de fundo");
        pt("Widgets", "Widgets");
        pt("Move left", "Mover para a esquerda");
        pt("Move right", "Mover para a direita");

        // Home screen: the bricks
        pt("Your Home", "Sua tela inicial");
        pt("What it shows", "O que mostra");
        pt("Behaviour", "Comportamento");
        pt("This phone", "Este telefone");
        pt("Undo", "Desfazer");
        pt("Decrease", "Diminuir");
        pt("Increase", "Aumentar");
        pt("Whole screen", "Tela inteira");
        pt("Screen", "Tela");
        pt("Align", "Alinhar");
        pt("Left", "Esquerda");
        pt("Centre", "Centro");
        pt("Right", "Direita");
        pt("Space between apps", "Espaço entre os apps");
        pt("Drag an item: it snaps to the others. Tap the clock and pull the green dot to resize it.",
                "Arraste um item: ele se encaixa nos outros. Toque no relógio e puxe o ponto verde para redimensioná-lo.");
        pt("Restore position", "Restaurar posição");
        pt("or pull the dot", "ou puxe o ponto");
        pt("Icon · Gestures", "Ícone · Gestos");
        pt("Drag the button or use the arrows.", "Arraste o botão ou use as setas.");
        pt("Height of the column (%)", "Altura da coluna (%)");
        pt("Hand · Status bar · Wallpaper", "Mão · Barra de status · Plano de fundo");
        pt("Style · Align · 24-hour clock", "Estilo · Alinhar · Relógio de 24 horas");
        pt("Date · Weather · Battery", "Data · Clima · Bateria");
        pt("Player · Music apps", "Player · Apps de música");
        pt("Calendar · Background", "Agenda · Plano de fundo");
        pt("Space · Names · Column", "Espaço · Nomes · Coluna");
        pt("Show · Letter colour", "Mostrar · Cor das letras");
        pt("Background · Columns · Rows", "Plano de fundo · Colunas · Linhas");
        pt("Font · Colours · Icons", "Fonte · Cores · Ícones");
        pt("Screen options", "Opções da tela");
        pt("Clock options", "Opções do relógio");
        pt("Date and weather options", "Opções de data e clima");
        pt("Media player options", "Opções do player de mídia");
        pt("Next events options", "Opções dos próximos eventos");
        pt("Apps options", "Opções dos apps");
        pt("Alphabet options", "Opções do alfabeto");
        pt("Folder options", "Opções das pastas");
        pt("Theme options", "Opções dos temas");
        pt("Ganimede button options", "Opções do botão Ganimede");
        pt("Back 10 seconds", "Voltar 10 segundos");
        pt("Forward 10 seconds", "Avançar 10 segundos");
        pt("No more room here, use another folder", "Não há mais espaço aqui, use outra pasta");
        pt("Size", "Tamanho");
        pt("Smaller", "Menor");
        pt("Bigger", "Maior");
        pt("Reset", "Redefinir");
        pt("Undone.", "Desfeito.");
        pt("at the centre", "no centro");
        pt("snapped to", "encaixado em");
        pt("Taken by «%s»: release it and it goes to the nearest free spot.",
                "Ocupado por “%s”: solte e ele vai para o lugar livre mais próximo.");
        pt("Done", "Concluído");
        pt("Screen edge", "Borda da tela");
        pt("Blocked: it would touch «%s». Nothing overlaps.", "Bloqueado: tocaria em “%s”. Nada se sobrepõe.");
    }

    private Pt() {}
}
