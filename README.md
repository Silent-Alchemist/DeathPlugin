# DeathPlugin

DeathPlugin adds a configurable currency system for Paper-compatible Minecraft servers. Its default currency name is **essence**. Player balances and reward cooldowns are stored in MySQL.

## Features

- Daily join rewards, optionally delayed until the player has remained online for a configured consecutive number of minutes.
- Optional playtime rewards at configurable milestones. Playtime and milestone rewards reset by the server's local calendar day.
- Optional NuVotifier vote rewards, with cooldowns tracked separately for each player and vote service/site.
- Player balance lookup, including offline players who have joined before, and player-to-player transfers.
- Configurable exchange shop for buying and selling registered items.
- Death penalties managed by the plugin, with configurable temporary or permanent bans.
- Reviving players who are currently banned by DeathPlugin, for a currency cost paid by the player running `/revive`.
- Permission-gated admin commands for balance management, exchange management, and unbanning.

## Requirements and compatibility

- **Server:** Paper is the build target. Paper-compatible forks may work, but other server implementations and future versions have not all been tested.
- **Minecraft:** Built against Paper API 1.21. The plugin declares API version 1.21; compatibility with later releases (including 26.x) is not guaranteed without testing on those servers.
- **Java:** Compiled for Java 21. Use a Java runtime supported by your Minecraft server version; newer Minecraft releases may require a newer Java runtime.
- **Database:** A MySQL server and an already-created database. Configure the connection in `config.yml`; the plugin creates its tables and adds its playtime/vote data tables on startup.
- **Voting:** NuVotifier (registered plugin name `Votifier`) is optional and must be installed and configured to deliver vote events.

## Installation

1. Create a MySQL database and a database user with permission to create and update tables.
2. Build the plugin with Java 21 and Maven:

   ```sh
   mvn package
   ```

3. Copy `target/DeathPlugin-2.0.0.jar` to the server's `plugins` directory.
4. Start the server once, then edit `plugins/DeathPlugin/config.yml` and configure the `SQL` connection.
5. Restart the server to apply configuration changes. Install and configure NuVotifier as well if vote rewards are enabled.

## Commands

| Command | Description |
| --- | --- |
| `/deathmoney` or `/essence` | Check your balance. |
| `/deathmoney <player>` or `/essence <player>` | Check a previously-seen player's balance, including while they are offline. |
| `/deathmoneysend <player> <amount>` or `/essencesend <player> <amount>` | Send a positive amount of currency to another player. |
| `/revive <player>` | Pay the configured cost from your own balance to lift an active DeathPlugin ban. |
| `/exchange` | Sell the registered item stack in your main hand. |
| `/exchange <item> <amount>` | Buy a registered item. |
| `/exchangelist` | Browse exchange items and unit prices in a paginated, read-only GUI (console output remains a text list). |
| `/deathplugin balance <set\|add\|take> <player> <amount>` | Set, add to, or deduct from a player's balance. |
| `/deathplugin exchange add <name> <value>` | Register the item in your main hand. |
| `/deathplugin exchange set <name> <value>` | Change an item's exchange value. |
| `/deathplugin exchange replace <name> <value>` | Replace an item's definition with the item in your main hand and set its value. |
| `/deathplugin exchange remove <name>` | Remove an item from the exchange. |
| `/deathplugin unban <player>` | Remove a server name ban and clear DeathPlugin's ban record, if present. |

`/deathplugin` can also be shortened to `/dp`. Balance, exchange-management, and unban actions require their corresponding admin permissions. Admin commands can be run from the console, except adding or replacing an exchange item, which requires a player holding the item.

## Permissions

| Permission | Default | Grants |
| --- | --- | --- |
| `deathplugin.admin` | Operators | All DeathPlugin admin permissions below. |
| `deathplugin.admin.balance` | Operators | Set, add, and take player balances. |
| `deathplugin.admin.exchange` | Operators | Add, edit, replace, and remove exchange items. |
| `deathplugin.admin.unban` | Operators | Manually override server bans. |

## Configuration

The generated `plugins/DeathPlugin/config.yml` contains:

- `SQL`: MySQL URL, username, and password. The database named in the URL must already exist.
- `Currency.name`: The display name used for the currency. Defaults to `essence`; messages can use `%currency%` to insert it.
- `Money`: Daily join reward, vote reward, death penalty, revive cost, and whether death removes the entire balance. `loseAll` defaults to `false`.
- `Features.voting.enabled`: Enable vote rewards. `cooldown` is the fallback duration; `siteCooldowns` can override it for each NuVotifier service name. Cooldowns are per player **and** per service. Set a cooldown to `0` to reward every delivered vote for that service.
- `Features.dailyJoin.enabled`: Enable daily join rewards. `minimumConsecutiveMinutes` sets how long a player must remain online after joining; `0` grants the reward immediately. Leaving before the requirement is met cancels the pending reward.
- `Features.playtime.enabled`: Enable daily playtime milestones. Each `minutes` threshold awards its configured `amount` once per calendar day. For example, the default milestones award 1 at 15, 30, and 45 minutes and 3 at 60 minutes (6 total by one hour).
- `Features.revive.enabled` and `Features.exchange.enabled`: Enable or disable those player systems.
- `DeathPenalty.banDuration`: Ban duration such as `30m`, `24h`, or `7d`; use `0` or `permanent` for a permanent ban.
- `Messages`: Player-facing messages and placeholders, including `%money%`, `%player%`, `%amount%`, and `%item%` where applicable.

DeathPlugin ban screens use a dark aqua plugin name, a red heading and a light-red reason. `Messages.ban` supports Minecraft's `&` color and formatting codes, such as `&c` for light red. Existing DeathPlugin bans receive the same formatting on reconnect; other bans are unchanged.

Existing configurations are migrated on startup: old currency wording in player-facing messages (including the playtime message) is replaced with the configured currency name, and legacy playtime milestone `vigor` values are renamed to `amount`. Command aliases (`/essence` and `/essencesend`) are fixed names and do not change with `Currency.name`.

Vote service names must match the names NuVotifier sends; configured site names are matched without regard to case. A vote is rewarded when NuVotifier delivers its event to the server—the plugin does not independently verify votes with voting websites. Server owners should check their existing config before changing it: starting the plugin creates the config, but does not overwrite an existing one. In particular, existing configurations that have `Money.loseAll: true` must be changed manually to `false` to use the new default behavior.

Exchange item definitions are saved in `plugins/DeathPlugin/items.yml` and can be managed with the admin exchange subcommands.
