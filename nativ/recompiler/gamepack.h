/* what the app and the game's code (made on the player's computer) agree on: a change to either side of rt.h's interface
 * bumps it, and a pack made for another is refused instead of crashing */
#define RECOMP_PACK_ABI 2   /* 2 (1.5): LittleBigPlanet's level-unlock hook (lbp_unlock); a game converted before has to be again */
