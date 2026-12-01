# Install and first-run setup

[Wiki home](Home.md)

## Install the signed APK

Couchy requires Android TV or Google TV running **Android 9 or newer**. Download the signed APK from the project’s latest Stable release, transfer it to your TV, and open it with a file manager. If Android asks, allow installation from that file manager and confirm the install. Alternatively, open Downloader on the TV and use code **5058414**. Use the GitHub download to identify the current signed release. [Latest signed APK](https://github.com/dikodahan/couchy-launcher/releases/latest/download/Couchy-Launcher.apk)

Android can update an existing Couchy installation in place if the APK signing keys match. If you’re switching from a differently signed build, save a local backup first, then replace the old installation and restore the backup.

## Complete the wizard

1. Open Couchy Launcher from the TV’s Apps view. You can press **Back** to skip the introductory video.
2. Choose **System language** or select a language from the list. The wizard immediately uses the selected language and follows its reading direction.
3. Choose whether to show the VPN shortcut and whether to enable weather. If weather is enabled, confirm the suggested location or use city search to pick another.
4. Choose **Keep current launcher** to continue using the TV’s existing Home screen, or choose **Use Couchy as Home** when available.

![Mock setup wizard highlighting Use Couchy as Home beside the option to keep the current launcher](images/home-setup.png)

## Set Couchy as Home

If Couchy cannot reach the TV’s network ADB listener, the Home step offers Android settings shortcuts.

1. Select **Enable Developer options**. In the Android About screen, select **Android TV OS build** seven times. On some devices, About is under **Device Preferences**.
2. Open Developer options and enable **USB debugging**. If your firmware offers a separate network ADB switch, enable it as well. Couchy needs the TV’s local ADB listener to complete the switch. Firmware with pairing-only wireless debugging may require a computer to enable TCP ADB first.
3. Return to the wizard and select **Use Couchy as Home**. Approve the Android ADB authorization prompt for Couchy if it appears.
4. When Couchy asks you to press **Home**, press the remote’s Home button to finish.

Later, open **Settings → Launcher settings → Home launcher**. **Switch to …** names the other launcher. The bottom row shows the network ADB status and opens debugging settings when the listener is unavailable. If the stock launcher keeps taking over, follow the device-specific path in the project README. [Home launcher recovery](../../README.md#set-or-switch-the-home-launcher)

Open **Settings → Launcher settings → Run setup wizard again** to repeat setup. Couchy asks for confirmation before opening the wizard.
