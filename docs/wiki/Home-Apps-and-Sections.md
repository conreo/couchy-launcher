# Home, apps, and sections

[Wiki home](Home.md)

## Navigate Home

In **Dock** view, the first row is the dock. Press **Down** to view the remaining apps when there are more apps below it. When every app fits in the dock, it stays in place. In **Grid** view, sections group the apps. Press **Up** from the top content row to reach the tray. The gear opens Couchy settings.

## App actions

Hold **OK** on an app tile to open the app menu.

| Action | What it does |
|---|---|
| **Open** | Launches the app |
| **Reorder** | Enters a dedicated ordering view |
| **Hide from launcher** | Removes the tile from Home while leaving the app installed. Use **Settings → Apps** to find and unhide it |
| **Customize** | Rename the tile, choose different artwork, or reset its appearance. The app’s Android package name stays the same |
| **App info** | Opens Android’s information page for that app |
| **Close & clear cache** | Requests a force stop and a cache-only clear through authorized network ADB. Firmware must support cache-only clearing |
| **Uninstall** | Opens Android’s uninstall confirmation if the app can be uninstalled. After removal, focus moves to the next app or, when removing the last app, the previous one |

![Mock app tile menu for the fictional Orbit Cinema app](images/app-menu.png)

## Reorder apps

1. Hold **OK** on an app and choose **Reorder**.
2. Press **OK** on an app to pick it up. Four directional chevrons mark the held tile.
3. Move it with the D-pad, then press **OK** to place it. In a sectioned layout, you can move apps between sections. In Dock view, the reorder screen shows which apps fit in the dock.
4. Repeat with the other apps or widgets. Press **Back** to save and exit.

Open **Settings → Sections** to add or rename sections or assign a section icon from the bundled library. Change app placement in reorder mode. In Dock view, the grid uses the dock order without displaying section headings.

## Artwork and icon packs

Use **Customize → Change icon…** on a tile to pick a custom image, use another installed app’s icon, select from a compatible icon pack, or search the bundled icon library. Use **Reset appearance** to return the app to its original name and artwork. Under **Settings → Icon pack**, choose a compatible installed pack for apps without banners. Available packs can be downloaded and installed from that screen in supported builds.

## Lock apps with a PIN

1. Open **Settings → Parental controls** under **Content**.
2. Create a PIN of four to eight digits and enter it again to confirm.
3. Hold **OK** on an app and choose **Customize → Lock app**. A PIN is required each time you launch the app through Couchy.

Verify your PIN in Parental controls to disable controls or delete the PIN. Disabling keeps your lock selections for later. Deleting the PIN removes the locks. Use Android’s system controls for launches outside Couchy.
