# Updates, shortcuts, and troubleshooting

[Wiki home](Home.md)

## Update Couchy

The GitHub build checks when Couchy starts and schedules a background check every six hours. Android may defer background checks. To check immediately, open **Settings → Check for updates**, above **About**. **Update** downloads the APK and opens Android’s installer. To start the customization wizard after installation, check **Run customization wizard after the update**. **Later** dismisses the prompt for that version. Select the bell in the tray to reopen it and the circled information button to read the release notes. Android may ask you to approve Couchy as an install source.

In **Settings → About → Update channel**, use Left and Right to select **Stable** or **Beta**. Stable follows stable releases. Beta also offers prereleases and can receive a newer stable build. Switching channels does not downgrade an already installed build.

![Mock update dialog with Update, Later, and the release notes information button](images/update.png)

## Android shortcuts

| Shortcut | What it opens or does |
|---|---|
| **Screen resize** | Opens Android display tools. On supported TVs, screen position or zoom changes apply across apps |
| **Keyboard languages** | Opens the keyboard language settings where firmware supports it |
| **Choose screen saver** | Opens Android’s screensaver picker |
| **Automatically turn off** | Opens Android’s inactivity timeout or a compatible ADB-based selector |
| **Restart** | Reboots the TV through authorized local ADB |

**Android settings** in the main Couchy Settings opens the system settings directly.

Use **Settings → Remote buttons** to assign supported Android actions to a remote button. [Configure remote buttons](Remote-Buttons.md)

## Troubleshoot by symptom

| Symptom | Check first |
|---|---|
| App banners or tray icons disappear after the screensaver | Check for a launcher update. On current builds, capture diagnostics shortly after the issue and before reopening Couchy |
| Weather stays blank | Make sure **Show weather** is enabled and a location is saved. Try **Find by city** when IP lookup fails |
| App preview stays on the wallpaper | Check TV listings access and whether the highlighted app shares compatible listings |
| Aerial playback stalls | Lower aerial quality, try **Transparent glass**, or use **Restart aerial playback** |
| SMB setup rejects the sign-in | Verify the host/share and saved credentials. Save and test again |
| Camera or event missing | Check Home Assistant connectivity, favorite the camera and trigger device, and check which events the integration exposes |
| ADB action fails | Check network ADB availability and approve Couchy on the TV. Some system actions depend on firmware support |

## Send a diagnostic report

Choose the **Beta** update channel to enable expanded diagnostics even when a Stable build is installed. Reproduce the problem and save the diagnostics before restarting Couchy, since the log resets on a fresh launcher process. On supported builds, open **About → Submit log** to send the report through the Telegram account linked to Couchy. Couchy guides you through Telegram sign-in if needed. Alternatively, look in Downloads for **CouchyLauncher-beta-debug.txt** or use **Home launcher → Export debug log**.

When reporting a bug, include the Couchy version, Android version, TV model, what you pressed, and what you expected to see. Keep your backup files and credentials private. [Report a GitHub issue](https://github.com/dikodahan/couchy-launcher/issues)
