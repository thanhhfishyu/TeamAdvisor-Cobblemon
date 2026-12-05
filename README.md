<p align="center"><img src="screenshots/icon.png" alt="Team Advisor" width="160"></p>

# Team Advisor

Team analysis and Pokémon suggestions for **Cobblemon**, with a Vietnamese and English interface.

![Team analysis](screenshots/1-team-analysis.png)

## Features

- **Team analysis**
  - Shared weaknesses (types that hit 2+ of your Pokémon), with who resists or is immune.
  - Offensive coverage: types your moves cannot hit super-effectively yet.
  - Team roles: Sweeper, Wall/Tank, Wallbreaker, Pivot, Lead/Hazard, Revenge Killer, Support.
  - Detected archetype (Hyper Offense, Bulky Offense, Balance, Stall, Weather, Trick Room), or pick
    the one you are aiming for.
  - The three golden rules: type core, physical/special balance, hazard control.
- **Specific Pokémon suggestions** from your own Pokédex (seen and caught), ranked by how well they
  patch shared weaknesses, add coverage and fill missing roles. Every suggestion lists its benefits
  **and its risks** (for example a ×4 weakness). Tags show whether you have seen it, caught it or
  already have it in your PC.
  - Filters: only caught, hide legendary/mythical, hide Ultra Beasts/Paradox.
  - Base stat total is deliberately **not** used for ranking.
  - Battle-only forms (Mega, Gigantamax, Zen Mode…) are never suggested.
- **3D preview** when hovering over a Pokémon name (click to pin, drag to rotate), with types,
  roles, abilities and base stats.
- **Where to catch it**: rarity, biomes, time of day and level range from the server's spawn data.
  This needs Team Advisor on the server too (see below).
- **Opponent tab**: add the opponent's Pokémon to get a matchup table, the most dangerous opponent,
  a suggested lead, who to save for whom, and counters from your Pokédex.
- **Singles and doubles** modes (doubles values Intimidate, Fake Out, Follow Me, Tailwind and similar support).
- **Vietnamese / English** switch inside the window, independent of the game language.

![Suggestions](screenshots/2-suggestions.png)
![Opponent](screenshots/3-opponent.png)

## Download

Get `TeamAdvisor-1.0.0.jar` from the [Releases](../../releases) page (the "Source code" files are not the mod).

## How to open

- Press **U** (can be changed in Controls), or
- click the magnifier button at the bottom-left of Cobblemon's party summary screen.

## Installing

| Where | What you get |
|---|---|
| Client only | Everything except "Where to catch it" |
| Client **and** server | Everything, including catch locations |

The server part only answers spawn lookups when a player hovers a Pokémon; it adds no blocks, items
or world data, so it can be added or removed at any time. Players without the mod can still join.

## Requirements

- Minecraft 1.21.1, Fabric Loader 0.15+
- Fabric API
- Cobblemon 1.8.0 or newer (tested with 1.8.4 and the Cobbleverse modpack)

## Performance

Nothing runs while the window is closed apart from a key check. Analysis runs when the window opens
or the team, mode or filters change; Pokémon data and spawn answers are cached.

## Notes

Results are based on types, base stats, abilities and learnable moves. Real battles also depend on
EVs, IVs, natures, moves, held items and luck, so treat the advice as a starting point.

## Building

```
gradle build
```

The jar is written to `build/libs/`.

## License

MIT, see [LICENSE](LICENSE). Team Advisor is an independent addon and is not affiliated with the
Cobblemon team. Pokémon and all related names are trademarks of Nintendo, Game Freak and The Pokémon Company.
