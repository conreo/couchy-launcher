# App content preview

[Wiki home](Home.md)

App content preview, sometimes called Top Shelf, shows artwork shared by compatible apps when you highlight their tiles. It can display up to ten eligible items. Couchy shows your selected wallpaper when there is no supported artwork.

![Illustrated full-screen preview of the fictional film Beyond the Beacon with the OK hint and carousel dots](images/content-preview.png)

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

### Find missing trailers

If you want Couchy to look for a missing trailer, copy the **API Key** from TMDB’s API settings. Enter it in **TMDB API key**, then enable **Find missing trailers**. Couchy can match an available ID or a title and release year, but matching requires an eligible listing. **Set up TMDB with your phone** opens the API settings via QR. You can paste the key with a compatible phone remote. Save an empty field to remove the key. [TMDB API settings](https://www.themoviedb.org/settings/api)

If nothing appears after restoring a backup, check that TV listings access was granted and try an app known to publish artwork. Details for streaming app developers are in the project README. [Developer integration](../../README.md#publishing-artwork-and-trailers-from-an-android-tv-app)
