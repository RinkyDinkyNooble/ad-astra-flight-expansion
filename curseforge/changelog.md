## 2.0.0 (2026-12-19)

- Added: give any chestplate an oxygen tank, energy, or both, in the server config. The list is empty by default, so nothing changes until you add one.
- Oxygen works like Ad Astra's space suit: it runs down where there is no air and underwater, and an empty tank means you suffocate or drown. Fill it with an oxygen loader, a gas tank or other mods' machines.
- With energy, flying uses energy and no durability, and stops at 0 FE. Any Forge Energy charger works. Without energy, flying uses durability as before.
- Added: Ad Astra's oxygen and energy bars, and both amounts in the tooltip.
- Added: the same list can change the tank and energy of Ad Astra's own space suit, netherite space suit and jet suit.
- For modpacks: take armour with a tank out of ad_astra:oxygen_supplying_armor, or it never runs out of air on planets.
- Needed on both the client and the server.

## 1.0.1 (2026-12-05)

- Fixed: with ParCool installed, the player's pose flickered while flying downward (ParCool's dive kept starting and stopping while gliding). Ad Astra's own jet suit and the elytra had it too, and are fixed with it.

## 1.0.0 (2026-11-07)

First version, for Minecraft 1.20.1, Forge 47 and Ad Astra 1.15.21.

- Added: armour in Ad Astra's jet suit tag (ad_astra:jet_suit_items) flies like the jet suit: hover on jump, fly and glide on jump and sprint, with Ad Astra's own controls and flight.
- Added: the chestplate's durability is the fuel, 1 a second by default (durabilityPerSecond in the server config, 0 for free flight); flight stops at 1 durability left, so it never breaks the chestplate. No wear in creative.
- Added: flames under your feet while you thrust.
- Ad Astra's own jet suit is unchanged.
- Needed on both the client and the server.
