# Ad Astra Flight Expansion

An unofficial add-on for [Ad Astra](https://www.curseforge.com/minecraft/mc-mods/ad-astra) by Terrarium (Minecraft 1.20.1, Forge 47, Ad Astra 1.15.21 and later). Not affiliated with Ad Astra.

Ad Astra has an item tag for its jet suit, `ad_astra:jet_suit_items`, but only the jet suit's own chestplate can fly: the flight is code in that item. This mod makes the tag mean what it says. **Any armour in `ad_astra:jet_suit_items` flies like the jet suit.**

The same goes for oxygen: only Ad Astra's own suits have a tank. Since 2.0.0, **any chestplate can get an oxygen tank, energy, or both** in the server config, and then works like a real Ad Astra suit. Without energy, flying uses the chestplate's durability.

## Using it

1. Put the armour in Ad Astra's tag with a datapack (or KubeJS). Add to Ad Astra's own list, don't replace it:

   `data/ad_astra/tags/items/jet_suit_items.json`
   ```json
   {
     "replace": false,
     "values": ["mymod:helmet", "mymod:chestplate", "mymod:leggings", "mymod:boots"]
   }
   ```
2. Wear the full set. The controls are Ad Astra's own:
   - **Toggle Suit Flight** (V by default, under Ad Astra in Controls) turns flight on and off, with Ad Astra's "Suit flight enabled/disabled" message.
   - **Hold jump** to hover upwards.
   - **Hold jump and sprint** to fly where you look; you glide like an elytra.

Install it on **both the client and the server**: the client moves the player and draws the bars, and the server keeps fall damage off, keeps the glide going and uses up the oxygen, energy or durability.

## Oxygen tanks and energy

In `serverconfig/adastraflightexpansion-server.toml` (in each world; copy it to `defaultconfigs/` for new worlds), list the chestplates. The list is empty by default, and then nothing changes.

```toml
chestplates = [
  "trol_armor:mk_1_chestplate oxygen=3000",
  "trol_armor:lowexo_chestplate oxygen=6000 energy=2000000 hover=50 full=100",
  "trol_armor:exo_chestplate oxygen=9000 energy=4000000"
]
```

| Part | Meaning |
|---|---|
| `oxygen` | Tank size in mB. 1 mB lasts 12 ticks, so 1000 mB is 10 minutes. |
| `energy` | Battery size in FE. |
| `hover`, `full` | FE used each tick while hovering, and while flying or gliding. 50 and 100, the jet suit's, when left out. |

Leave out what a chestplate shouldn't have. Restart the world or server after editing (see Editing while the server runs). The log lists what each chestplate got, and warns about mistakes and missing tags.

**The tags still decide what a set can do:**

- To breathe on planets, the full set must be in `ad_astra:space_suit_items` (everything in `ad_astra:jet_suit_items` is).
- To fly, the full set must be in `ad_astra:jet_suit_items`.
- Take the armour out of `ad_astra:oxygen_supplying_armor` and `ad_astra:space_resistant_armor`: a full set in either never runs out of air on planets, whatever is in the tank.

**Oxygen** follows the rules of Ad Astra's space suit:

- 1 mB every 12 ticks where there is no air. Underwater too, where each mB also refills the air bar; on a planet without air, being underwater uses both. None in creative or spectator.
- Underwater the chestplate alone is enough. On planets it takes the full set, but the chestplate uses oxygen either way.
- An empty tank means you suffocate or drown as usual. Like the suit, it stops working with the last 1 mB still in it.
- New chestplates start empty. Ad Astra's oxygen loader and gas tanks fill them, and so does any machine that fills items (Forge's fluid item capability). Only fluids in `ad_astra:oxygen` go in; they come out as Ad Astra's oxygen.

**Energy:**

- A listed chestplate with energy flies on it and loses no durability from flying. At 0 FE flight stops; the armour protects as before.
- Any Forge Energy charger fills it, at up to 1000 FE a tick, like the jet suit.

**Display:** Ad Astra's own oxygen and energy bars (at the places set in Ad Astra's client config), and its oxygen and energy lines in the tooltip. The bars show with the full set on, as Ad Astra's do; the oxygen bar also shows underwater with the chestplate alone.

The amounts are stored on the item, so they survive relogging, death and upgrades that keep the item's data. If you make a tank smaller, it holds no more than the new size.

### Ad Astra's own suits

`ad_astra:space_suit`, `ad_astra:netherite_space_suit` and `ad_astra:jet_suit` can be listed too, to change their numbers. They keep Ad Astra's own tank, energy, bars and rules; what an entry leaves out (or sets to 0) stays Ad Astra's. The jet suit can't use more than 1024 FE a tick. Unlisted suits are untouched.

### Editing while the server runs

