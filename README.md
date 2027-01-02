# TeamTP

Randomly balance online players into configurable LuckPerms teams, save a destination for
each team and teleport them through a bounded asynchronous queue. Four teams are in the config by default.

## Commands

| Command | Action |
| --- | --- |
| `/team distribute` | Randomize and balance eligible online players across all configured teams |
| `/team set <player> <team>` | Put one online player in a team |
| `/team remove <player>` | Take an online player out of their team |
| `/team clear` | Take everyone out of their team, also offline players (asks you to add `confirm`) |
| `/team setspawn <team>` | Save your world, exact position, yaw and pitch |
| `/team setspawn <team> <world> <x> <y> <z> [yaw pitch]` | Set a destination from console or in game (the world must be loaded) |
| `/team tp <team>` | Teleport one team's eligible online players |
| `/team tp all` | Teleport every assigned eligible online player |
| `/team tphere <team\|all>` | Bring eligible team players to your current position without changing saved spawns |
| `/team tphere <team\|all> <world> <x> <y> <z> [yaw pitch]` | Teleport teams to temporary coordinates without changing saved spawns |
| `/team tp <team\|all> <world> <x> <y> <z> [yaw pitch]` | Also teleport teams to temporary coordinates without changing saved spawns |
| `/team list` | Show online team counts, groups, destinations and invalid membership count |
| `/team list <team>` | Show who is online in one team |
| `/team status` | Show queued, in-flight, completed, failed and cancelled work |
| `/team cancel` | Stop queued work (already-started requests can still complete) |
| `/team reload` | Validate settings and spawns, initialize groups, then apply the configuration |

All commands require `team.admin` (operators have it by default). Use `/teamtp` if `/team` conflicts with another command. Console must supply coordinates for temporary teleports.

## Settings

Run `/team reload` after changing `config.yml`.

- `distribution.assign-on-join` (default `false`): players who join without a team get the one with the fewest online players.
- `pvp.friendly-fire` (default `true`): set to `false` so players of the same team can't hurt each other with hits, projectiles, potions, TNT or end crystals.
- `respawn.at-team-spawn` (default `true`): players respawn at their team's spawn after death, if one is set.

Safe landings accept full blocks, including glass, leaves and upper slabs, and ignore short grass, ferns and flowers.
