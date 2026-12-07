# Install and first-run setup

[Wiki home](Home.md)

## Install the signed APK

Couchy supports Android TV and Google TV running **Android 9 or newer**, and compatible Fire TV devices running **Fire OS 7 or 8**. Download the signed APK from the project’s latest Stable release, transfer it to your TV, and open it with a file manager. If Android asks, allow installation from that file manager and confirm the install. Alternatively, open Downloader on the TV and use code **5058414**. Use the GitHub download to identify the current signed release. [Latest signed APK](https://github.com/dikodahan/couchy-launcher/releases/latest/download/Couchy-Launcher.apk)

Android can update an existing Couchy installation in place if the APK signing keys match. If you’re switching from a differently signed build, save a local backup first, then replace the old installation and restore the backup.

## Complete the wizard

1. Open Couchy Launcher from the TV’s Apps view. Press **Back** to skip the introductory video.
2. Keep **System language** or select a language. The wizard uses that language and follows its reading direction.
3. Choose whether to **Restore settings** from a local file or Telegram Saved Messages. Once the restore and permission review are complete, continue to the Home step. [Restore a saved setup](Backup-and-Restore.md)
4. If you’re starting fresh, choose **Customize my launcher** or **Use default settings**. Defaults go straight to Home setup.
5. In the custom path, choose Home layout and Display controls, then wallpaper, app order, status bar shortcuts and weather. The mini home preview updates as you change settings. [Configure weather in setup](Status-Bar-and-Weather.md#set-up-weather-in-the-wizard)
6. Try the sample backdrops in the shared Home preview, then choose whether to connect Home Assistant and set up widgets. Use **Show widgets** to hide or show their rows. Widgets show live content when setup is complete. [Choose widgets](Widgets.md)
7. Save a local or Telegram backup if you want one. Use **Skip backup** to continue without saving. Use **Back** to revisit your choices.
8. Choose whether Couchy opens when you press **Home**. Follow the instructions for your device below.
9. In the final **Remote buttons** step, turn on mapping if you want it. Download and install **Couchy remote buttons**, then enable the companion in Android Accessibility and return to the wizard to assign actions. Select **Done** to complete setup. If app content preview is enabled, Android may ask to read TV listings. [Configure remote buttons](Remote-Buttons.md)

![Mock setup wizard highlighting Use Couchy as Home beside the option to keep the current launcher](images/home-setup.png)

## Set Couchy as Home on Android TV or Google TV

If Couchy cannot reach the TV’s network ADB listener, the Home step offers Android settings shortcuts.

1. Select **Enable Developer options**. In the Android About screen, select **Android TV OS build** seven times. On some devices, About is under **Device Preferences**.
2. Open Developer options and enable **USB debugging**. If your firmware offers a separate network ADB switch, enable it as well. Couchy needs the TV’s local ADB listener to complete the switch. Firmware with pairing-only wireless debugging may require a computer to enable TCP ADB first.
3. Return to the wizard and select **Use Couchy as Home**. Approve the Android ADB authorization prompt for Couchy if it appears.
4. Complete the **Remote buttons** step. When Couchy asks you to confirm Home, press the remote’s **Home** button.

Later, open **Settings → Launcher settings → Home launcher**. **Switch to …** names the other launcher. The bottom row shows the network ADB status and opens debugging settings when the listener is unavailable. If the stock launcher keeps taking over, follow the device-specific path in the project README. [Home launcher recovery](../../README.md#set-or-switch-the-home-launcher)

## Set Couchy as Home on Fire TV

The Home launcher step guides you to enable **ADB Debugging**, install Home on Fire if needed, and run the one-time permission command using the phone QR guide or a computer. After Couchy verifies the grant, open Home on Fire, turn on its accessibility service, select **Couchy Launcher** as the target and enable **Replace Home**. Then return to Couchy to complete **Remote buttons**. [Detailed Fire TV setup](../../README.md#fire-tv-setup)

## Run setup again

Open **Settings → Launcher settings → Run setup wizard again** and confirm. If Couchy is already Home, the Home launcher step offers to keep it or return to the stock launcher. On Fire TV, follow the prompt to turn off **Replace Home** in Home on Fire if you want the stock launcher back.
