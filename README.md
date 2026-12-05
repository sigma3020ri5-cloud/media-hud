# Media HUD (Fabric, Minecraft 26.3)

Shows what's playing on your PC on the HUD: album art, title, artist, progress, synced lyrics.
Pause, previous and next work from Minecraft.

## Detection (any app, including browsers)
- Windows: built in, nothing to install.
- Linux: `sudo apt install playerctl`
- macOS: `brew install nowplaying-cli`

## Keys (Controls > Media HUD)
`\` play/pause   `[` previous   `]` next   `;` lyrics on/off   `'` HUD on/off

## Get the jar (no local setup)
1. Make a free GitHub repo and upload this folder's contents.
2. Open the Actions tab > "build" > download the `media-hud-jar` artifact.
3. Put the jar in your mods folder with Fabric API.

## Build locally
JDK 25 + Gradle 9.6.0: `gradle build` -> `build/libs/media-hud-1.0.0.jar`

## Uploading to Modrinth
Upload only the `.jar` (e.g. `media-hud-1.0.0.jar`), never the source zip or the GitHub artifact zip.
Unzip the GitHub artifact first and upload the jar inside. Pick loader Fabric, game version 26.3.
