# Display, wallpaper, and media

[Wiki home](Home.md)

## Tune the display

Open **Settings → Display**.

- Use **View mode** to choose **Grid**, **Carousel**, or **Dock**. Grid shows rows of apps. Carousel scrolls the icons under a fixed selection. Dock leaves room for wallpaper, previews, or widgets.
- Adjust app labels, icon size, spacing, roundness, and interface scale. **Extra small** fits another app into each row where there is room. Spacing applies between columns and rows.
- Use **Accent color** to change the active focus color. Adjust the focus ring width if you need a stronger outline from across the room.
- Adjust **Dimming**, **Glass style**, and tint. **Liquid glass** can refract the wallpaper on supported hardware. **Transparent glass** uses tint and is a good choice if video or scrolling stutters.

![Mock Display panel with Dock selected, dimming and tint controls, and a blue focus ring](images/display.png)

## Choose a wallpaper

Open **Settings → Wallpaper**. Choose a preset, select your own photos or videos, or turn on the built-in **Aerial videos**. For aerials, select the video quality supported by your connection and TV. If playback stalls, try a lower quality or use **Restart aerial playback**. The wallpaper and [App content preview](App-Content-Preview.md) have separate settings.

### Local media

Choose **Pick a photo** or **Pick a video** and browse to the files. Press **OK** on thumbnails to select or deselect them, then choose **Done**. To shuffle a whole folder, choose **Pick a folder** in the corresponding photo or video section, open the folder, and choose **Use this folder**. Couchy shuffles supported media and plays video wallpaper muted. When the local browser asks, choose **Allow photo access** or the equivalent video-access button.

### Network media over SMB

1. Open **Settings → Launcher settings → SMB setup**.
2. Enter a server name or address, a display name, and credentials for the share. You can enter a specific share as `media-box.example.com/TVWallpapers` if discovery does not list it.
3. Select **Save and test connection**. If the test fails, Couchy keeps your entries so you can edit one field.
4. Open the wallpaper picker. Select **SMB storage**, choose the named connection, and open a share or folder.
5. Check individual thumbnails or choose **Use this folder** for a folder selection.

![Mock SMB thumbnail browser with two fictional media files selected](images/media-picker.png)

Check server availability and credentials if the SMB connection fails. If a source was restored from backup, Couchy can offer to reconnect. Local and Telegram backups can include the saved SMB password, so treat backup files as sensitive.
