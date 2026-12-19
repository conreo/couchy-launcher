# App content preview

[Wiki home](Home.md)

App content preview, sometimes called Top Shelf, shows artwork shared by compatible apps when you highlight their tiles. It can display up to ten eligible items. Couchy shows your selected wallpaper when there is no supported artwork.

![Illustrated full-screen preview of the fictional film Beyond the Beacon with the OK hint and carousel dots](images/content-preview.png)

The setup wizard demonstrates the feature with a sample launcher and three bundled movie backdrops. On Home, artwork appears when you highlight an app that shares compatible previews.

## Enable and navigate

1. Open **Settings → App content preview → Enable app content preview**.
2. Approve Android’s TV listings prompt.
3. Return to Home and highlight a compatible app. You can watch the artwork rotate without launching the app.
4. In collapsed Dock view, press **Up** to open the full-screen preview. Press **Left** or **Right** to move between items. Press **Up** again to reach the tray, or **Down** or **Back** to return to the dock.

## Trailers and subtitles

- Turn on **Play trailers** to automatically play trailers that are available. **Mute trailers** applies to autoplay.
- With autoplay off, the full-screen preview can show a hint to press **OK**. A manually started trailer plays with sound. While Couchy looks for the trailer, a loading indicator appears in the hint’s corner. If none is found, Couchy shows a short message and keeps the artwork available.
- Choose **Include subtitles for trailers** and **Subtitle language**. Captions depend on what the video supplies. Some YouTube videos can still show captions or their own on-screen UI.
- If a preview provides a supported direct MP4 or HLS URL, Couchy can play it directly. Publisher support varies by app, device, and viewing region.

### Artwork and missing trailers

Couchy prefers a landscape backdrop from the app at 1920 × 1080 or higher. For a smaller image or a portrait poster, it checks Cinemeta for a full-HD backdrop and title logo. It keeps the best available app artwork when it cannot find a suitable replacement. The carousel shows up to ten titles per app. Couchy loads artwork from its URI and keeps a bounded cache in memory. As the carousel loops, it can rotate through other app-provided backdrops, a Cinemeta backdrop, and eligible public-domain or CC0 Wikimedia Commons images from a verified Wikidata match. If keyless sources leave no alternate, Couchy can check TMDB when you have added an API key.

Enable **Find missing trailers** to search Cinemeta when the app supplies no playable trailer. Cinemeta uses an IMDb ID or an unambiguous listing match and works without an API key.

A **TMDB API key (optional)** adds a second source for artwork and trailers when Cinemeta has no suitable result. Use the value labeled **API Key** in TMDB settings. **Set up TMDB with your phone** opens the API settings via QR. Save an empty field to remove the key. The key is included in your personal backups. [TMDB API settings](https://www.themoviedb.org/settings/api)

If nothing appears after restoring a backup, check that TV listings access was granted and try an app known to publish artwork. Details for streaming app developers are in the project README. [Developer integration](../../README.md#publishing-artwork-and-trailers-from-an-android-tv-app)
