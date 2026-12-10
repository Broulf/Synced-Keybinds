# Synced Keybinds

Install the mod on each client you want to sync. Start with the instance whose bindings you want to keep. Its first launch creates `Documents/Synced Keybinds/<account-uuid>.json` from its current bindings. Other instances launched with the same account use that profile automatically, including when switching between Fabric and NeoForge. To move the profile to another computer, copy the JSON file into the same folder there before launching the client.

## Fabric

Use Fabric Loader 0.20.1 or newer. Each release line has one client JAR and requires no Fabric API dependency.

| Minecraft | Release JAR | Build project |
| --- | --- | --- |
| 1.21–1.21.11 | `syncedkeybinds-fabric-mc1.21-1.1.0.jar` | [1.21 Fabric](syncedkeybinds-1.21.1-fabric) |
| 26.1–26.4, including 26.1.1 and 26.1.2 | `syncedkeybinds-fabric-mc26-1.1.0.jar` | [26 Fabric](synced-keybinds-26.1-fabric) |

Put the JAR for your release line in the client's `mods` folder. To build it, run `gradlew.bat build` from the build project with Java 25. The installable JAR is in that project's `build/libs` directory.

The profile covers vanilla and modded bindings registered in Minecraft's Key Binds menu, including keyboard keys, mouse buttons, scan codes, unbound actions, and Shift, Ctrl (Command on macOS), or Alt combinations. To set a combination on Fabric, select the binding, then hold the modifier while pressing the key or mouse button. Releasing a modifier without pressing another input binds the modifier key by itself. Changes are saved while the game runs, and bindings for absent mods stay in the profile. Raw scan codes are specific to the platform and input backend. Controls kept exclusively in a mod's own input system require support from that mod.

The profile also syncs the mouse look sensitivity from Minecraft's Mouse Settings. Sensitivity changes sync when you leave that screen. When upgrading an existing profile, start with the instance whose sensitivity you want to keep.

FOV and Minecraft's vanilla Video Settings also sync when you leave the settings screens. This includes graphics quality, render and simulation distance, brightness, frame rate, GUI scale, and fullscreen settings. A fullscreen resolution is applied only when the current monitor supports it. When adding video settings to an existing profile, start with the instance whose video settings you want to keep. Each client applies the settings it supports and keeps the other versions' entries in the profile.

## Renamed bindings

The mod first matches the mapping ID used by Minecraft. If a mod updates that ID, Synced Keybinds can match a unique translated action and category. It uses English labels when available so different client languages can share a profile.

If an update also changes the labels, or if two mappings share the same labels, create an `aliases.json` file alongside the UUID profiles. List equivalent IDs in a group, with the ID whose saved assignment you want to keep first when both versions already have a profile entry. IDs appear in each profile's `ids` lists, and in the instance's `options.txt` after the `key_` prefix.

```json
[
  ["key.examplemod.old_action", "key.examplemod.new_action"]
]
```

Copy `aliases.json` with the profile when moving it to another computer.
