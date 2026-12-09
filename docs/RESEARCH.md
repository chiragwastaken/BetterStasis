# Research notes - BetterStasis 1.7.0 (totem chambers + username allowlist)

How the upstream project is doing, what versions exist, which documentation
was used for each piece of logic, and how the result was tested. Researched
in December 2026.

## 1. Upstream status (web search)

- Repository: https://github.com/ItzJustNett/BetterStasis (5 commits at time of
  research, latest `8fbf8f1 "weeee"`). The GitHub repo contains the full
  source including the pearl-sharing and Vault-economy features, but its
  README/repo tags lag behind: the only GitHub release is `v1.0.0` (26 Nov
  2025, building on commit `a4b9bec`), while `pom.xml` in `main` already
  says `1.5.0` and `plugin.yml` said `1.4.1` (version strings out of sync -
  fixed in this fork).
- Modrinth (https://modrinth.com/plugin/betterstasis): current release
  **1.5.0** (31 May 2026), ~5.1k downloads, MIT. Compatibility listed as
  Minecraft `1.21.x` and `26.1.x`, loaders Bukkit/Folia/Paper/Purpur/Spigot.
  1.5.0 added Vault economy, pearl sharing (`/pearlshare`, `/pearlunshare`,
  `/pearlshared`) and `/pearltoggle`.
- One open upstream issue in the repo at research time:
  "Limelt for Fishin rods" (Jun 2026) - unrelated to this feature.
- The upstream concept (from Modrinth/GitHub + a video): build a stasis
  chamber (bubble column), throw a pearl in, move 2-8 blocks away,
  Shift + Right-Click with a fishing rod to bind, Right-Click (reel) later
  to teleport. The pearl entity is removed on bind and the location is
  stored in the rod's PersistentDataContainer.

## 2. Minecraft / Paper version landscape (web search)

Since March 2026 Minecraft uses year-based versions (26.x). Key facts:

| Minecraft | Paper | Java to run server | Notes |
| --- | --- | --- | --- |
| 1.21 - 1.21.11 | 1.21.x | 21 | 1.21.11 (9 Dec 2025) is the last 1.21 release |
| 26.1 / 26.1.1 / 26.1.2 | 26.1.x | 25 | first year-versioned drop (24 Mar 2026); Paper 26.1.2: support ended Jul 2026 but builds remain |
| 26.2 | 26.2.x | 25 | Chaos Cubed (Jun 2026) |
| 26.3 | 26.3.x | 25 | Wilderness Bound (15 Sep 2026); current latest at research time (build 273) |

Rules that matter for a plugin (Paper docs):
- Server refuses plugins whose `api-version` is newer than the server.
  `api-version: '1.21'` therefore loads on 1.21.x **and** 26.x servers.
- A jar compiled to Java 21 bytecode runs unchanged on a Java 25 runtime.
  The reverse is not true, so compiling with `--release 21` against the
  1.21 API is the widest-compatible choice - as long as every API used
  still exists in 26.x (verified below, section 5).

## 3. Documentation used (Context7 + Paper docs)

Context7 libraries consulted (the same docs Context7 indexes for Paper):
- `papermc/docs` / `websites/papermc_io_paper_dev` via
  https://context7.com/papermc/docs and
  https://context7.com/websites/papermc_io_paper_dev
  (llms.txt exports used to pull the exact pages below)
- `websites/jd_papermc_io_paper` (26.1.2 / 26.2 / 26.3 Javadoc indexes) via
  https://context7.com/websites/jd_papermc_io_paper_26_1_2 etc.

Each logic decision maps to a documented API:

| Logic | API used | Source |
| --- | --- | --- |
| Store chamber + owner on the totem item | `ItemMeta.getPersistentDataContainer()`, `PersistentDataType.DOUBLE/STRING/FLOAT/BYTE`, `NamespacedKey(plugin, ...)` | Paper docs "Persistent data container (PDC)"; Context7: "Create a nested PersistentDataContainer", "Use custom PersistentDataType with get/set/has" |
| Bind on Shift + Right-Click | `PlayerInteractEvent` (`getAction`, `getItem`, `getHand`, `getClickedBlock`), sneaking = shift | Paper/Javadoc `PlayerInteractEvent`; listener registration pattern from Context7 ("Register listener in onEnable()") |
| Aim at chamber block within N blocks | `LivingEntity.getTargetBlockExact(int)` | Paper Javadoc 1.21.10 and 26.3 (present in both) |
| Totem actually popped, and in which hand | `EntityResurrectEvent.getHand()`, `isCancelled()` (event starts cancelled when no totem is equipped) | Context7/Javadoc for `EntityResurrectEvent` on 1.21.x and 26.x: "Called when an entity dies and may have the opportunity to be resurrected. Will be called in a cancelled state if the entity does not have a totem equipped." |
| Teleport after the pop | `Player.teleport(Location, TeleportCause)` deferred 1 tick via `BukkitScheduler.runTaskLater`, so vanilla first applies health/effects and consumes the totem | Paper docs "Teleportation" (teleport vs teleportAsync trade-offs); Context7 scheduler examples (`runTaskTimer`/`getScheduler()` in onEnable) |
| Drop removes binding | `PlayerDropItemEvent.getItemDrop()` mutated in a MONITOR handler (skipped when cancelled) | Javadoc `PlayerDropItemEvent` (1.21.x and 26.x) |
| Someone else picks it up -> strip | `EntityPickupItemEvent.getItem().setItemStack(...)` at HIGH priority | Javadoc `EntityPickupItemEvent` (1.21.x and 26.x) |
| Chest/container transfer -> strip | `InventoryClickEvent` scan one tick later (container moves don't fire pickup events) | Javadoc `InventoryClickEvent` (incl. the warning that inventory-changing calls should be scheduled, not done inside the handler) |
| Lore + glint display | `ItemMeta.setLore`, `setEnchantmentGlintOverride(Boolean)` (no fake enchant needed) | Paper Javadoc `ItemMeta` - verified present in both the 1.21.10 API jar used to compile and the nested 26.3 API jar in the 26.3 server jar |
| Config + permissions | `settings.totem-chamber.*` keys, `betterstasis.totem` permission node, `softdepend: [Vault]` pattern | Paper docs "plugin.yml" fields (Context7: softdepend/api-version/permissions), existing plugin config style |
| plugin.yml versions | `api-version: '1.21'` on 1.21.x and 26.x | Paper docs "plugin.yml": servers with a lower version than the declared api-version refuse to load; declaring the older API is the cross-version choice |

Design decisions worth noting:

- **Bukkit scheduler instead of Paper's entity scheduler** for the deferred
  teleport/scan: `Entity#getScheduler()` is Paper-only API. Using it would
  risk breaking class loading on Spigot. The Bukkit scheduler keeps the
  totem path working on Paper and Spigot alike (the deferred task re-checks
  `isOnline()`/`isDead()`, which covers the retired-entity case).
- **Strict ownership**: pearl rods keep the upstream legacy rule (ownerless
  rod = anyone can use). Totems have no legacy items, so a bound totem only
  ever works for the UUID stored on it. The resurrect-time owner check is
  the last line of defence even if a drop/pickup cleanup is ever bypassed
  (e.g. another plugin moving items).
- **Death drops are not special-cased**: if the owner dies with the totem in
  their backpack (it couldn't pop - not in hand) and recovers it, the
  binding is still theirs; if someone else recovers it, the pickup handler
  strips it. This matches "belongs to me, in my inventory, and is being
  popped -> only then teleport".

## 4. What was changed

Fork: https://github.com/chiragwastaken/BetterStasis (forked from
`ItzJustNett/BetterStasis` with GitHub CLI, account `chiragwastaken`).

- `util/AllowedPlayersUtil.java` (new, 1.7.0) - username allowlist in
  `plugins/BetterStasis/allowed-players.json`, seeded on first start from
  `settings.allowed-players` (default only `chiraggamer`), auto-reloaded
  when the file changes. Gates pearl binding/teleport, totem binding/pop
  teleport, sharing (+ target), and `/pearltoggle`. Fail-closed; can be
  disabled with `settings.allowed-players-enabled: false`.
- `util/TotemDataUtil.java` (new) - PDC storage for totem chamber location +
  owner, mirroring `PearlDataUtil`; `clearBindingIfNotOwner`.
- `handler/TotemBindingHandler.java` (new) - Shift+Right-Click binding:
  chamber = clicked/aimed block top (fallback: player location), optional
  Vault charge via new `EconomyHandler.chargeTotemBinding`.
- `listener/TotemChamberListener.java` (new) - interact binding,
  resurrect teleport (reuses `TeleportHandler.isSafeLocation`, now public),
  drop-unbind, pickup-by-non-owner unbind, inventory-click scan for
  container transfers.
- `config.yml` - `settings.totem-chamber.*`, `economy.totem-binding.cost`.
- `plugin.yml` - version synced to 1.6.0, `betterstasis.totem` permission.
- `pom.xml` - version 1.6.0 (still Java 21 / Paper 1.21.10 API).
- Maven wrapper (`mvnw`), GitHub Actions build workflow, README rewrite.

## 5. Testing

Toolchain installed locally: Temurin JDK 21.0.13 (build), JDK 25.0.5
(26.x servers), Maven 3.9.11.

Server jars downloaded from the PaperMC Fill API and SHA-256 verified:
Paper 1.21.11 build 132, Paper 26.1.2 build 74, Paper 26.3 build 273.

| Test | Server | Result |
| --- | --- | --- |
| `mvn package` baseline (unmodified upstream) | - | BUILD SUCCESS |
| `mvn package` 1.6.0 | - | BUILD SUCCESS, `BetterStasis-1.6.0.jar` |
| Load smoke test (`plugins`, `version`, clean shutdown, no SEVERE/event errors) | Paper 1.21.11 (Java 21) | PASS - enables as v1.6.0 |
| Load smoke test | Paper 26.3 build 273 (Java 25) | PASS - same jar loads via `api-version: '1.21'` |
| API surface check (`javap` on the 26.3 server's nested `paper-api-26.3.build.273-stable.jar`): `ItemMeta.setEnchantmentGlintOverride`, `EntityResurrectEvent.getHand`, `getTargetBlockExact`, `InventoryClickEvent.getCursor`, `Material.getMaxDurability`, `Enchantment.LUCK_OF_THE_SEA`, `ChatColor` | 26.3 API | all present |
| Headless-client gameplay test (mineflayer bots, flat world): bind by Shift+Right-Click aimed at a block -> teleport 150 blocks away -> fatal `/damage` with bound totem in hand -> player ends up exactly at the chamber anchor, totem consumed, success message shown | Paper 1.21.11 | PASS |
| Same: drop the bound totem -> "Totem binding removed" message -> pick it back up -> fatal damage -> normal vanilla pop in place, **no** chamber teleport | Paper 1.21.11 | PASS |
| Same: owner binds, drops it, **Bot2** picks it up, equips, teleports away, fatal damage -> **no** chamber teleport for Bot2 (and owner is not teleported) | Paper 1.21.11 | PASS |
| Full bot suite above | Paper 26.1.2 (Java 25, mineflayer `26.1`) | PASS (all 3 phases) |
| 1.7.0 allowlist: default seed file created with only `chiraggamer` (log line + file content verified) | Paper 1.21.11 and 26.3 | PASS |
| 1.7.0 allowlist: Bot1/Bot2 listed in `allowed-players.json` pass phases A-C unchanged; **Bot3 (not listed)** Shift+Right-Clicks a totem at a chamber block and gets **no binding, no message, totem untouched** (phase D) | Paper 1.21.11 and 26.1.2 | PASS (all 4 phases) |

Not tested end-to-end: 26.2/26.3 with a real client (mineflayer's data only
goes to 26.1) - covered instead by the 26.3 load test + API-surface check.
Off-hand totem binding/popping uses the same event path (`getHand()`),
with the main-hand event taking precedence when totems are held in both
hands. Vault economy paths are disabled by default and were not exercised
with a live Vault/economy plugin; the code paths mirror the existing pearl
economy handlers.
