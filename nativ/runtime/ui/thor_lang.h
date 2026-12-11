/* The AYN Thor layer's words over the game's picture, in the language the game runs in (SCE_SYSTEM_PARAM_LANG_*, languages.h's
 * order), English otherwise: the loading picture's lines (craft_load.h) and the pause banner. The bottom screen's own are in
 * android/thor/Lang.java. */
#pragma once
#include <cstdint>
extern "C" uint32_t game_system_language(void);   /* (apputil.c) */
namespace thorlang {
enum { SAYS = 7, PAUSED = 7, RESUME = 8, N = 9 };
/* the language's row below: English 0 */
inline int index(void) {
	static const int ids[] = {1, 2, 3, 4, 5, 6, 7, 8, 12, 13, 14, 15, 16};
	static int at = -1;
	if (at < 0) { at = 0; const int id = (int)game_system_language(); for (int i = 0; i < (int)(sizeof ids / sizeof *ids); i++) if (ids[i] == id) at = i; }
	return at;
}
inline const char *tr(int what) {
	static const struct { int id; const char *t[N]; } L[] = {
		{1, {"Cutting out the cardboard", "Threading the needle", "Fluffing up the clouds", "Hanging the stars", "Sewing on the buttons", "Gluing down the hills", "Looking for the scissors", "PAUSED", "Close the menu on the lower screen to go on"}},
		{2, {"On découpe le carton", "On enfile l'aiguille", "On gonfle les nuages", "On accroche les étoiles", "On coud les boutons", "On colle les collines", "Où sont les ciseaux ?", "PAUSE", "Fermez le menu de l'écran du bas pour continuer"}},
		{3, {"Recortando el cartón", "Enhebrando la aguja", "Ahuecando las nubes", "Colgando las estrellas", "Cosiendo los botones", "Pegando las colinas", "Buscando las tijeras", "PAUSA", "Cierra el menú de la pantalla de abajo para seguir"}},
		{4, {"Pappe wird geschnitten", "Faden wird eingefädelt", "Wolken werden aufgeplustert", "Sterne werden aufgehängt", "Knöpfe werden angenäht", "Hügel werden aufgeklebt", "Wo ist die Schere?", "PAUSE", "Zum Weiterspielen das Menü unten schließen"}},
		{5, {"Ritagliamo il cartone", "Infiliamo l'ago", "Gonfiamo le nuvole", "Appendiamo le stelle", "Cuciamo i bottoni", "Incolliamo le colline", "Cerchiamo le forbici", "PAUSA", "Chiudi il menu sullo schermo in basso per continuare"}},
		{6, {"Karton uitknippen", "Draad in de naald", "Wolken opschudden", "Sterren ophangen", "Knopen aannaaien", "Heuvels vastlijmen", "Waar is de schaar?", "PAUZE", "Sluit het menu op het onderste scherm om door te gaan"}},
		{7, {"Recortando o papelão", "Passando a linha na agulha", "Afofando as nuvens", "Pendurando as estrelas", "Costurando os botões", "Colando os morros", "Procurando a tesoura", "PAUSA", "Feche o menu na tela de baixo para continuar"}},
		{8, {"Вырезаем картон", "Вдеваем нитку", "Взбиваем облака", "Вешаем звёзды", "Пришиваем пуговицы", "Приклеиваем холмы", "Ищем ножницы", "ПАУЗА", "Закройте меню на нижнем экране, чтобы продолжить"}},
		{12, {"Leikataan pahvia", "Pujotetaan lankaa", "Pöyhitään pilviä", "Ripustetaan tähtiä", "Ommellaan nappeja", "Liimataan kukkuloita", "Missä sakset ovat?", "TAUKO", "Jatka sulkemalla alanäytön valikko"}},
		{13, {"Klipper ut kartongen", "Trär nålen", "Fluffar upp molnen", "Hänger upp stjärnorna", "Syr fast knapparna", "Limmar fast kullarna", "Letar efter saxen", "PAUS", "Stäng menyn på den nedre skärmen för att fortsätta"}},
		{14, {"Klipper pappet ud", "Træder nålen", "Ryster skyerne", "Hænger stjernerne op", "Syr knapperne på", "Limer bakkerne fast", "Leder efter saksen", "PAUSE", "Luk menuen på den nederste skærm for at fortsætte"}},
		{15, {"Klipper ut pappen", "Træ i nåla", "Rister skyene", "Henger opp stjernene", "Syr på knappene", "Limer fast åsene", "Leter etter saksa", "PAUSE", "Lukk menyen på den nedre skjermen for å fortsette"}},
		{16, {"Wycinamy karton", "Nawlekamy igłę", "Spulchniamy chmury", "Wieszamy gwiazdy", "Przyszywamy guziki", "Przyklejamy pagórki", "Szukamy nożyczek", "PAUZA", "Zamknij menu na dolnym ekranie, aby grać dalej"}},
	};
	return L[index()].t[what];
}
}
