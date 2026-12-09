# Recommended apps

[Wiki home](Home.md)

## Build or edit a catalog

Download the [Recommended Apps Wizard](../../recommended-apps/README.md) and open its HTML file in your browser. Start a new catalog, import a local JSON file, or load an existing public catalog with **Live JSON**.

1. Add categories, then add apps with their HTTPS APK links. For GitHub APKs, use **Check releases** to find the assets and see whether their filenames are consistent across releases.
2. Add icons if you want them. You can paste a public image URL, use a suggested icon, or extract an icon from an APK and upload that image separately.
3. Add ADB commands if you need them, then check the preview and select **Review and export → Download JSON**.
4. Upload the catalog JSON to a public HTTPS location. Use the raw file URL if you host it on GitHub.

## Connect your catalog

The GitHub build can display a catalog you maintain. You can also edit the sample directly by replacing the example URLs with real HTTPS links you trust. A GitHub-hosted catalog needs a raw file URL. A shortened URL works when it follows HTTPS redirects to the JSON. [Sample catalog](../../recommended-apps.json)

1. Open **Settings → Launcher settings → Add recommended apps**.
2. Enable the option, then select **Configuration URL** to enter the link.
3. Wait for verification. **Recommended apps** appears below **Apps** after the catalog passes validation.

Each app entry needs a category, an English name, and an HTTPS APK download URL. An icon URL is optional. When it is omitted or unavailable, Couchy can use a bundled icon. Updating the hosted file updates the catalog without a launcher release. A temporarily unavailable host can fall back to the last verified catalog.

## Download and install

- Choose **Download** on a row. Its progress indicator becomes a checkmark when the APK is in Downloads.
- Choose **Install** to open Android’s installer. Allow installs from Couchy if Android requests it.
- Choose **Delete** to remove the downloaded APK. The Download icon becomes available again.

![Mock Recommended apps catalog with fictional apps and download progress, install, and delete controls](images/recommended-apps.png)

If validation fails, confirm the catalog URL opens the raw JSON, the redirect chain stays HTTPS, and each download URL uses HTTPS and points to an APK. Compare the fields with the sample file.

### Catalog actions

Catalogs can also include locally run ADB actions. They appear under **ADB Commands** when configured. Couchy shows the commands for review before you choose **Run command**. Actions require network ADB and authorization on that TV. For the catalog format and translated action names, see the project README. [ADB catalog format](../../README.md#adb-commands-in-a-catalog)
