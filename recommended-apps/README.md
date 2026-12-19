# Couchy Recommended Apps Wizard

Create or edit a personal catalog of APK downloads and ADB commands for Couchy Launcher. The wizard runs in your browser from a single HTML file.

## Download and open

1. Open the [wizard file](recommended-apps-wizard.html) on GitHub and select **Download raw file**. You can also save the [direct HTML link](https://raw.githubusercontent.com/dikodahan/couchy-launcher/main/recommended-apps/recommended-apps-wizard.html).
2. Open the saved `recommended-apps-wizard.html` in a browser.
3. Choose **Start new catalog**, **Import JSON** for a local file, or **Live JSON** for a public HTTPS URL. The [sample catalog](../recommended-apps.json) is useful for trying the editor.

Editing and exporting work offline. Live imports, release lookups, APK downloads, and remote image previews use your internet connection.

## Edit the catalog

- **Categories** lets you create, rename, and remove categories. Renaming a category also updates the apps assigned to it.
- **ADB commands** lets you enter an English name, add translated names from Couchy’s language list, and add shell commands in the order you want them to run. Enter the shell commands without the `adb shell` prefix. Review imported commands before using them on your TV.
- **Apps** lets you choose a category, enter an English name, and set an HTTPS APK link and an optional icon URL. For GitHub releases, the wizard checks whether the exact APK filename is reused. You can follow the latest release or pin a specific tag. A latest-release URL can break if a publisher renames the APK.
- **Recommended apps preview** shows the categories, app rows, and ADB entries as they appear in Couchy.

## Add an icon

Choose a suggested image, paste a public HTTPS image URL, or select **Extract icon from APK**. The wizard uses the APK link you entered. If the download host blocks browser access, select **Open APK download**, then **Choose downloaded APK** after the download finishes.

Select **Download icon** or **Save icon as…** when your browser offers a save dialog. Upload the image to a public HTTPS location and paste its image URL into the app’s **App icon URL** field. APKs with vector-only icons or icons in a separate split APK may need a separate image.

## Publish and connect

1. Select **Review and export**, then **Download JSON**.
2. Upload `recommended-apps.json` to a public HTTPS location. If you use GitHub, supply the raw file URL. The wizard can turn a GitHub file page into a raw link in **Publish and connect**.
3. On your TV, open **Settings → Launcher settings → Add recommended apps**. Enable it and paste the link into **Configuration URL**. **Recommended apps** appears below **Apps** after Couchy verifies the file.

If **Live JSON** cannot read a short link, try its final HTTPS destination or download the JSON and choose **Import JSON**. For supported shorteners, the wizard can send the short link to a [redirect resolver](https://unshorten.umaneti.net/api) and load the JSON from the destination host.

[Recommended apps user guide](../docs/wiki/Recommended-Apps.md)
