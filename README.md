<div align="center">

<img src="art/couchy-launcher.png" width="360" alt="Couchy Launcher logo" />

# Couchy Launcher

**A fast, private, one-screen home launcher for Android TV, Google TV, and compatible Fire TV devices.**

![License](https://img.shields.io/badge/license-GPLv3-blue)
![Platform](https://img.shields.io/badge/Android%20TV%20·%20Google%20TV-3DDC84?logo=android&logoColor=white)
![Languages](https://img.shields.io/badge/languages-72-orange)

[Install](#install) · [User wiki](docs/wiki/Home.md) · [Contributing](CONTRIBUTING.md) · [Licensing](LICENSING.md)

<a href="https://cdn.jsdelivr.net/gh/dikodahan/couchy-launcher@25a19bae31bab22d567128d256ac65ac18a99e88/docs/media/couchy-demo.mp4"><img src="docs/media/couchy-demo-poster.jpg" width="800" alt="Watch the Couchy Launcher demo" /></a>

[Watch the demo (MP4)](https://cdn.jsdelivr.net/gh/dikodahan/couchy-launcher@25a19bae31bab22d567128d256ac65ac18a99e88/docs/media/couchy-demo.mp4)

<sub>Big Buck Bunny excerpt and poster frame © 2008 Blender Foundation / www.bigbuckbunny.org. [Trailer source](https://commons.wikimedia.org/wiki/File:Big_Buck_Bunny_Trailer_1080p.ogv) · [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/).</sub>

</div>

**An updated open-source fork.** This repository, [dikodahan/couchy-launcher](https://github.com/dikodahan/couchy-launcher), builds on the original [Couchy Launcher by conreo](https://github.com/conreo/couchy-launcher). It is maintained independently and remains licensed under GPLv3. The original author created the launcher, design and foundation; this fork adapts community contributions and adds compatibility and reliability fixes.

One screen, remote-driven, for 1080p and 4K TVs. Fresh installs start with Aerial Views video wallpapers. Weather and Telegram backup are set up separately. Settings and custom artwork are stored locally.

|                                              Launcher Home with a custom icon                                               |                                                      Offline icon library                                                      |
| :-------------------------------------------------------------------------------------------------------------------------: | :----------------------------------------------------------------------------------------------------------------------------: |
| <img src="docs/img/launcher-home.png" width="100%" alt="Couchy Home with the floating Dock and a custom satellite icon" />  | <img src="docs/img/library-picker.png" width="100%" alt="Choose from Library showing a scrollable grid of Material Symbols" /> |
|                                              Weather forecast with sample data                                              |                                                       Parental controls                                                        |
| <img src="docs/img/weather-forecast.png" width="100%" alt="Hourly and daily forecast columns with colored weather icons" /> |         <img src="docs/img/parental-controls.png" width="100%" alt="Parental controls showing the empty PIN keypad" />         |

---

## User guide

See the [Couchy Launcher wiki](docs/wiki/Home.md) for step-by-step instructions and examples covering setup, customization, wallpapers, widgets, Smart home, and backup and restore.

## Features

- **Built-in Home switching** - choose Couchy or keep your current launcher during setup. Launcher settings switches between Couchy and the TV’s stock launcher.
- **Four layouts** - Carousel, Grid, Dock, and Fixed dock. In Dock, press **Down** to expand to the full grid. In Fixed dock, press **Up** or **Down** to scroll app rows through the dock. Adjust how much of the neighboring rows you see in **Settings → Display → Fixed dock overflow**. Set **Shows apps button** to **Yes** to keep one row and open the full app grid from the nine-square button. Press **Back** to return to the dock. New installs use Fixed dock with 20% overflow. To return to the default display settings, run the setup wizard again from **Launcher settings** and choose **Use defaults**.
- **App order:** Hold OK on an app and choose **Move**. Couchy opens a grid from the top in every layout, including Dock. Press OK to pick up an app, move it with the D-pad, and press OK again to drop it. You can move apps within or between sections, then press Back to save and exit.
- **Sections** you rename, reorder and fill. An app can appear in several. In **Settings → Sections**, select a section to rename it or choose an icon from the built-in library. For **All apps**, use the pencil next to the toggle. To move apps between sections, use **Apps reorder mode**. New installs go to the first section.
- **Wallpapers** - gradients, your own photo, a looping video, or optional built-in aerial videos (Apple / Amazon / community, streamed only when enabled), with speed control and cross-fades. [Browse online wallpapers](#online-wallpapers).
- **App Content Preview** shows artwork and full-length trailers from compatible apps as you highlight them. Cinemeta looks up higher-quality artwork and missing trailers without an API key or access token. TMDB is an optional fallback. Play MP4 and live HLS directly and choose a subtitle language. [Set up App Content Preview](#app-content-preview).
- **Smart home** - control favorite Home Assistant devices and scenes from the tray, pin a camera, or open an event-triggered camera preview. [Set up Smart home](#smart-home).
- **Remote button mapping** assigns different actions to a single click, double click, and press and hold. Map named buttons to apps, Mood presets or searches, launcher features, and Android actions. [Set up remote buttons](#remote-buttons).
- **Widgets** - pin weather, network, App content preview, Smart home, cameras, photos, or VPN in Grid or Dock view. [Set up widgets](#widgets).
- **Save & load** your full configuration — categories, layout, wallpaper, and all settings - as a JSON file.
- **72 languages** - The launcher supports both right-to-left (RTL) and left-to-right (LTR) orientation based on the selected language. Arabic, Hebrew, Persian, Urdu, and Pashto mirror the interface, menus, dialogs, and D-pad controls. English and other LTR languages use left-to-right orientation. Choose a language in **Settings → Launcher settings → Language**, or select **System default** to follow your TV.
- **Adjustable** - icon size, spacing, corner roundness, interface scale, dimming, and an optional glass status-bar panel.
- **Status row** - clock, network state, optional VPN and TV input buttons, and an opt-in weather chip (Open-Meteo, no key/account/ads).
- **Reskin any app** - rename it, or swap in a custom icon/banner; or apply an installed Nova/ADW-compatible icon pack (e.g. ProjectivyIconPack) to every app that ships no banner.
- **D-pad only** - text entry happens only inside dialogs.

---

## ⚠️ Aerial wallpaper notice

Fresh installations use the built-in aerial video wallpapers by default. They stream public video files from **Apple** and **Amazon** CDNs — these are non-free, third-party services. No credentials or private data are sent, but the network traffic goes to proprietary infrastructure. If you want a fully libre setup, use the gradient, photo, or local video wallpaper options instead.

---

## Requirements

- **Android TV, Google TV, or a compatible Fire TV** (requires the `leanback` feature — it won't install on phones/tablets).
- **Android 9 (Pie/API 28) or newer** - Android TV and Google TV devices on supported Android versions.
- **ARM (32- or 64-bit), x86 or x86_64** - one universal APK covers these architectures. The launcher, local backups and Telegram integration all require **Android 9/API 28 or newer**.
- **No Google Play Services required.** Couchy also runs on AOSP devices. The Couchy remote buttons companion handles the Home button on compatible Fire TVs.
- Driven entirely by the **remote / D-pad**; no touchscreen needed.

---

## Smart home

Open **Settings → Appearance → Smart home**, enter your Home Assistant URL, and choose **Sign in with phone**. Use the full address, including the port if needed, for example `http://homeassistant.local:8123` or an HTTPS address. With a local address, connect the phone and TV to the same network before scanning. HTTP sends sign-in traffic and device commands without encryption, so use it only on a trusted local network.

Add devices in **Favorite devices** and scenes in **Favorite scenes**. The Smart home tray icon opens the controls. Turn on the room overlay to group your favorites by room. Sensors display their readings, and available controls depend on what each device supports.

Camera support is initial. Add a camera to **Favorite devices** to make it available in the camera widget picker. To show a floating feed when a device reports an event, open **Smart home → Camera preview workflow**, choose a favorite trigger device, select its event and a camera, and pick a preview size. Depending on the Home Assistant integration, events can include **On** or **Off**, **Motion detected**, or **Ring**. Press **Back** to dismiss the floating feed. **Clear workflow** removes the trigger and camera selections and resets the preview size.

## Widgets

Open **Settings → Widgets** and use **Show widgets** to display or hide the widget rows. Couchy keeps your widget choices when the rows are hidden. Choose the rows, columns, height, and Dock placement, then select a slot from the list. You can also set the text color, size, and glass style. In a Smart home devices and scenes widget, choose from your favorites. Each Smart home camera widget uses one favorite camera. Photos widgets can use a local or SMB photo folder.

Hold **OK** on a widget to **Open**, **Reorder**, **Customize**, or **Remove** it. In reorder mode, press **OK** to pick up a widget, move it with the D-pad, then press **OK** to place it. Press **Back** to save and exit.

Widget visibility, layout, appearance, slot content, and camera workflows are included in backups. After restore, Couchy can ask for missing photo or TV listings access and prompt for Home Assistant QR sign-in. Home Assistant sign-in tokens stay on the original device.

## App Content Preview

Open **Settings → App Content Preview**, turn on **Enable app content preview**, and allow TV listings access. With the remote, highlight an app that publishes movie or TV artwork through Android TV Preview or Watch Next. Couchy fits the full artwork on screen while the app stays highlighted, including portrait posters. Your selected wallpaper returns when you move to a different tile and stays visible when the focused app has no usable artwork. The option is off by default and is included in backups. Android asks for listings access separately on each device. Previews are unavailable while Android TV parental controls are on.

Enable **Play trailers** to start an available trailer about 2.5 seconds after its artwork appears. Apps can supply artwork without supplying a trailer. Trailers are muted by default. Turn off **Mute trailers** to hear the audio. Trailers use the full screen and play to the end. Live streams can keep playing while the preview stays selected. Moving focus away stops playback. The preview, trailer, and mute settings are included in backups.

Turn on **Include subtitles for trailers** to show captions when a trailer provides them. **Subtitle language** defaults to the system language, and you can choose a different preferred language. Both settings are included in backups. YouTube may briefly display its own title, pause indicator, or recommendations. Some YouTube trailers may still show captions when Couchy’s subtitle setting is off. Any subtitles burned into the video also remain visible.

In Dock mode, highlight an app with a preview and press **Up** to slide the collapsed dock off screen. **Left** and **Right** switch preview items, including during playback. The glass dots show the item count while artwork is visible. The tray stays visible over full-screen posters. When **Play trailers** is off, a glass hint across from the tray shows when **OK** can play the selected trailer. Playback returns to the same poster when it ends. Press **Up** again to focus the tray, or press **Down** or **Back** to return to the dock.

Set **Full screen auto-switch** to 2, 5, 10, or 30 seconds to open full-screen artwork after you stop navigating on an app that provides previews. Press **Back** to return to the same app. Choose **Disabled** to open full-screen previews manually.

### Artwork and trailer lookups

Cinemeta is the primary lookup service for artwork and trailers. It works without an account, API key, or access token. TMDB is used only as a fallback when Cinemeta has no suitable result and you have saved a TMDB API key.

**Artwork.** Couchy prefers app-provided landscape backdrops at 1920 × 1080 or higher. For smaller images or portrait posters, it looks for a full-HD backdrop and title logo through Cinemeta, with TMDB as an optional fallback. If neither supplies full-HD artwork, Couchy can pair the available landscape backdrop with the title logo. The carousel shows up to 10 titles per app. Artwork is loaded directly from its URI and kept in a bounded memory cache. On later passes, Couchy can rotate in Cinemeta backdrops and eligible public-domain or CC0 Wikimedia Commons images linked to a verified Wikidata match. If the keyless results leave no alternate, Couchy also checks TMDB when you have saved an API key. Use **Settings → App content preview → Clear preview cache** to refresh saved preview results across all apps.

**Trailers.** Couchy plays a supported trailer supplied by the app first. Turn on **Find missing trailers** to search Cinemeta when a listing has no playable trailer. YouTube trailers use YouTube’s embedded player.

To add the optional TMDB fallback, open **App Content Preview → TMDB API key (optional)** and copy the value labeled **API Key** from your [TMDB API settings](https://www.themoviedb.org/settings/api). **Set up TMDB with your phone** opens that page via QR code. You can paste the key with a paired Google TV phone remote. Save an empty field to remove the key. The setting and key are included in backups.

Couchy can look up an IMDb ID directly in Cinemeta. When an app supplies a TMDB ID, Couchy can send that ID to Wikidata to find the corresponding IMDb ID without a key. Couchy can also search by title and release year. If the year is missing, Cinemeta and Wikidata must agree before Couchy uses a title-only match. These searches can send the title and search language to Wikidata. A saved TMDB API key enables the optional TMDB artwork and trailer fallback. [Cinemeta](https://github.com/Stremio/stremio-addon-sdk/blob/master/docs/advanced.md#understanding-cinemeta) · [Wikidata data access](https://www.wikidata.org/wiki/Wikidata:Data_access)

### Publishing artwork and trailers from an Android TV app

App Content Preview reads the standard Android TV home-screen feeds. A streaming app can support it with the same AndroidX TV Provider integration it uses to publish a [Preview channel](https://developer.android.com/training/tv/discovery/recommendations-channel) or [Watch Next programs](https://developer.android.com/training/tv/discovery/watch-next-add-programs). Publish records under your Android TV app’s own package so Couchy can match them to its app tile.

1. Declare `com.android.providers.tv.permission.WRITE_EPG_DATA` and use `androidx.tvprovider:tvprovider` to create a Preview channel. Publish titles with `PreviewProgram.Builder`. Use a movie, TV series, TV season, or TV episode program type. A Watch Next publisher can supply the same artwork fields with `WatchNextProgram.Builder`.
2. Set `posterArtUri` and optionally `thumbnailUri`. Use direct HTTPS URLs that work without private headers, externally readable `content://` URIs from your app, or `android.resource://` URIs owned by your app. For HTTPS, keep each image at or below 8 MiB. For full-screen artwork, supply landscape images at 1920 × 1080 or higher, ideally 16:9. Couchy reads both fields and starts with the best backdrop. To rotate two backdrops for the same title, provide a different full-HD landscape image in each field. Couchy switches variants on each pass through the carousel. A portrait poster can still serve as fallback artwork.
3. Publish one listing per title intended for home-screen discovery. Couchy uses entries marked searchable and browsable. It prioritizes Preview entries by weight and fills the remaining slots with Watch Next entries by most recent engagement, up to ten titles. Android's standard listing does not have a gallery field. Supporting more than two backdrops per title would require an explicit extension that both the publisher and Couchy implement.
4. Test on an Android TV or Google TV device with Couchy’s App Content Preview and TV listings permission enabled. Highlight your app tile without pressing OK. Check that artwork appears, rotates if multiple images are available, and clears when focus moves to a different app.

Include any title or logo you want displayed in the preview artwork. Publish the optional trailer in `preview_video_uri`. For the trailer, use a direct HTTPS MP4 or HLS stream, a readable URI owned by your app, or an embeddable HTTPS YouTube link. Couchy uses its native player for direct streams and files. Couchy plays the published stream automatically or when the viewer presses OK in full-screen preview. If the video cannot be played, the artwork remains visible. The app tile still launches the app normally. A TV’s provider determines which listings it shares with third-party launchers. Private in-app catalogs and proprietary launcher feeds require the app developer to publish compatible entries before Couchy can display them.

## Install

[Download the latest signed APK](https://github.com/dikodahan/couchy-launcher/releases/latest/download/Couchy-Launcher.apk).

### Install with Downloader

The same APK works on **Android TV and Google TV running Android 9 (API 28) or newer** and on **compatible Fire TV devices running Fire OS 7 or 8**. Open **Downloader** on your TV, enter code **`5058414`**, and follow the installation prompts. If the TV asks, allow Downloader to install apps.

Open **Couchy Launcher** from the TV’s apps list. A short startup video plays before the setup wizard. Press **Back** to skip the video. If you want the remote’s Home button to open Couchy, follow the steps for your TV below.

### Customize Couchy during setup

The wizard starts in the TV’s system language. Keep **System language** or select a language, then choose one of three paths.

- **Restore settings** loads a local backup or your latest Couchy backup in Telegram Saved Messages. After any required sign-in and permission review, continue to the Home launcher step.
- **Use default settings** goes straight to the Home launcher step. New installs use Fixed dock with 20% overflow and tint, a teal accent, app labels, Aerial wallpaper, the Mood button, and weather based on your approximate IP location. App content preview can go full screen after 30 seconds when supported and Android grants access to TV listings. TMDB stays optional and starts with an empty key.
- **Customize my launcher** lets you choose layout and Display options, wallpaper, app order, tray shortcuts, weather, app content preview, Smart home, and widgets. The mini home preview carries your choices forward. The app content preview step uses the shared Home preview. The toggle switches between your selected wallpaper and rotating sample artwork. Widgets show live content after setup.

In the **Status bar** step, select **Show weather** to open weather setup. Choose the location source, find a city, select Celsius or Fahrenheit, and set what the tray shows. Press **Next** to save the choices and continue. The wizard also offers an optional local or Telegram backup before Home setup. Use **Back** to revisit your choices. [Illustrated setup guide](docs/wiki/Install-and-Setup.md#complete-the-wizard)

### Android TV and Google TV setup

Use **Use Couchy as Home** in the Home launcher step to set Couchy as the device’s Home launcher. If the wizard asks for debugging, use its buttons to open Android settings. To reveal **Developer options**, select **Android TV OS build** seven times under **Settings → System → About** (on some TVs, **Settings → Device Preferences → About**). Then enable **USB debugging** and follow the wizard’s prompts. After Home setup, the final **Remote buttons** step lets you add mappings or continue with **Done**. If Couchy then asks you to confirm the new Home launcher, press **Home** on the remote. See [Set or switch the Home launcher](#set-or-switch-the-home-launcher) for switching back and troubleshooting.

### Fire TV setup

On compatible Fire TV devices, **Couchy remote buttons** opens Couchy when you press Home. The same companion can also remap other remote buttons.

1. In the setup wizard, open **Set as your home screen**. After setup, use **Settings → Launcher settings → Home launcher → Switch to Couchy Launcher**.
2. If prompted, choose **Download companion**, install it, then choose **Done** in the system installer. Couchy reuses a compatible companion that's already installed.
3. Enable **Couchy remote buttons** in Accessibility if your Fire TV offers that option. If the option is unavailable, enable **ADB Debugging** and choose **Grant permission with your phone**. Scan the QR code with an iPhone or Android phone on the same network and follow the guide. You can also run the displayed command from a computer connected over ADB.
4. Choose **Done** after the grant, then select **Use Couchy as Home**. The Home launcher setting also lets you switch back to the stock launcher.

If Fire TV hides **Developer Options**, open **Settings → My Fire TV → About**, highlight the device name, and press **OK** seven times. Then go back to **Developer Options** and turn on **ADB Debugging**. If the installer asks for permission, allow Couchy to install unknown apps.

For setup from a computer using [Amazon’s ADB guide](https://developer.amazon.com/docs/fire-tv/connecting-adb-to-device), install the companion first, then run:

```sh
adb shell pm grant --user current com.conreo.couchytv.remote android.permission.WRITE_SECURE_SETTINGS
```

If you previously used Home on Fire, turn off its Home redirect before activating the companion. A brief appearance of Amazon Home or a delay before Couchy opens can depend on Fire OS and device firmware.

### In-app updates

The GitHub APK checks at launch and schedules a background check every six hours. Android can defer the check until the TV is available and connected. Choose **Update** to download and open Android’s installer, or **Later** to dismiss that version’s prompt. To start the customization wizard after installing the update, check **Run customization wizard after the update**. Select the bell in the status bar to reopen it. To check immediately, open **Settings → Check for updates**, just above **About**. Android may ask you to allow installs from Couchy and confirm the installation. The GitHub updater checks the APK checksum and requires the same signing key as the installed app.

Open **Settings → About → Update channel** to choose **Stable** or **Beta**. Stable is the default and follows releases from the main branch. Beta also offers prereleases from **Development**, and both channels receive a newer stable release. Switching back to Stable waits for a newer stable build compatible with Android's upgrade rules.

Beta builds automatically keep a bounded local diagnostic log. It records operation results across setup, Home switching, app artwork, screensaver recovery, playback, weather, customization, parental controls, recommendations, backups, and updates. On Android 10 and later, look for **Downloads/CouchyLauncher-beta-debug.txt**. On Android 9 without storage access, use **Settings → Launcher settings → Home launcher → Export debug log**. The log resets on a fresh launcher process, so copy it after reproducing an issue and before restarting Couchy. Diagnostic events stay on the TV until you export or share them. To send a report, select **About → Submit log**. Couchy sends the report directly to the project’s Telegram bot. Couchy uses the Telegram account linked for backups and guides you through sign-in when needed. The report includes the beta log and device details such as the app version, Android version, model, and available memory. Open your bot in Telegram and select **Start** if Telegram rejects the first send.

### Recommended apps

In the GitHub build, open **Settings → Launcher settings → Add recommended apps**. Enable it and enter the public HTTPS URL of a JSON catalog you host. Couchy checks the file before enabling the feature. Once verified, **Recommended apps** appears directly below **Apps**. Return to Launcher settings to change the link or disable the catalog.

Use the [Recommended Apps Wizard](recommended-apps/README.md) to create or import a catalog, manage categories and ADB actions, look up APK links and icons, and download the finished JSON. The single HTML file runs locally in your browser. See the [Recommended apps user guide](docs/wiki/Recommended-Apps.md) for setup on your TV.

To edit the JSON directly, use [recommended-apps.json](recommended-apps.json) as a template. The example URLs are placeholders. Host your own JSON file anywhere that serves it over HTTPS. For GitHub, use the raw file URL. HTTPS short links such as Bitly work when they redirect over HTTPS to the JSON file. The catalog can be an object with an `apps` array, an `adbCommands` array, or both. Existing catalogs in the original apps-only array format still work. Each app has a `category`, a unique English `name`, and an HTTPS `downloadUrl` pointing to the publisher’s APK. The `iconUrl` is optional. If you omit it or the image fails to load, Couchy picks a bundled icon for that app and keeps the choice consistent for that catalog.

Couchy refreshes the catalog when you open **Recommended apps** and uses the last verified copy if the host is temporarily unavailable. Editing the hosted JSON needs no Couchy update. Local and Telegram backups remember the link and whether it is enabled. After restoring on another TV, Couchy verifies the link before showing the menu.

Use **Download** to save an APK to the TV’s Downloads folder, **Install** to open Android’s installer, and **Delete** to remove the downloaded APK. Android may ask you to allow Couchy to install apps and confirm the installation.

### ADB commands in a catalog

Each `adbCommands` entry needs a `name` object with an English `en` label and either a `command` string or consecutive fields named `command1`, `command2`, and so on (up to 32). Use the shell command by itself, for example `getprop ro.build.version.release`. Additional names use language tags such as `he`, `es`, or `pt-BR`. Couchy tries the selected language and its more general tag before falling back to English.

Commands appear under **ADB Commands** with the built-in terminal icon. Select an action to review its exact commands, then choose **Run command**. Couchy runs each step in numeric order in its own shell and stops at the first failure. Changes made by completed steps stay in effect. Commands run on that TV with Android’s ADB shell permissions. Enable network ADB debugging and approve Couchy when Android prompts. Review commands from hosted catalogs before running them.

## Set or switch the Home launcher

These Home switching and recovery steps apply to Android TV and Google TV. For Fire TV, follow [Fire TV setup](#fire-tv-setup).

At the final wizard step, select **Use Couchy as Home** or **Keep current launcher**. If the TV needs network ADB, use **Enable Developer options** and **Enable USB debugging** to open Android settings. Once the switch is verified, press **Home** on the remote. When you rerun the wizard on a TV already using Couchy, you can stay with Couchy or return to the stock launcher. You can also open **Settings → Launcher settings → Home launcher** to switch directly.

The status at the bottom of **Home launcher** shows whether the TV’s network ADB listener is available to Couchy. Select **Network ADB debugging disabled** to open the TV’s debugging settings. Enable network ADB, then approve Couchy’s authorization prompt when switching. Couchy connects only to the same TV at `127.0.0.1:5555`. If Android offers its Home permission prompt, Couchy can also request to become Home through that prompt.

Some TVs keep their stock launcher active after a switch. Couchy can pause supported stock components after you confirm. Switching back restores those components before checking the new Home launcher. **Restore paused system launchers** is available when Couchy has recorded components to recover.

For a manual ADB alternative:

```sh
adb shell cmd package set-home-activity --user current com.conreo.couchytv/.MainActivity
```

To recover a stock launcher over ADB, enable the installed package before choosing it as Home:

```sh
adb shell pm enable --user current com.google.android.apps.tv.launcherx   # Google TV
adb shell pm enable --user current com.google.android.tvlauncher        # Android TV
adb shell pm enable --user current com.google.android.tungsten.setupwraith # Google TV companion
```

---

## Pull the Home debug log

On Android 10 or newer, Couchy updates **Downloads/CouchyLauncher-debug.txt** after a Home switch attempt. You can also open **Settings → Launcher settings → Home launcher → Export debug log** to save the current log. On Android 9, or if Android cannot write automatically, choose **Downloads** in the file picker.

With the TV connected to ADB, pull the file from your computer.

```sh
adb pull /sdcard/Download/CouchyLauncher-debug.txt
```

Use the name shown on the TV if Android adds a suffix. Each fresh launch starts a new log and replaces the contents of the Downloads copy Couchy can still write to. Returning to an already running Couchy session, including with the Home button, keeps its log. Pull the file before relaunching if you need details from that session. Copies saved through the file picker can only be reset when Android preserves write access.

The log records Couchy's Home-switch commands, results, timing, and recovery steps. It stays on the TV until you copy it and contains no Telegram backup data or ADB private keys. Review it before sharing since it includes software, device, and launcher information.

---

## Move settings between TVs with Telegram

Both TVs need internet access and a Couchy build with Telegram enabled. The GitHub release includes Telegram support starting with v1.1.1. For custom builds, see the Telegram app configuration in [CONTRIBUTING.md](CONTRIBUTING.md).

1. On the **source TV**, open **Settings → Launcher settings → Save configuration → Save in the Cloud**.
2. In **Connect Telegram**, scan the TV code from **Telegram → Settings → Devices → Link Desktop Device** on your phone. You can also choose **Use phone number**, enter your number with its international country code, and enter the code Telegram sends you. Complete any additional verification in the same popup. Couchy resumes the selected action after linking.
3. Wait for **Configuration saved to Telegram Saved Messages**. You can confirm that a new `.couchybak` file appears in **Saved Messages** on your phone.
4. On the **destination TV**, install Couchy and finish its first-run wizard. To keep a copy of its current settings, use **Save configuration → Save locally** before restoring. Saving to Telegram on the destination first would make that backup the newest one.
5. Open **Settings → Launcher settings → Load configuration → Restore from the Cloud**. Connect the destination TV to the **same Telegram account** using the QR code or your phone number. Couchy loads the newest Couchy backup in that account's Saved Messages and replaces the destination's launcher settings.
6. After **Configuration loaded**, check the layout and sections. Install the same apps and icon packs, reselect any local photos, video, or custom app artwork, and set Couchy as Home separately if desired.

The backup carries section names, order, and icons, app placement and order, hidden apps, custom app names, the selected icon pack, layout and appearance, language, clock and status options, weather settings, and wallpaper and playback preferences. App assignments are kept even if an app is installed after the restore. Device-local files and access permissions, installed apps, downloaded caches, Telegram sign-in, and Android's default Home choice stay with each TV.

To restore an older copy, download its `.couchybak` from Saved Messages, rename it with a `.json` extension, and choose it under **Load configuration → Restore from a local file**. Use **Disconnect Telegram** on the backup screen to sign out of Couchy on that TV.

---

## Backup and restore over ADB

Same local file as **Settings → Save / Load configuration → locally** (`Download/CouchyBackup.json`).

```sh
# Save current settings on the TV
adb shell am start -n com.conreo.couchytv/.BackupActivity \
  -a com.conreo.couchytv.action.BACKUP_SAVE
adb pull /sdcard/Download/CouchyBackup.json

# Restore onto this (or another) TV
adb push CouchyBackup.json /sdcard/Download/CouchyBackup.json
adb shell am start -n com.conreo.couchytv/.BackupActivity \
  -a com.conreo.couchytv.action.BACKUP_RESTORE
```

Optional custom path: add `--es path /sdcard/Download/my-backup.json` to either command.

---

## Weather, customization and playback

- **Weather:** Off by default. Open **Settings → Weather** to turn it on. Choose **Find by city** and select the matching city and region, or enter coordinates or a postal code manually. City search sends the search term to [Open-Meteo Geocoding](https://open-meteo.com/en/docs/geocoding-api), which uses [GeoNames](https://www.geonames.org/) location data. Couchy saves the coordinates and uses them for future forecasts. For approximate location, select **Approximate (IP address)** and then **Use your IP for location**. An older IP setting needs this one-time step before connecting to the new provider. When enabled, Couchy attempts one [GeoJS](https://www.geojs.io/) IP lookup per app launch and reuses the returned city and coordinates for forecasts. If the next launch cannot resolve the IP, Couchy uses the last successful location saved on the TV. Forecast refreshes and manual weather retries do not repeat the IP lookup. Temperature units and location changes trigger a refresh immediately; forecast data refreshes every 30 minutes while Home is visible. Press the weather chip to open the forecast by default, or long-press for Weather settings. **Forecast view** switches between the next six hours, the next seven days, or both. **Forecast icons** offers monochrome, colored, and gently animated icons for the forecast dialog. Couchy uses [Open-Meteo](https://open-meteo.com/) first and can fall back to [MET Norway](https://api.met.no/weatherapi/locationforecast/2.0/documentation); location resolution uses [GeoJS](https://www.geojs.io/) or [Zippopotam.us](https://www.zippopotam.us/) only when selected. No Android location permission is requested. If the status bar shows **Weather unavailable**, select it for details and retry. If the IP location service is rate limited, choose **Find by city**, manual coordinates, or a postal code.
- **Customization:** Long-press an app → Customize to rename it or choose a photo, another installed app’s artwork, or a compatible icon-pack image. **Change icon → Choose from Library** opens Couchy’s scrollable icon picker. Browse over 6,800 Google Material Symbols or search by English icon name. The library and saved icons work offline. Settings → Icon pack applies a pack to apps without their own banners; manual choices take priority. Reset appearance removes that app’s overrides; a selected global icon pack still applies.
- **Aerials:** In **Settings → Wallpaper**, select **Aerial videos** to see **Video quality**. **1080p** offers the regular collections. **720p** uses lower-resolution Amazon Fire TV clips and keeps your regular collection selection for when you switch back. The quality choice is included in backups. Played bytes use a disposable LRU disk cache: up to 128 MiB on constrained TVs or 256 MiB otherwise, additionally limited by free storage. Caching is skipped below 512 MiB of free space; cache errors fall back to streaming. The next clip is queued, failures back off to a gradient, and the decoder is released when a full-screen app hides Home. Up from the expanded grid’s top row collapses it back into the dock.
- **Backups:** Local, document-picker, Telegram and ADB routes use the same flat JSON format. Old backups receive safe defaults for new features. Downloads writes are atomic; if that location is unavailable, the in-app Save locally action opens the system document picker. New weather settings, app names and the selected icon pack are included. **Custom images, wallpaper/video files, URI grants, installed icon-pack apps and Telegram sessions are not included**; reselect media and install the same packs on another TV. ADB keeps its direct-file behavior and requires shell privileges.

When weather is enabled, Open-Meteo is the primary forecast provider. If the forecast is unavailable, Couchy can send the saved coordinates truncated to two decimal places to MET Norway to fetch a fallback. The expanded forecast shows the forecast location. MET Norway data is licensed under CC BY 4.0. Couchy adapts its weather symbols and calculates daily highs and lows from forecast samples. [MET Norway Locationforecast](https://api.met.no/weatherapi/locationforecast/2.0/documentation) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)

### SMB wallpapers

1. Open **Settings → Launcher settings → SMB setup**. Enter the server's IP address or hostname, a name for the connection, and the share's username and password. If share discovery is unavailable, enter the server as `hostname/share`.
2. Choose **Save and test connection**. Couchy keeps your entries if the test fails, so you can correct a field and retry.
3. Open **Settings → Wallpaper** and choose **Pick a photo**, **Pick a video**, or the **Pick a folder** option beneath either one. Select **SMB storage**, then your connection name. Browse the thumbnails and check the files you want, or open a folder and choose **Use this folder**. Couchy shuffles the selected media and plays video wallpapers muted.

Local and Telegram backups include the SMB setup, saved password, and wallpaper selection. Treat backup files as sensitive. Couchy checks the connection after restore and offers to reconnect if the saved credentials no longer work or an older backup did not include the password. Couchy connects to SMB 2.0.2 or 2.1 shares.

### Online wallpapers

Open **Settings → Wallpaper → Pick a photo → Browse the internet**. Choose a Wikimedia Commons category and select one or more 1080p or 4K photos. Couchy downloads the selected images to the TV. The progress overlay lets you cancel the download.

## Remote buttons

Open **Settings → Remote buttons** or use the final setup wizard step. Turn on **Enable remote button mapping**, accept **Download companion**, and install **Couchy remote buttons** when Android opens the installer. The companion stays hidden from the app grid, dock, and app picker. Manage every mapping from Couchy.

After installation, choose **Open Accessibility settings** and enable **Couchy remote buttons**. If your TV blocks the service, open the companion’s **App info** and choose **Allow restricted settings** if available. On supported TVs, Couchy can also prepare access through authorized local ADB.

Couchy checks for companion updates alongside launcher updates. Both appear through the update bell, with separate installs. A launcher update leaves the companion package in place. On launch, Couchy checks Accessibility for enabled remote mapping and offers to reopen settings if access is missing, including after a companion update.

Choose **Add button**, press and release the remote button, and keep or edit its name before choosing **Add**. Select the circled **1**, circled **2**, or timer on its row to assign a single click, double click, or press and hold. Choose an app, a Mood preset or saved search, Weather, Smart home, Launcher settings, Android settings, or an item in **Android actions**. Restart and Turn off require authorized ADB. Some buttons depend on firmware support and can be captured through **Vendor buttons via ADB**, which may also let the TV perform the button’s original action.

On a different remote, choose the pencil on a saved mapping and press the replacement button. Couchy keeps the mapping’s name and all three actions.

On supported TVs, **Android actions → TV Inputs** opens the input picker even when its status bar icon is hidden. Button names and assignments are included in Couchy backups. On a restored TV, install the companion and approve Accessibility there when Couchy prompts. [Remote buttons user guide](docs/wiki/Remote-Buttons.md)

## TV inputs

On compatible Android TV and Google TV sets, turn on **Settings → Status bar → Show TV Inputs**. Open the new tray icon to pick a source. Couchy uses your TV's custom source names when available and hands the selection to the system TV app. If the setting is missing, your device did not report compatible inputs. [TV Inputs illustrated guide](docs/wiki/Status-Bar-and-Weather.md#switch-tv-inputs)

### Mood mode

Turn on **Settings → Status bar → Show mood button** to add Mood mode to the tray. Set **Mood selector** to a preset for one-press playback, or choose **Choose on launch** to open the Mood picker. Presets include **Night views** and **Space**. Use Left and Right to switch videos and Back to return Home. **Play mood muted** is on by default.

Use **Search mood videos** to create a temporary queue of up to five YouTube videos. The phrase you save or submit in **Status bar** settings is included in backups and fills the search field each time you open the tray picker. You can replace it for one search in the picker. To remove the saved phrase, clear the field in settings and select **Save**.

## Android shortcuts

**Settings → Android shortcuts** sits below **Launcher settings**. **Screen resize** opens the TV’s system display settings. On supported Amlogic devices such as the MECOOL, choose **Display → Screen position**, then **Zoom in screen** or **Zoom out screen**. This changes the TV’s output for all apps. Available controls vary by firmware.

The same menu opens **Keyboard languages** for Gboard and the Android **Screen saver** picker. **Settings → Android settings** opens the TV’s full Android settings directly from Couchy’s main Settings menu. **Automatically turn off** controls Android’s inactivity timeout. On TVs without a direct timeout settings page, Couchy offers the timeout choices using its existing network ADB connection. **Restart** restarts the TV using the same authorized ADB connection.

## App closing and parental controls

- **Close & clear cache** is in the app’s long-press menu. It needs network/ADB debugging enabled on the TV and an approved Couchy debugging connection. The TV must support the cache-only command and allow the ADB shell to run it. If the command is unavailable, use **App info** to complete the operation manually. The action preserves app data and sign-ins.
- Open **Settings → Content → Parental controls** and enter a 4–8 digit PIN twice. Then long-press an app and choose **Customize → Lock app**. Enter the PIN each time you open a locked app through Couchy. Unlocking, disabling protection, and deleting the PIN all require the current PIN. Disabling preserves your selected locks for re-enabling, while deleting the PIN removes them. The PIN and app locks are stored on this TV, outside portable and Android backups. Couchy protects its own launch paths. Use the TV’s system parental controls for restrictions outside Couchy.

## Privacy and security

No ads, analytics or tracking. Aerial wallpapers stream by default and can be changed in Wallpaper settings. Weather forecasts, App Content Preview artwork, and Telegram Saved Messages backup depend on the features you select. App Content Preview reads the focused app’s published TV listings on the device and may load images from the HTTPS hosts named in those listings. GeoJS receives the public IP address to estimate an approximate weather location and select the initial units. If you customize weather in the wizard, confirm the detected location or choose a different source. Your choice is stored locally. Third-party endpoints receive ordinary network connection information; manual/selected weather coordinates are sent to Open-Meteo. Settings and custom artwork remain local unless you export settings.

Aerial streams use HTTPS with certificate and hostname validation. Couchy includes the [Apple root certificate](https://www.apple.com/certificateauthority/) for the Apple aerial CDN hostname. If a stream fails, the launcher shows the gradient while retrying. Use **Settings → Wallpaper → Restart aerial playback** to reconnect with the selected collection and quality. Telegram session files are excluded from Android cloud backup and device transfer. Telegram app credentials are set when building Couchy. Telegram account linking happens on each TV.

Dependency versions and checksums are pinned. See [the dependency risk review](docs/DEPENDENCY-REVIEW.md) for coverage, the native Telegram update, compatibility decisions and remaining limitations.

## Changelog

<details>
<summary>Click to expand</summary>

**v1.2.8**

- Press **OK** to play a trailer from a full-screen poster while autoplay is off. The hint uses the selected glass style and appears across from the tray.
- Adjust mute, subtitles, subtitle language, and TMDB settings with trailer autoplay off.
- App Content Preview has its own screen-and-play icon in Settings.
- The updated demo shows on-demand trailers, the Spanish settings, and the update bell.

**v1.2.7**

- Enable App Content Preview independently of the selected wallpaper. Compatible apps can show full-screen artwork and trailers.
- Press **Up** from the collapsed dock to browse preview items. Use **Left** and **Right** to switch items and **Up** again to open the tray.
- Play direct MP4 and live HLS trailers with the native player, and play full-length trailers without a fixed time limit.
- Choose trailer subtitles and their language. Some embedded YouTube videos may still show captions while the setting is off.
- Use the v3 TMDB API Key to find missing trailers. Scan a QR code to open TMDB’s API settings on your phone.

**v1.2.6**

- Redraw Home app banners and tray icons after the Android screensaver closes.
- Open the scrollable release notes using the information button in the update notification.
- Download and install Minimalist, Projectivy, Articons, and CoreBuildsApp from **Settings → Icon pack** in the GitHub build. Compatible packs installed manually also appear there.

**v1.2.5**

- Switch back to Couchy directly from **Settings → Launcher settings → Home launcher** after a successful setup on that TV. Couchy reuses the stock-launcher approval recorded for that device when needed.
- If you kept the stock launcher during setup, the switch opens only the wizard’s Home step, including its USB debugging checks.

**v1.2.4**

- New installs start with Streaming, Games, Music, Apps, and Settings, each with its own icon. Built-in section names follow Couchy’s selected language.
- The Home setup wizard points to **USB debugging** and focuses **Use Couchy as Home** when the switch is available. The action uses Couchy’s silhouette.

**v1.2.3**

- Restore Apple aerial playback on TVs that lack the required certificate. Apple’s published root is trusted only for the Apple aerial hostname.
- Retry failed aerial clips automatically and show the gradient while recovering. **Settings → Wallpaper → Restart aerial playback** retries immediately at the selected quality.
- Press **Back** from a Home app tile or tray icon to focus the first app for App Content Preview.

**v1.2.2**

- Use consistent focus highlights, contrast, and spacing throughout settings, dialogs, and app menus.
- Open **Reorder** from the long-press app menu. Dock view shows the dock above the remaining apps and backs up its order separately.
- Choose **Extra small** in **Settings → Display → Icon size** for one more app per row than the previous smallest size, now called **Compact**.
- Press **Back** from the Home status bar to focus the first app. If App Content Preview is enabled, a compatible first app can show its artwork.

**v1.2.1**

- Under **Settings → Display → Layout**, choose **Liquid glass** or **Transparent glass** for the dock and status bar. Android 13 and newer default to Liquid glass. Earlier versions default to a 90% transparent tint.
- Liquid glass uses a GPU filter for built-in aerial wallpaper on Android 13 and newer. Transparent glass uses the standard playback surface with a simple tint and can help when playback stutters.

**v1.2.0**

- Use clear glass with subtle edge refraction for the dock and status bar.
- Confirm a weather location in setup and ask before restarting the setup wizard.
- Open Android settings from Couchy’s main Settings menu.
- Use clearer catalog controls and review locally run ADB commands from compatible Recommended Apps catalogs.
- Verify translation coverage across all 19 languages supported at the time.

**v1.1.0 — updated open-source fork**

- Adapt weather/7-day forecasts, per-app customization and low-memory/aerial playback contributions from upstream PRs #19, #20 and #27.
- Refresh weather on settings changes; isolate cached forecasts by location and units; validate inputs and bound responses.
- Downsample custom artwork before decode, save it atomically and avoid applying global packs over native banners.
- Use a device-aware aerial disk cache, queued playback and recovery after network failures.
- Preserve Telegram and ADB backup with one bounded JSON codec and document-picker export fallback.
- Replace obsolete Telegram native binaries, restore normal TLS validation, exclude sessions from OS backup, and pin build/dependency integrity metadata.
- Integrate Home switching into setup and Launcher settings with approved local ADB, recovery journaling and checked results.
- Raise the minimum to Android 9/API 28 and remove obsolete older-version branches and JNI extraction packaging.
- Version code 8; Android 9/API 28 minimum for the entire app.

**v1.0.6**

- Smoother cold start (limitedParallelism scan, 2-frame boot fade)
- Settings: white highlight, instant transitions, couch icon
- Save/load config to Downloads

**v1.0.5**

- Launcher settings: Language, Save/Load config, Run wizard
- Dynamic version in About
- 18-language translations

**v1.0.4**

- "Close" app action in long-press menu
- Gradient cover during aerial loading (no black screen)
- Clock refreshes instantly on wake
- Perf: @Immutable config, stable keys, memoized brush

**v1.0.3**

- Font fixes, non-translatable brand strings
- New installs sort by install time
- Initial F-Droid submission

**v1.0.2**

- Wake-from-sleep aerial fix
- Player released in background (lower RAM)
- Stall watchdog respects resume state

**v1.0.1**

- Dark gradient cover during video wallpaper load

**v1.0**

- Initial release
</details>

## License

**GNU GPLv3** — free, open source, copyleft. See [LICENSING.md](LICENSING.md) for the app, artwork and bundled libraries.

## Contributing & translations

See [CONTRIBUTING.md](CONTRIBUTING.md) for code contributions.

### Translate Couchy

1. Open [Couchy Launcher on Crowdin](https://crowdin.com/project/couchy-launcher) and sign in or create a free Crowdin account.
2. Select your language on the project dashboard. If you see **Join**, use it to request access. You can start after a project manager approves your request.
3. Open `strings.xml` in the Crowdin editor to suggest a translation or improve an existing one. Keep placeholders such as `%1$s` and `%2$d` intact. Use the string's context to keep labels short enough for a TV screen.
4. If your language is missing, choose **Request new language** under **Details** on the dashboard. Select the language or regional variant and mention that you'd like to help translate it. If the request button is unavailable, contact a project manager from the Crowdin project page.

Maintainers review contributions before including them in Couchy.
