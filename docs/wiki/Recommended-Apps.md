# Recommended apps

[Wiki home](Home.md)

## Connect your catalog

The GitHub build can display a catalog you maintain. Start with the project’s sample JSON, replace its example URLs with real HTTPS links you trust, and publish the file to a public HTTPS URL. A GitHub-hosted catalog needs a raw file URL. A shortened URL works when it follows HTTPS redirects to the JSON. [Sample catalog](../../recommended-apps.json)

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
