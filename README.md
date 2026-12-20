# ArsenalCore 3.0

[![Build](https://github.com/buildwithbanerjee/ArsenalCore/actions/workflows/build.yml/badge.svg)](https://github.com/buildwithbanerjee/ArsenalCore/actions/workflows/build.yml)

A custom Paper plugin with **7 legendary weapons** (each with a left-click and a right-click ability), plus
**announcements, events, rewards, admin account control, messages and a scoreboard** – everything is
configured through `.yml` files, no code changes needed.

- **Server:** Paper (or Purpur/Pufferfish) **1.21.1 – 1.21.x**
- **Java:** 21
- **Dependencies:** none (PlaceholderAPI optional)

## New in 3.0 (development)\n\n- **Weapon mastery progression** – every custom weapon tracks its own persistent XP and level for each player.\n- Successful ability use and eligible kills award configurable XP.\n- Mastery levels have configurable XP thresholds and a configurable level cap.\n- `/arsenal mastery` shows your mastery across all weapons; admins can inspect another online player with `/arsenal mastery <player>`.\n- Progress is saved to `plugins/ArsenalCore/data/mastery.yml` and survives restarts.\n\n## Existing 2.0 features

- **Ability ready alerts** – sound + action bar + chat when a long cooldown (like the 30 minute ultimate) is ready again
- **Event boss bar** – live countdown bar at the top of the screen during every event (colour/style per event)
- **Soulbound weapons** – players keep their custom weapons on death; optional "cannot drop" mode
- **Kill counter on weapons** – every weapon tracks its own kills and shows them in its lore
- **Admin weapon menu** – `/arsenal gui` opens a chest menu; click a weapon to get it
- **Crafting recipes** – optional per-weapon recipes in `weapons.yml` with `arsenal.craft.<id>` permissions
- **Discord webhook** – post event start/end (and optionally ultimates) to a Discord channel
- **PlaceholderAPI support** – any PAPI placeholder (money, rank, ...) works in the scoreboard and announcements

---

## Installation

1. Download `ArsenalCore-3.0.0.jar` (or build it, see below).
2. Upload it to the server's `plugins/` folder (Pterodactyl: **File Manager → plugins → Upload**).
3. Restart the server. The folder `plugins/ArsenalCore/` is created with all the config files.
4. Open `plugins/ArsenalCore/accounts.yml` in the panel and put **your own Minecraft name and UUID** in the
   `owner` account (see *Admin accounts* below). Then run `arsenal reload` in the **console**.
5. In game: `/arsenal give <yourname> all` to get all 7 weapons.

---

## How the weapons work

| Click | What it does | Default cooldown |
|---|---|---|
| **Left click** (or hitting a mob/player) | Fast ability | **5 seconds** |
| **Right click** | Big "ultimate" ability | **30 minutes** |

Each ability has its **own** cooldown – using the left click does not block the right click and vice versa.
Cooldowns are shown on the action bar and on the scoreboard, and long cooldowns are **saved through restarts**.
Every cooldown can be per player or **server wide** (`global-cooldown: true`).

### The 7 weapons

| # | Weapon | Left click (5s) | Right click (30m) |
|---|---|---|---|
| 1 | **Lightning Sword** | **Lightning Strike** – lightning hits where you look (up to 40 blocks), damages and burns enemies around it | **Storm Caller** – changes the weather (clear ⇄ thunderstorm) and announces it to the server |
| 2 | **Inferno Blade** | **Fireball** – shoots a fireball that bursts into flames | **Flame Nova** – ring of fire burns and pushes back everyone around you |
| 3 | **Frost Fang** | **Ice Shard** – throws an ice shard that slows and freezes | **Blizzard** – freezes and heavily slows everyone near you |
| 4 | **Shadow Reaper** | **Shadow Step** – teleports you 8 blocks forward (never through walls) | **Shadow Cloak** – invisibility + speed, blinds nearby enemies |
| 5 | **Venom Edge** | **Venom Dart** – fires a poison dart | **Toxic Cloud** – poison cloud for 8s that hurts enemies but not you |
| 6 | **Earthshaker** (axe) | **Shockwave** – knocks back and damages enemies in front of you | **Earthquake** – launches everyone nearby into the air |
| 7 | **Eclipse Scythe** | **Soul Drain** – damages a target and heals you for 50% of it | **Eclipse** – turns day into night (or night into day) + strength & regeneration |

Weapons are unbreakable, glow, and are identified by a hidden tag – renaming them in an anvil does not create
copies with powers, and a normal sword with the same name has no powers.

Abilities respect PvP: if `pvp: false` in `config.yml` or the world has PvP off, they only hit mobs. Ability damage
goes through normal damage events, so region plugins (WorldGuard etc.) can still block it in safe zones.

---

## The config files

All files are in `plugins/ArsenalCore/`. After editing, run `/arsenal reload` (or restart).
Colours: `&a`, `&l`, … and hex colours like `&#FFAA00`.

### `config.yml` – general settings
- PvP on/off for abilities
- Whether hitting with the weapon also triggers the left-click ability
- Stop chests/doors opening when right-clicking with a weapon
- Worlds where weapons are disabled (e.g. `lobby`)
- How often cooldowns are saved
- Soulbound weapons (`keep-on-death`), `prevent-drop`, weapon `kill-counter`
- Ability-ready alerts (`notifications`)
- Discord webhook (`discord.enabled`, `webhook-url`, what to post)

### `weapons.yml` – the 7 weapons
For every weapon: name, material, lore, resource-pack `custom-model-data`, glow, unbreakable, and for each click:
the ability name, **cooldown (seconds)**, global or per-player cooldown, damage, radius, range, effect durations and
levels, sound. You can rename weapons, change their items, turn any weapon off (`enabled: false`) or make copies
using one of the 7 ability types (`LIGHTNING, INFERNO, FROST, SHADOW, VENOM, EARTH, ECLIPSE`).

### `messages.yml` – every text
Prefix, cooldown messages, weather/eclipse broadcasts, command replies, help menu. Set a message to `""` to hide it.

### `announcements.yml` – automatic announcements
- Sent every X seconds (default 5 minutes), in order or random
- Each announcement can have chat lines, a **title/subtitle**, an **action bar** text and a sound
- Optional permission so only some players see it (e.g. VIP adverts)
- Skips when too few players are online
- `/arsenal announce <id>` sends one now, `/arsenal broadcast <message>` sends a one-off message
- Players can mute them with `/arsenal mute`

### `events.yml` – server events
Ready-made events: **Power Hour** (all weapon cooldowns halved), **PvP Frenzy** (speed + strength, most player kills
wins) and **Mob Hunt** (most mob kills wins). Each event has:
- Duration, start/end chat messages and titles
- **Automatic start** every X minutes or at fixed times of day (e.g. `18:00`, `21:00`), with a minimum player count
- `weapon-cooldown-multiplier` (0.5 = half cooldowns during the event)
- Potion effects for everyone while it runs
- **Kill counting** (players, mobs or both) with **top 1/2/3 rewards** and a reward for everyone who took part
- Console commands to run when it starts and ends
- `/arsenal event start <id>`, `/arsenal event stop`, `/arsenal event list`

### `rewards.yml` – reward packs
Each reward pack can give **items**, **custom weapons** and run **console commands** (e.g. `eco give %player% 500`,
`lp user %player% parent add vip`), with a message and an optional server broadcast. Used for:
- `/daily` – daily reward with a 24h cooldown
- First-join starter kit
- Event rewards
- `/arsenal reward give <player|all> <id>`

### `accounts.yml` – admin access (only panel owners can control it)
This decides **who is allowed to use admin commands**:
- Only accounts listed in this file (by UUID) are admins. **Being OP is not enough** (unless `op-bypass: true`).
- The **server console is always allowed**. On Pterodactyl only people with **panel access** can open the console
  or the File Manager, so only they can edit this file or add/remove admins.
- Adding/removing admins (`/arsenal account …`) works **only from the console** – nobody can add themselves in game.
- Roles: `OWNER` (everything), `ADMIN` (give, cooldown, event, reward, announce, reload), `MOD` (event, announce).
  Roles and the console-only list are editable.
- Every admin action is written to `plugins/ArsenalCore/logs/admin-actions.log`.

Console examples:
```
arsenal account add Steve 069a79f4-44e9-4726-a5be-fca90e38aaf5 ADMIN
arsenal account remove Steve
arsenal account list
```
Find a UUID at https://mcuuid.net or in the server's `usercache.json`.

### `scoreboard.yml` – the sidebar board
Title and up to 15 lines with placeholders, updated every second without flicker:
`%player% %online% %max_players% %world% %ping% %health% %kills% %mob_kills% %deaths%`
`%weapon% %left_ability% %right_ability% %left_cooldown% %right_cooldown%`
`%event% %event_time% %event_kills% %daily%`
Players can hide it with `/arsenal board`; it can be turned off per world.

---

## Commands

| Command | Who | What |
|---|---|---|
| `/daily` | everyone | claim the daily reward |
| `/arsenal board` | everyone | show/hide scoreboard |\n| `/arsenal mastery [player]` | everyone; other-player lookup requires admin | view weapon mastery |
| `/arsenal mute` | everyone | mute auto announcements |
| `/arsenal give <player> <weapon\|all> [amount]` | admin | give weapons |
| `/arsenal gui` | admin | weapon menu (click to get) |
| `/arsenal list` | admin | list weapons |
| `/arsenal cooldown reset <player\|all\|global>` | admin | reset cooldowns |
| `/arsenal event <start <id>\|stop [norewards]\|list>` | admin | events |
| `/arsenal reward <give <player\|all> <id>\|list>` | admin | rewards |
| `/arsenal announce <id>` / `broadcast <msg>` | admin | announcements |
| `/arsenal reload` | admin | reload all files |
| `/arsenal account <list\|add\|remove>` | **console only** | manage admins |

Aliases: `/ars`, `/weapons`. Tab completion is included.

## Permissions

| Permission | Default | |
|---|---|---|
| `arsenal.use` | everyone | use weapon abilities |
| `arsenal.weapon.<id>` / `arsenal.weapon.*` | everyone | use a specific weapon (take it away to lock a weapon for a rank) |
| `arsenal.craft.<id>` / `arsenal.craft.*` | everyone | craft a weapon whose recipe is enabled |
| `arsenal.bypass.cooldown` | nobody | ignore cooldowns (testing) |
| `arsenal.admin` | nobody | only used if `require-listed-account: false` |

---

## Building from source

```
mvn package
```
The jar is created in `target/ArsenalCore-3.0.0.jar`.

### Automatic builds (GitHub Actions)

Every push and pull request to `main` is built automatically (`.github/workflows/build.yml`):
the YAML config files are validated, the plugin is compiled with Java 21, and the jar is uploaded as a build
artifact (Actions tab -> latest run -> Artifacts, kept for 30 days).

To publish a release with the jar attached, push a version tag:
```
git tag v2.0.0
git push origin v2.0.0
```

---

Made by [buildwithbanerjee](https://github.com/buildwithbanerjee).
