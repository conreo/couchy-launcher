# Backup and restore

[Wiki home](Home.md)

During setup, choose **Yes, restore settings** to load a local backup or the latest Telegram backup and continue to the Home launcher step. If you customize first, the wizard offers a local or Telegram backup before Home setup. Backups include widget visibility and the optional TMDB API key. Couchy’s own backup and restore is the way to migrate these preferences. [Setup guide](Install-and-Setup.md#complete-the-wizard)

## Save or restore a local file

| Task | Settings path |
|---|---|
| Save | **Launcher settings → Save configuration → Save locally** |
| Restore | **Launcher settings → Load configuration → Restore from a local file** |

Save locally usually writes **CouchyBackup.json** to Downloads. If Couchy opens a file picker, choose a destination and confirm. To move the file to another TV, use USB or your normal file transfer method, then select it in the restore picker.

## Move a backup through Telegram

Use a release build with Telegram support and connect both TVs to the internet.

1. On the original TV, choose **Save configuration → Save in the Cloud**.
2. If Couchy shows a QR code, open Telegram on your phone, go to **Settings → Devices → Link Desktop Device**, and scan the code. Enter your Telegram two-step verification password on the TV if prompted.
3. Wait for the save confirmation. Check Telegram **Saved Messages** for the Couchy backup.
4. On the destination TV, open Couchy and complete setup. If you want to preserve its current configuration, save a local backup first.
5. Choose **Load configuration → Restore from the Cloud** and use the **same Telegram account**. Couchy restores the newest Couchy backup in that account’s Saved Messages. Saving from the destination first would make its setup the newest backup.
6. If Couchy lists missing permissions, press **OK** and respond to each Android prompt. If required, sign in to Home Assistant again using its QR code.

![Mock backup screen showing Save locally, Save in the Cloud, and confirmation of a Saved Messages backup](images/backup.png)

To restore an older Telegram backup, save the older file from Saved Messages and choose it in the local restore picker. If the picker expects JSON, rename the downloaded `.couchybak` copy with a `.json` extension. Use **Disconnect Telegram** to sign out on a TV.

### What carries over

Backups include configuration such as app order, section names and icons, appearance, language, weather, widget slots, Smart home favorites and camera workflows, remote button names and assignments, and supported service settings. They can also include saved SMB passwords and the configured TMDB key. Keep backup files private. Couchy can test restored SMB credentials and offer to reconnect. For enabled remote mappings, it checks whether the destination TV has the required Accessibility access and prompts if needed. [Remote buttons](Remote-Buttons.md)

Install the same apps and icon packs on the new TV. Bring over any media files or custom artwork you still need, and reselect them if their locations changed. Home Assistant and Telegram credentials, system Home choice, Android permission grants, and the parental PIN and locks are device-local.
