# BetterStasis

A Minecraft plugin for Paper 1.21+ (and the 26.x releases) that implements
stasis chambers for ender pearls **and** totems of undying.

## Features

### Ender pearl chambers

- **Bind ender pearls to fishing rods** - Shift + Right-Click with a fishing rod to bind the closest ender pearl
- **Teleport on demand** - Right-Click (reel) the bound rod to teleport to the pearl location
- **Server-friendly** - Pearl entities disappear when bound, no performance impact
- **Reusable** - Rods don't break, take damage, or have cooldowns by default
- **No damage** - Teleporting doesn't hurt the player

### Totem chambers (new in 1.6.0)

- **Bind a totem to a chamber** - Build a totem chamber, hold a Totem of Undying, and Shift + Right-Click while aiming at the chamber block (or standing at the chamber). The chamber location and your UUID are stored on that physical totem.
- **Teleport when the totem pops** - Keep the bound totem in your hand. If it pops (saves you from a fatal hit), you teleport to the chamber instead of staying where you were.
- **Owner-only** - Only the player who bound that exact totem can trigger it. If it pops in someone else's hand, nothing happens (and the binding is stripped).
- **Dropping removes it** - Drop the bound totem and the binding is removed immediately. Picking it up again does not restore it - you have to bind it again.
- **Giving it away removes it** - If another player picks the totem up (or takes it from a chest you put it in), the binding is stripped.
- **One totem, one chamber** - A bound totem must pop, be dropped, or be given away before it can be bound to a new chamber.

### Extras (existing features)

- **Pearl sharing** - `/pearlshare <player>`, `/pearlunshare <player>`, `/pearlshared` (permission `betterstasis.share`, default true)
- **Rod info toggle** - `/pearltoggle` shows/hides coordinates and glint on bound rods (permission `betterstasis.toggle`, default true)
- **Optional Vault economy** - Charge for binding/teleporting when Vault is present and `economy.enabled: true`. Works without Vault.

## Who can use stasis? (username allowlist)

By default **only the player `chiraggamer`** can use any stasis feature
(pearl binding/teleport, totem chambers, sharing, `/pearltoggle`). Everyone
else keeps completely vanilla behaviour - rods fish normally, totems pop
normally, nothing teleports.

The list lives in **`plugins/BetterStasis/allowed-players.json`** (created on
first start):

```json
{
  "allowedPlayers": [
    "chiraggamer"
  ]
}
```

- **Add a player:** add their username to the list, e.g.
  `"allowedPlayers": ["chiraggamer", "AnotherPlayer"]`
- **Remove a player:** delete their line from the list.
- Changes apply **automatically** (the file is re-read when it changes) - no
  restart needed. Matching is by username, case-insensitive.
- `settings.allowed-players-enabled: false` in `config.yml` turns the
  allowlist off entirely (escape hatch - everyone can use stasis again).

## Installation