Forge reads the file again when it changes, and this mod then sends the new list to every player. But Forge can miss a save, so a restart is the sure way. Ad Astra's own suits that are already loaded take on new numbers after a relog.

## Fuel without energy: the chestplate's durability

For chestplates that aren't given energy:

- 1 durability for every second (20 ticks) of flight, hovering or gliding, counted once when both happen in the same tick. The jet suit's own glide wears its chestplate at that rate too.
- Flight stops when **1 durability** is left, like the elytra, so flying never breaks the chestplate. Repair it to fly again.
- No wear in creative. A chestplate that can't take damage (unbreakable, or no durability) flies for free.
- Unbreaking works on it, as on the elytra.
- In the same server config:
  - `durabilityPerSecond` (default 1, 0 to 1000): durability lost per second of flight. 0 makes flight free.

For scale: a chestplate with 560 durability gives about 9 minutes of flight between repairs. Ad Astra's jet suit (1,000,000 FE) gives about 17 minutes of hover or 8 of full flight.

## How it behaves, exactly

The rules are the jet suit's (`JetSuitItem` in Ad Astra 1.15.21); the movement is the jet suit's own code, called on Ad Astra's jet suit item, so the physics are the same to the last decimal (checked tick by tick, see Verifying).

- **Thrust** needs: the chestplate in the tag, every armour slot in the tag (the full set), Ad Astra's suit flight toggled on, jump held, no creative flight, the chestplate not on cooldown, and fuel: energy left, or more than 1 durability for a chestplate without energy (or creative). Sprint held: fly along the look direction (capped at Ad Astra's top speed) and start gliding; otherwise push upwards. Both cut fall distance, so a landing under thrust doesn't hurt.
- **Glide** (the elytra state) needs: the chestplate in the tag, toggle on, jump and sprint held, and fuel. Like the jet suit's chestplate, this doesn't check the other slots: a tagged chestplate worn with other armour can still glide like an elytra when you jump off something holding jump and sprint, but it gives no thrust.
- **Flames** under the feet while you thrust, seen by you (Ad Astra draws the jet suit's flames from its own suit model). Ad Astra's jet suit flames show the same way on servers: only for your own player.
- **Ad Astra's own jet suit is untouched** unless it's listed in the config. A jet suit chestplate (`JetSuitItem`) is left to Ad Astra: energy, wear, flames and all. A real jet suit chestplate worn with other tagged pieces already flew before this mod (Ad Astra's own code).
- If Ad Astra's jet suit isn't registered, or a future Ad Astra changes its flight methods, the mod logs it and does nothing.
- **With ParCool:** ParCool's in-air dive doesn't start while you glide (see ParCool below).

## ParCool

ParCool (3.4.3.3 checked) starts its in-air dive when you are falling with jump held for 10 ticks, and stops it whenever you are gliding. Jet flight glides with jump held, so flying downward the dive started and stopped every other tick, and the player's pose and body angle flickered between the dive and the glide (an elytra glide with jump held, and Ad Astra's own jet suit, did the same). This mod cancels the dive's start while the player is gliding, through ParCool's own `ParCoolActionEvent.TryToStart` event (no mixin into ParCool). The dive could never last while gliding, so nothing else about it changes; ParCool's other actions are untouched. Registered only when ParCool is installed, logged at startup: `ParCool found: its dive no longer starts while gliding`.

## What the tag also does in Ad Astra (side effects)

Putting armour in `ad_astra:jet_suit_items` also puts it in `ad_astra:space_suit_items` (Ad Astra's tag includes the jet suit tag). In Ad Astra 1.15.21 that means:

- **No kick for flying:** Ad Astra resets the server's "flying is not enabled" counter for players off the ground in a full space suit set, so flying with `allow-flight=false` is fine. This mod relies on it.
- Ad Astra's own temperature system treats the set as freeze resistant (`freeze_resistant_armor` includes the space suits).
- The Sulfur Creeper's oxygen drain and other full-set checks count the set. The creeper takes oxygen from listed chestplates too.
- Ad Astra's suit textures check its own item classes, so other armour keeps its look.
- Ad Astra's Toggle Suit Flight key and key syncing work for any chestplate in the tag; this mod adds no keys.

## How it works

Mixins, all optional (`required: false`, `defaultRequire: 0`), each logged at startup: `Patched <Class>: N of M changes applied.`

| Class | Change |
|---|---|
| `Inventory.tick` | At the end (where Ad Astra's chestplates run theirs from `inventoryTick`), uses a listed chestplate's oxygen, then applies the jet suit's rules and calls Ad Astra's `fullFlight` or `upwardsFlight` on its jet suit item, through an `@Invoker` on `JetSuitItem`. Server side it uses the tick's energy or counts it towards wear; client side it draws the flames. |
| `LivingEntity.updateFallFlying` | `@ModifyExpressionValue` on Forge's `ItemStack.canElytraFly` and `elytraFlightTick`: when the chestplate says no, the jet suit's glide rule can say yes, and the glide tick uses its fuel on the server. |
| `Player.tryToStartFallFlying` | The same on `canElytraFly`, so the server and single player can start the glide. |
| `LocalPlayer.aiStep` (client) | The same on `canElytraFly`, so the client starts the glide when jump is pressed in the air. |
| `SpaceSuitItem` (Ad Astra) | `getOxygenAmount` counts a listed chestplate's tank, so Ad Astra's own suffocation check accepts it. The tank size comes from the config for a listed Ad Astra suit. |
| `NetheriteSpaceSuitItem`, `JetSuitItem` (Ad Astra) | The config's tank size, battery size and energy use for a listed Ad Astra suit. |

The tank and battery are Forge's `FLUID_HANDLER_ITEM` and `ENERGY` capabilities, which is what Ad Astra's machines (through Botarium) and other mods' look for. Stacks can exist before the config has loaded, so every item worn on the chest gets a provider that answers only while its item is listed, and sizes are read from the config each time. The amounts are in the stack's own data under `adastraflightexpansion` (`Oxygen`, `Energy`). The server sends players its list when they join and when the file is read again; a client or server without that channel (1.x) can still connect.

The elytra hooks only add a "yes" when the item said "no", so they chain with other mods' changes at the same spots (in ABZA: Fabric API's elytra events through Sinytra Connector, Lithium's elytra check, ParCool and Expandability). Forge 47 doesn't ship MixinExtras, so MixinExtras 0.4.1 (MIT, by LlamaLad7) is packed inside the jar with Forge's Jar-in-Jar; Forge loads the newest copy any mod brings.

## Building

Needs JDK 17 and the jars this is compiled against in `libs/` (not in the repo): `ad_astra-forge-1.20.1-1.15.21.jar`, `botarium-forge-1.20.1-2.3.4.jar`, `resourcefullib-forge-1.20.1-2.1.29.jar`, `resourcefulconfig-forge-1.20.1-2.1.3.jar`, and `ParCool-1.20.1-3.4.3.3.jar` (compiled against only; ParCool stays optional).

```bash
./gradlew build
```

The mod is `build/libs/adastraflightexpansion-2.0.0.jar` (the `-slim` jar lacks MixinExtras; don't ship it).

## Verifying

`src/verify` is dev-only and never shipped. It puts vanilla iron armour in the jet suit tag for the dev runs, so `./gradlew runClient` gives a client with flying iron armour, and `./gradlew runServer` a server in `run/server` (connect the dev client to `localhost`).

```bash
./gradlew runServer -Pverify
```

starts the dev server, runs 99 checks on fake players (102 with `-Pparcool`, which loads ParCool in the dev runs) and writes them to `run/server/verify-results.txt`, then stops:

- tagged iron armour and Ad Astra's own jet suit, side by side for 30 ticks of hover and 30 of full flight: motion, fall distance and glide identical every tick;
- the jet suit's energy use unchanged (50 FE a tick hovering, 100 flying), its durability untouched by the mod, its own glide still starting;
- wear: 1 durability per 20 ticks, once when thrust and glide share a tick, thrust and glide stopping at 1 left, never breaking, none in creative, `durabilityPerSecond` 0 and 3;
- no thrust without the full set, the toggle or jump, with an untagged chestplate, on cooldown or in creative flight; no glide start without sprint;
- a tagged chestplate with an untagged helmet: no thrust, glide like the jet suit's chestplate;
- with `-Pparcool`: ParCool's dive is refused while gliding and starts as before otherwise, and its other actions still start while gliding (through ParCool's real event);
- the config list, with mistakes in it; filling from a real oxygen loader, gas tank and energizer;
- oxygen next to Ad Astra's space suit on the Moon for 1300 ticks and underwater: the same amount every tick, the same air, suffocating and drowning when empty;
- flight on energy next to the jet suit: the same motion and energy every tick, no durability lost, stopping at 0 FE;
- amounts kept when saved, loaded and copied; Ad Astra's own suits unlisted (unchanged) and listed.

```bash
./gradlew runServer -Plive
./gradlew runClient -Plive
```

(both at once) plays a real client on a real dedicated server: the Moon, a gas tank, hovering, flying to 0 FE, a pool, relogging, editing the config file and dying, checking that both sides see the same amounts. Results go to `live-results.txt` in `run/server` and `run/live-client`, with screenshots of the bars in `run/live-client/screenshots`.

`./gradlew runClient -Pverify` opens the dev client, checks the client patch applies at the title screen, and closes.

## License

0BSD (see `LICENSE`), for this mod's own code. Ad Astra is Terrarium's and isn't included; MixinExtras is MIT and ships inside the jar with its own license.
