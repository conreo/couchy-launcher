# Remote buttons

[Wiki home](Home.md)

## Enable mapping

1. Open **Settings → Remote buttons** or continue to **Remote buttons** after Home setup in the wizard.
2. Turn on **Enable remote button mapping**, accept **Download companion**, and install **Couchy remote buttons** in Android’s installer. A separate app icon appears in Android’s app settings. Couchy keeps the companion hidden from its grid, dock, and app picker.
3. In Couchy, choose **Open Accessibility settings** and enable **Couchy remote buttons**. If your TV blocks activation, open the companion’s **App info** and choose **Allow restricted settings** if available. If Couchy offers USB or network debugging setup, authorize it on the TV before continuing.
4. Return to Couchy to manage your mappings. Finish the setup wizard with **Done** when you are ready.

## Updates and Accessibility

Use the update bell to review and install a companion update. Couchy checks the launcher and companion independently. Updating just the launcher leaves the companion and its Accessibility service in place. If Android turns the service off, Couchy detects the missing access on launch and offers to reopen Accessibility settings. Your saved button names and mappings stay in Couchy.


## Add a button and assign actions

1. Select **Add button**, then press and release the remote button you want to assign.
2. Keep the system name or type your own, then select **Add**.
3. In that button’s row, select circled **1** for a single click, circled **2** for a double click, or the timer for a press and hold.
4. Check the picker’s **Mapped to** or **Unmapped** status, then select an action. Assigned press types have a white outline and unassigned icons are dimmed.

Choose **Open an app** to browse the app-artwork grid. For **Mood mode**, pick a preset or enter a search phrase and select **Save**. The mapped press searches for videos when triggered. Each press can also open Weather, Smart home, Launcher settings, or Android settings.

Use **Vendor buttons via ADB** if a supported button is unavailable through standard capture. Use **Add vendor button** after Couchy connects. The TV may also run its original action for vendor buttons. Some firmware-reserved buttons are unavailable.

## Android actions

| Action | What it does |
|---|---|
| **Restart device** | Reboots through authorized local ADB |
| **Turn off** | Shuts down the device through authorized local ADB |
| **Sleep / lock screen** | Requests Android’s sleep and lock action |
| **Open power menu** | Opens the system power menu where available |
| **Go Home** | Opens the device’s current Home launcher |
| **Recent apps** | Opens the system app switcher where available |
| **TV Inputs** | Opens Couchy’s input picker on TVs reporting compatible hardware inputs, with or without a status bar icon |

## Clear or back up mappings

Choose **Remove mapping** in the action picker to clear that press type. To delete a saved button and all of its actions, use the trash icon on its row and confirm. If you turn mapping off while actions are assigned, Couchy asks before clearing the assignments.

Couchy backups include each recognized button’s name, its assignments, and any mood search saved to one. After restoring, Couchy offers to install the companion if it is missing, then requests Accessibility on the destination TV if needed. If a restored physical button isn’t detected on a different remote, add it again on that TV. [Back up and restore](Backup-and-Restore.md)
