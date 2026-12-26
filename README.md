# Quiet Home

A dot-matrix home screen for Nothing phones: black tiles and circles, Nothing's dot fonts for numbers,
dotted icons, one accent colour. No root needed.

<p>
  <img src="docs/screenshots/home.png" alt="Home screen" width="240">
  <img src="docs/screenshots/edit-mode.png" alt="Edit mode" width="240">
  <img src="docs/screenshots/folder.png" alt="Folder" width="240">
</p>

## Download

Get the latest **QuietHome.zip** from [Releases](../../releases). It has the launcher, two dotted icon
packs and a short install guide (`HOW-TO-INSTALL.txt`).

1. Install `1-QuietHome.apk` (allow "install unknown apps" for your Files app if asked).
2. Install the icon packs `2-…` and `3-…` (optional, recommended).
3. Press home, pick **Quiet Home** → **Always**.

## What's inside

- Free grid with pages, dock, app drawer, folders
- Widgets: date, clock, weather, battery ring, music, agenda, torch, Do Not Disturb, ringer, alarm,
  contacts, photos (in a dark dotted look), a football match card; plus any Android widget
- Icons: dotted icon packs, automatic dotted icons for apps a pack doesn't cover, per-place size and plates
- Wallpapers: a few dot-matrix designs, or your own photos with a dim
- Double tap empty space to lock (uses an accessibility service that reads nothing on screen)
- Notification dots, accent colour, Nothing's fonts

On a rooted phone with the companion SystemUI module, Quiet Home also controls a quick settings layout,
the lock screen / always-on display and the system font. Those pages are hidden on normal phones.

## Permissions

Asked only when a widget needs them: location (weather), calendar (agenda), contacts (favourite contacts).
Notification access powers the music widget and notification dots. Apps installed outside the Play Store
may need **Settings → Apps → Quiet Home → ⋮ → Allow restricted settings** before notification access or the
lock service can be switched on.

## Build

Android Studio (JDK 17+), then `./gradlew assembleRelease`. Without a signing key the release build is
signed with the debug key.
