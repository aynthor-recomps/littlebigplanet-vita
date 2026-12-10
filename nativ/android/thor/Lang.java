package org.projectnativ.thor;

/* The bottom screen's words, in the game's languages: the one chosen in the settings (game_language), English otherwise.
 * The game has each of them in text and in voice; the files come with the European version. */
final class Lang {
    private Lang() {}

    /* the settings' keys (runtime/ui/languages.h), and each language's own name */
    static final String[] KEYS = {"english_us", "french", "german", "italian", "spanish", "portuguese_pt", "dutch", "russian", "polish", "swedish", "danish", "norwegian", "finnish"};
    static final String[] NAMES = {"English", "Français", "Deutsch", "Italiano", "Español", "Português", "Nederlands", "Русский", "Polski", "Svenska", "Dansk", "Norsk", "Suomi"};

    /* the one the game starts in: from the settings' own file, which is there before the game's library has read it */
    static int chosen(android.content.Context c) {
        String k = "";
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(new java.io.File(c.getFilesDir(), "settings.ini")))) {
            for (String l; (l = r.readLine()) != null; ) { int eq = l.indexOf('='); if (eq > 0 && l.substring(0, eq).trim().equals("game_language")) k = l.substring(eq + 1).trim(); }
        } catch (java.io.IOException ignored) {}
        for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equals(k)) return i;
        return 0;
    }

    static final int SETTINGS = 0, SKIP = 1, SKIP_NOTE = 2, FPS = 3, FPS_NOTE = 4, RES = 5, RES_NOTE = 6, L2 = 7, L2_NOTE = 8, SHARP = 9, SHARP_NOTE = 10,
        OFF = 11, SOFT = 12, STRONG = 13, BUZZ = 14, BUZZ_NOTE = 15, VOLUME = 16, VOLUME_NOTE = 17, TO_GAME = 18, PAD = 19,
        HELP_TITLE = 20, HELP1 = 21, HELP2 = 22, HELP3 = 23, HELP4 = 24, GOT_IT = 25, LANGUAGE = 26, LANGUAGE_NOTE = 27, RESTART = 28, BACK = 29, LOSS = 30;

    static String tr(int lang, int what) { return T[what][lang < T[what].length ? lang : 0]; }

    private static final String[][] T = {
        {"Settings", "Réglages", "Einstellungen", "Impostazioni", "Ajustes", "Configurações", "Instellingen", "Настройки", "Ustawienia", "Inställningar", "Indstillinger", "Innstillinger", "Asetukset"},
        {"Skip the talking", "Passer les dialogues", "Dialoge überspringen", "Salta i dialoghi", "Saltar los diálogos", "Pular as falas", "Praatjes overslaan", "Пропускать диалоги", "Pomijaj rozmowy", "Hoppa över pratet", "Spring snakken over", "Hopp over praten", "Ohita puheet"},
        {"Films and cutscenes end by themselves", "Films et scènes se terminent tout seuls", "Filme und Szenen enden von selbst", "Filmati e scene finiscono da soli", "Vídeos y escenas terminan solos", "Filmes e cenas terminam sozinhos", "Filmpjes en scènes stoppen vanzelf", "Ролики и сцены кончаются сами", "Filmy i scenki kończą się same", "Filmer och scener slutar av sig själva", "Film og scener slutter af sig selv", "Filmer og scener slutter av seg selv", "Elokuvat ja kohtaukset päättyvät itsestään"},
        {"Show FPS", "Afficher les FPS", "FPS anzeigen", "Mostra FPS", "Mostrar FPS", "Mostrar FPS", "FPS tonen", "Показывать FPS", "Pokaż FPS", "Visa FPS", "Vis FPS", "Vis FPS", "Näytä FPS"},
        {"On the top screen", "Sur l'écran du haut", "Auf dem oberen Bildschirm", "Sullo schermo in alto", "En la pantalla de arriba", "Na tela de cima", "Op het bovenste scherm", "На верхнем экране", "Na górnym ekranie", "På den övre skärmen", "På den øverste skærm", "På den øvre skjermen", "Ylänäytöllä"},
        {"Resolution", "Résolution", "Auflösung", "Risoluzione", "Resolución", "Resolução", "Resolutie", "Разрешение", "Rozdzielczość", "Upplösning", "Opløsning", "Oppløsning", "Tarkkuus"},
        {"Lower runs faster", "Plus bas, plus rapide", "Niedriger läuft schneller", "Più bassa, più veloce", "Más baja, más rápido", "Menor, mais rápido", "Lager is sneller", "Ниже — быстрее", "Niższa działa szybciej", "Lägre går snabbare", "Lavere kører hurtigere", "Lavere går raskere", "Pienempi on nopeampi"},
        {"L2 rear touch", "Tactile arrière L2", "L2: Rückseite", "Tocco dietro con L2", "Táctil trasero L2", "Toque traseiro L2", "L2: achterkant", "L2: тыльная панель", "L2: tylny panel", "L2: baksidan", "L2: bagsiden", "L2: baksiden", "L2: takapaneeli"},
        {"Hold L2, touch above", "Maintenir L2, toucher en haut", "L2 halten, oben berühren", "Tieni L2, tocca sopra", "Mantén L2 y toca arriba", "Segure L2, toque em cima", "Houd L2, tik bovenaan", "Держите L2, касайтесь сверху", "Trzymaj L2, dotknij góry", "Håll L2, rör ovanför", "Hold L2, rør foroven", "Hold L2, trykk oppe", "Pidä L2, kosketa ylhäällä"},
        {"Sharpness", "Netteté", "Schärfe", "Nitidezza", "Nitidez", "Nitidez", "Scherpte", "Чёткость", "Ostrość", "Skärpa", "Skarphed", "Skarphet", "Terävyys"},
        {"How crisp it looks", "Image plus ou moins nette", "Wie scharf das Bild ist", "Quanto è nitida l'immagine", "Lo nítida que se ve", "Quão nítida é a imagem", "Hoe scherp het beeld is", "Насколько чёткая картинка", "Jak ostry jest obraz", "Hur skarp bilden är", "Hvor skarpt billedet er", "Hvor skarpt bildet er", "Kuinka terävä kuva on"},
        {"Off", "Non", "Aus", "No", "No", "Não", "Uit", "Выкл.", "Wył.", "Av", "Fra", "Av", "Pois"},
        {"Soft", "Douce", "Sanft", "Leggera", "Suave", "Suave", "Zacht", "Мягко", "Lekka", "Mjuk", "Blød", "Myk", "Pehmeä"},
        {"Strong", "Forte", "Stark", "Forte", "Fuerte", "Forte", "Sterk", "Сильно", "Mocna", "Stark", "Stærk", "Sterk", "Vahva"},
        {"Buzz", "Vibration", "Vibration", "Vibrazione", "Vibración", "Vibração", "Trillen", "Вибрация", "Wibracje", "Vibration", "Vibration", "Vibrasjon", "Värinä"},
        {"When you touch the felt", "En touchant le feutre", "Beim Berühren des Filzes", "Quando tocchi il feltro", "Al tocar el fieltro", "Ao tocar no feltro", "Als je het vilt aanraakt", "При касании фетра", "Przy dotknięciu filcu", "När du rör filten", "Når du rører filten", "Når du tar på filten", "Kun kosketat huopaa"},
        {"Volume", "Volume", "Lautstärke", "Volume", "Volumen", "Volume", "Volume", "Громкость", "Głośność", "Volym", "Lydstyrke", "Volum", "Voimakkuus"},
        {"The game's sound", "Le son du jeu", "Der Ton des Spiels", "L'audio del gioco", "El sonido del juego", "O som do jogo", "Het geluid van het spel", "Звук игры", "Dźwięk gry", "Spelets ljud", "Spillets lyd", "Spillets lyd", "Pelin ääni"},
        {"Back to the game", "Retour au jeu", "Zurück zum Spiel", "Torna al gioco", "Volver al juego", "Voltar ao jogo", "Terug naar het spel", "Назад в игру", "Wróć do gry", "Tillbaka till spelet", "Tilbage til spillet", "Tilbake til spillet", "Takaisin peliin"},
        {"rear touch pad", "pavé tactile arrière", "hinteres Touchpad", "touchpad posteriore", "panel táctil trasero", "painel traseiro", "touchpad achterkant", "тыльная панель", "tylny panel dotykowy", "bakre pekplatta", "bageste touchpad", "bakre berøringsflate", "takakosketuslevy"},
        {"Touching the back", "Toucher l'arrière", "Die Rückseite berühren", "Toccare il retro", "Tocar por detrás", "Tocar atrás", "De achterkant aanraken", "Касание сзади", "Dotykanie tyłu", "Röra baksidan", "Røre ved bagsiden", "Ta på baksiden", "Takaosan kosketus"},
        {"This screen is the Vita's rear touch pad:", "Cet écran est le pavé arrière de la Vita :", "Dieser Bildschirm ist das hintere Touchpad der Vita:", "Questo schermo è il touchpad posteriore di Vita:", "Esta pantalla es el panel trasero de la Vita:", "Esta tela é o painel traseiro do Vita:", "Dit scherm is de achterkant van de Vita:", "Этот экран — тыльная панель Vita:", "Ten ekran to tylny panel Vity:", "Den här skärmen är Vitas bakre pekplatta:", "Denne skærm er Vitas bageste touchpad:", "Denne skjermen er Vitas bakre flate:", "Tämä näyttö on Vitan takakosketuslevy:"},
        {"touch the felt to touch the back.", "touchez le feutre pour toucher l'arrière.", "Filz berühren heißt Rückseite berühren.", "tocca il feltro per toccare il retro.", "toca el fieltro para tocar por detrás.", "toque no feltro para tocar atrás.", "raak het vilt aan om de achterkant te raken.", "касайтесь фетра, чтобы коснуться сзади.", "dotknij filcu, aby dotknąć tyłu.", "rör filten för att röra baksidan.", "rør filten for at røre bagsiden.", "ta på filten for å ta på baksiden.", "kosketa huopaa koskettaaksesi taakse."},
        {"Or hold L2 and touch the top screen.", "Ou maintenez L2 et touchez l'écran du haut.", "Oder L2 halten und oben berühren.", "Oppure tieni L2 e tocca lo schermo in alto.", "O mantén L2 y toca la pantalla de arriba.", "Ou segure L2 e toque na tela de cima.", "Of houd L2 vast en tik op het bovenste scherm.", "Или держите L2 и касайтесь верхнего экрана.", "Albo trzymaj L2 i dotknij górnego ekranu.", "Eller håll L2 och rör den övre skärmen.", "Eller hold L2 og rør den øverste skærm.", "Eller hold L2 og ta på den øvre skjermen.", "Tai pidä L2 ja kosketa ylänäyttöä."},
        {"The red cog opens the settings.", "L'engrenage rouge ouvre les réglages.", "Das rote Zahnrad öffnet die Einstellungen.", "L'ingranaggio rosso apre le impostazioni.", "El engranaje rojo abre los ajustes.", "A engrenagem vermelha abre as configurações.", "Het rode tandwiel opent de instellingen.", "Красная шестерёнка открывает настройки.", "Czerwona zębatka otwiera ustawienia.", "Det röda kugghjulet öppnar inställningarna.", "Det røde tandhjul åbner indstillingerne.", "Det røde tannhjulet åpner innstillingene.", "Punainen ratas avaa asetukset."},
        {"Got it", "Compris", "Alles klar", "Ho capito", "Entendido", "Entendi", "Begrepen", "Понятно", "Jasne", "Jag fattar", "Forstået", "Skjønner", "Selvä"},
        {"Language", "Langue", "Sprache", "Lingua", "Idioma", "Idioma", "Taal", "Язык", "Język", "Språk", "Sprog", "Språk", "Kieli"},
        {"Text and voices", "Textes et voix", "Texte und Stimmen", "Testi e voci", "Textos y voces", "Textos e vozes", "Teksten en stemmen", "Текст и голоса", "Teksty i głosy", "Text och röster", "Tekst og stemmer", "Tekst og stemmer", "Tekstit ja äänet"},
        {"Restart now", "Redémarrer", "Neu starten", "Riavvia ora", "Reiniciar", "Reiniciar", "Herstarten", "Перезапуск", "Uruchom ponownie", "Starta om", "Genstart nu", "Start på nytt", "Käynnistä uudelleen"},
        {"Back", "Retour", "Zurück", "Indietro", "Volver", "Voltar", "Terug", "Назад", "Wróć", "Tillbaka", "Tilbage", "Tilbake", "Takaisin"},
        {"The game changes when it restarts. What isn't saved is lost.", "Le jeu change au redémarrage. Ce qui n'est pas sauvegardé est perdu.", "Das Spiel wechselt beim Neustart. Nicht Gespeichertes geht verloren.", "Il gioco cambia al riavvio. Ciò che non è salvato va perso.", "El juego cambia al reiniciar. Lo no guardado se pierde.", "O jogo muda ao reiniciar. O que não foi salvo se perde.", "Het spel wisselt na herstarten. Wat niet bewaard is, gaat verloren.", "Игра сменит язык после перезапуска. Несохранённое пропадёт.", "Gra zmieni język po restarcie. Niezapisane postępy przepadną.", "Spelet byter vid omstart. Det som inte sparats går förlorat.", "Spillet skifter ved genstart. Det, der ikke er gemt, går tabt.", "Spillet bytter ved omstart. Det som ikke er lagret, går tapt.", "Peli vaihtuu uudelleen käynnistettäessä. Tallentamaton katoaa."},
    };
}
