# Synced Keybinds

Install the same mod JAR on each NeoForge client you want to sync. It supports Minecraft 26.1, 26.1.1, and 26.1.2. Start with the instance whose bindings you want to keep. Its first launch creates `Documents/Synced Keybinds/<account-uuid>.json` from its current bindings. Other instances launched with the same account use that profile automatically. This port also reads profiles created by the Minecraft 1.21.1 release of Synced Keybinds. To move the profile to another computer, copy the JSON file into the same folder there before launching the client.

The profile covers vanilla and modded bindings registered in Minecraft's Key Binds menu, including keyboard keys, mouse buttons, scan codes, unbound actions, and NeoForge modifiers. Changes are saved while the game runs, and bindings for absent mods stay in the profile. Scan codes are platform-specific. Controls kept exclusively in a mod's own input system require support from that mod.

The profile also syncs the mouse look sensitivity from Minecraft's Mouse Settings. Sensitivity changes sync when you leave that screen. When upgrading an existing profile, start with the instance whose sensitivity you want to keep.

FOV and Minecraft's vanilla Video Settings also sync when you leave the settings screens. This includes graphics quality, render and simulation distance, brightness, frame rate, GUI scale, and fullscreen settings. A fullscreen resolution is applied only when the current monitor supports it. When adding video settings to an existing profile, start with the instance whose video settings you want to keep. Updated 1.21.1 and 26.1 clients can share a profile. Each applies the settings it supports and keeps the other version's entries in the profile.

## Renamed bindings

The mod first matches the mapping ID used by Minecraft. If a mod updates that ID, Synced Keybinds can match a unique translated action and category. It uses English labels when available so different client languages can share a profile.

If an update also changes the labels, or if two mappings share the same labels, create an `aliases.json` file alongside the UUID profiles. List equivalent IDs in a group, with the ID whose saved assignment you want to keep first when both versions already have a profile entry. IDs appear in each profile's `ids` lists, and in the instance's `options.txt` after the `key_` prefix.

```json
[
  ["key.examplemod.old_action", "key.examplemod.new_action"]
]
```

Copy `aliases.json` with the profile when moving it to another computer.