1. Download `BetterStasis-1.7.0.jar` from [Releases](https://github.com/chiragwastaken/BetterStasis/releases)
2. Place the jar in your server's `plugins/` folder
3. Restart the server (first start creates `allowed-players.json` with `chiraggamer`)
4. Optional: edit `plugins/BetterStasis/config.yml` and restart (or use `/reload` - not recommended)

### Requirements & compatibility

One jar works across server versions - it is compiled to Java 21 bytecode
against the Paper 1.21 API (`api-version: '1.21'`) and only uses Bukkit/Paper
APIs that still exist in the 26.x API. The server's Java version is the only
difference:

| Server | Java needed to run the server | Plugin jar |
| --- | --- | --- |
| Paper 1.21.0 - 1.21.11 | 21 | `BetterStasis-1.7.0.jar` |
| Paper 26.1.x - 26.3.x | 25 | same jar (Java 21 bytecode runs on Java 25) |
| Purpur (Paper fork) | as above | same jar |

Tested by the maintainer of this fork: full gameplay tests (mineflayer bots)
on Paper **1.21.11** and Paper **26.1.2**, load tests on Paper **26.3**, and
API-surface checks against the 26.3 API jar. See `docs/RESEARCH.md`.

## How to Use

### Ender pearl chamber

1. **Build a pearl stasis chamber** and throw an ender pearl into it.
2. **Move 2-8 blocks away, then Shift + Right-Click** with a fishing rod to bind the pearl.
   - The pearl entity disappears.
   - By default the rod looks vanilla. Set `show-information: true` (or `/pearltoggle`) to see coordinates/glint.
3. **Right-Click (reel)** the bound rod any time to teleport to the pearl location.
   - `clear-after-teleport: true` clears the binding after each use (default).
   - `use-durability: true` makes the rod take damage when teleporting.

### Totem chamber

1. **Build a totem chamber** - any small structure/pad. The block you aim at becomes the chamber (you teleport onto its top face). For example a marked pad with walls around it.
2. **Hold a Totem of Undying and Shift + Right-Click:**
   - Aim at the chamber block from within `search-radius` blocks (default 8), **or**
   - Shift + Right-Click the sky while standing at the chamber to bind it to where you stand.
   - You get a chat confirmation with the chamber coordinates. With
     `settings.totem-chamber.show-information: true` the totem also gets lore + glint.
3. **Keep that totem in your hand** (main hand or off hand) and go about your adventure.
4. **When that totem pops**, you are teleported to the chamber and the totem is consumed (normal vanilla behaviour).

Rules that remove (or never grant) the ability - exactly like a physical key:

- **Drop it** -> binding removed, even if you pick it back up.
- **Give it to someone else** (they pick it up / take it from a container) -> binding removed.
- **It pops in someone else's hand** -> only a normal vanilla totem pop; no chamber teleport for anyone.
- **It sits in a chest / your inventory (not in hand)** -> it cannot pop (vanilla rule), so it just waits there; binding is kept, like a bound rod in a chest.
- **Destination became unsafe** (e.g. you built blocks over the chamber pad) -> teleport is cancelled if `cancel-if-unsafe: true`; the totem still saves you in place.
- **Move the chamber?** Drop the totem to unbind it, then Shift + Right-Click to bind it at the new chamber.

Permissions: `betterstasis.totem` (default: true) controls both binding and
the chamber teleport. On top of permissions, the username allowlist
(above) decides who may use stasis features at all.

## Configuration

Edit `plugins/BetterStasis/config.yml`:

```yaml
settings:
  allowed-players-enabled: true   # Only usernames in allowed-players.json may use stasis
  allowed-players:                # Seeds allowed-players.json on first start only
    - chiraggamer

  search-radius: 8.0          # Pearl binding search radius
  min-pearl-distance: 2.0     # Min distance to a pearl when binding

  totem-chamber:
    enabled: true             # Enable totem chambers
    search-radius: 8.0        # Max distance to the aimed chamber block
    show-information: false   # Show chamber coords/glint on bound totems

  feedback:
    particles: true
    sounds: true
    messages: true

  rod-appearance:
    show-information: false   # Show coordinates and glow on bound rods
    use-durability: false     # Rod takes damage when teleporting

  teleport:
    check-safe-location: true
    prevent-suffocation: true
    cancel-if-unsafe: true

  player-binding:
    clear-after-teleport: true    # Clear a PEARL binding after use (totems are consumed on pop)

  pearl-sharing:
    max-shared-players: 5
```

## Building from source

Requires JDK 21+ (the plugin targets Java 21 bytecode) and Maven, or use the
included wrapper:

```bash
./mvnw clean package
# or on Windows:
mvnw.cmd clean package
```

Output: `target/BetterStasis-1.7.0.jar`. GitHub Actions also builds it on
every push to `main` and on tags.

## Technical Details

- **Platform**: Paper/Purpur 1.21.x and 26.x (Bukkit API compatible code paths)
- **Java**: compiled for Java 21; runs on Java 21 (1.21.x servers) and Java 25 (26.x servers)
- **Storage**: PersistentDataContainer on the item itself (survives restarts and chest storage)
- **Totem trigger**: `EntityResurrectEvent` - only the hand reported by the event is checked, and the owner stored on the totem must match the player
- **Performance**: Event-driven, no ticking tasks, near-zero idle overhead
- **Compatibility**: Works across 1.21.x and 26.x from the same jar - see the table above

Research notes (web search, Context7/Paper docs, version history, and the
test matrix) are in [docs/RESEARCH.md](docs/RESEARCH.md).

## Support

Upstream project: https://github.com/ItzJustNett/BetterStasis
This fork (totem chambers): https://github.com/chiragwastaken/BetterStasis

Report issues on the fork's Issues tab.
