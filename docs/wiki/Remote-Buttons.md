# Remote buttons

[Wiki home](Home.md)

## Enable mapping

Open **Settings → Remote buttons** or continue to **Remote buttons** after Home setup in the wizard. Turn on **Enable remote button mapping**. If Couchy asks for USB debugging, follow the instructions in Developer options. Enable network ADB too if your TV exposes a separate switch, then return to Couchy and approve its local ADB connection if Android asks.

Choose **Open Accessibility settings**, then enable **Couchy remote buttons**. Couchy uses the service to receive remote keys and run the actions you assign across apps. If Android turns the service off again, check Couchy’s **App info** for **Allow restricted settings** if your firmware provides it. Finish the wizard with **Done**.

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

Couchy backups include each recognized button’s name, its assignments, and any mood search saved to one. After restoring, grant Accessibility on the destination TV if Couchy asks. If a restored physical button isn’t detected on a different remote, add it again on that TV. [Back up and restore](Backup-and-Restore.md)
