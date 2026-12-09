package com.conreo.couchytv.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Hand-defined Material icon paths — replaces the multi-megabyte
 * material-icons-extended dependency with just the 15 icons we use.
 */
private fun icon(name: String, d: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(d),
        fill = SolidColor(Color.White),
    ).build()

object AppIcons {
    val Home by lazy {
        icon("Home", "M12 3 2 11h3v9h5v-6h4v6h5v-9h3L12 3z")
    }
    val Bell by lazy {
        icon("Bell", "M12 22c1.1 0 2-.9 2-2h-4c0 1.1.9 2 2 2zm6-6v-5a6 6 0 0 0-4.5-5.81V4a1.5 1.5 0 0 0-3 0v1.19A6 6 0 0 0 6 11v5l-2 2v1h16v-1l-2-2z")
    }
    val Link by lazy {
        icon("Link", "M3.9 12c0-1.71 1.39-3.1 3.1-3.1h4V7H7a5 5 0 0 0 0 10h4v-1.9H7c-1.71 0-3.1-1.39-3.1-3.1zM8 13h8v-2H8v2zm9-6h-4v1.9h4a3.1 3.1 0 0 1 0 6.2h-4V17h4a5 5 0 0 0 0-10z")
    }
    val Download by lazy {
        icon("Download", "M5 19h14v2H5zM11 3h2v9h4l-5 5-5-5h4z")
    }
    val Install by lazy {
        icon("Install", "M21 16v5H3v-5h2v3h14v-3zM11 2h2v10l3-3 1.4 1.4L12 16l-5.4-5.6L8 9l3 3z")
    }
    val Search by lazy {
        icon("Search", "M15.5 14h-.79l-.28-.27A6.47 6.47 0 0 0 16 9.5 6.5 6.5 0 1 0 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 5L20.5 19zM9.5 14a4.5 4.5 0 1 1 0-9 4.5 4.5 0 0 1 0 9z")
    }
    val Dpad by lazy {
        icon(
            "D-pad",
            "M8 2h8v6h6v8h-6v6H8v-6H2V8h6V2z" +
                "M12 4l-2 3h4l-2-3zM4 12l3 2v-4l-3 2zM20 12l-3-2v4l3-2zM12 20l2-3h-4l2 3z" +
                "M12 10a2 2 0 1 0 0 4 2 2 0 1 0 0-4z",
        )
    }
    // Circled numerals and a timer match the symbols in DikoPlus Controls.
    val RemoteSingleClick by lazy {
        icon(
            "Single click",
            "M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20z" +
                "M12 3.75a8.25 8.25 0 1 1 0 16.5 8.25 8.25 0 0 1 0-16.5z" +
                "M11.6 7h1.8v10h-1.8V9l-2.15 1.45V8.6z",
        )
    }
    val RemoteDoubleClick by lazy {
        icon(
            "Double click",
            "M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20z" +
                "M12 3.75a8.25 8.25 0 1 1 0 16.5 8.25 8.25 0 0 1 0-16.5z" +
                "M8.75 9.95c0-1.83 1.46-3.1 3.35-3.1 1.92 0 3.2 1.16 3.2 2.82 " +
                "0 1.34-.72 2.31-2.23 3.7l-2.14 2.02h4.55V17H8.75v-1.4l3.2-3.08c1.08-1.04 " +
                "1.54-1.7 1.54-2.62 0-.91-.56-1.51-1.46-1.51-.94 0-1.56.64-1.56 1.56z",
        )
    }
    val RemoteLongPress by lazy {
        icon(
            "Press and hold",
            "M12 2a10 10 0 1 1-9.4 6.59l1.64.6A8.25 8.25 0 1 0 12 3.75z" +
                "M5.94 5.2a.88.88 0 1 0-1.24 1.24.88.88 0 0 0 1.24-1.24z" +
                "M8.72 3.52a.88.88 0 1 0-1.24 1.24.88.88 0 0 0 1.24-1.24z" +
                "M11.13 12.97a1.37 1.37 0 0 1 0-1.94l4.53-3.2.51.51-3.1 4.63a1.37 1.37 0 0 1-1.94 0z",
        )
    }
    val Mood by lazy {
        icon(
            "Ringed planet with sparkle",
            "M5 13.4a6.7 6.7 0 0 1 10.8-6.2c2.95-1.22 5.72-1.64 6.34-.55 " +
                "1.03 1.78-2.63 5.7-8.17 8.92S3.06 19.94 2.03 18.16c-.59-1.02.62-2.81 2.97-4.76Z" +
                "M5.48 15.05c-1.1.94-1.66 1.68-1.44 2.06.21.37 1.14.33 2.54-.07-.45-.56-.85-1.26-1.1-1.99Z" +
                "M17.02 8.46c.57.65 1 1.38 1.28 2.15 1.13-1.14 1.65-2.05 1.4-2.46-.22-.39-1.24-.28-2.68.31Z" +
                "M18.6 14.52a6.72 6.72 0 0 1-9.38 5.63c3.25-1.15 6.83-3.2 9.38-5.63Z" +
                "M18.4 1c.24 1.58.71 2.05 2.3 2.3-1.59.24-2.06.71-2.3 2.3-.25-1.59-.72-2.06-2.3-2.3 " +
                "1.58-.25 2.05-.72 2.3-2.3Z",
        )
    }
    val MoodFireplace by lazy {
        icon("Fireplace", "M13 2c2 5 6 6.5 6 12a7 7 0 0 1-14 0c0-3 1.5-5.5 4-7 0 2 1 3.5 2 4.5C12.5 9 13 6 13 2zM12 12c-1 2-3 3.5-3 5.5a3 3 0 0 0 6 0c0-1.7-1.2-3.3-3-5.5z")
    }
    val MoodAquarium by lazy {
        icon("Aquarium", "M2 12c3-4 6-6 10-6 3 0 5 1.5 6.5 3L22 6v12l-3.5-3C17 16.5 15 18 12 18c-4 0-7-2-10-6zM8 10a1 1 0 1 0 0 2 1 1 0 0 0 0-2z")
    }
    val MoodChristmas by lazy {
        icon("Christmas tree", "M12 2 7 8h2l-4 5h3l-5 6h7v3h4v-3h7l-5-6h3l-4-5h2z")
    }
    val MoodNewYear by lazy {
        icon("Fireworks", "M12 2l1.2 5.8L19 6l-3.6 4.7L21 13l-6 1 2 6-5-3.7L7 20l2-6-6-1 5.6-2.3L5 6l5.8 1.8zM4 2l.5 1.5L6 4l-1.5.5L4 6l-.5-1.5L2 4l1.5-.5zM20 17l.5 1.5 1.5.5-1.5.5L20 21l-.5-1.5-1.5-.5 1.5-.5z")
    }
    val MoodThanksgiving by lazy {
        icon("Harvest leaf", "M21 2c-5 2-11-1-15 3a7 7 0 0 0-1 9l-3 5 1.5 1L7 15.5A7 7 0 0 0 16 15c4-3 5-8 5-13zM7 15l-1-1c3-4 7-7 11-8l.5 1.3C13.5 8.5 10 11 7 15z")
    }
    val MoodDogs by lazy {
        icon("Dog", "M12 4c-2 0-3.5.5-5 1.5L3 4 1 10l3 5 2-1v2c0 3 2.7 5 6 5s6-2 6-5v-2l2 1 3-5-2-6-4 1.5A9 9 0 0 0 12 4zM8 10a1 1 0 1 0 2 0 1 1 0 0 0-2 0zM14 10a1 1 0 1 0 2 0 1 1 0 0 0-2 0zM9 15l3 3 3-3z")
    }
    val MoodCats by lazy {
        icon("Cat", "M4 3l5 4a10 10 0 0 1 6 0l5-4v8c1 1 2 2.5 2 4 0 3.8-4.5 6-10 6s-10-2.2-10-6c0-1.5 1-3 2-4zM8 11a1 1 0 1 0 2 0 1 1 0 0 0-2 0zM14 11a1 1 0 1 0 2 0 1 1 0 0 0-2 0zM10 15l2 2 2-2z")
    }
    val MoodHorses by lazy {
        icon("Horse", "M13 2l2 4c4 1 6 5 6 9v6H9v-3c0-2 1-3 3-5l-4 1-2 2-4-2V11l6-5V3l3 2zM8 9a1 1 0 1 0 2 0 1 1 0 0 0-2 0z")
    }
    val MoodRain by lazy {
        icon("Rain on a window", "M3 3h18v18H3zm2 2v5h6V5zm8 0v5h6V5zM5 12v7h6v-7zm8 0v7h6v-7zM7 7h2v2H7zm8 0h2v2h-2zM7 15h2v2H7zm8-1h2v2h-2z")
    }
    val MoodOcean by lazy {
        icon("Ocean waves", "M2 13c4 0 4-4 8-4 2.5 0 3.7 1.4 5.3 2.7C17.2 13.2 19 13 22 13v2c-3.5 0-5.7.2-8-1.7C12.6 12.1 11.7 11 10 11c-2.5 0-3.5 4-8 4zm0 5c4 0 4-3 8-3s5 3 9 3h3v2h-3c-5 0-6.4-3-9-3-2.8 0-3.8 3-8 3z")
    }
    val MoodForest by lazy {
        icon("Forest stream", "M8 2l-5 7h2l-3 5h5v3h2v-3h5l-3-5h2zM16 6l-3 4h2l-2 4h2v2h2v-2h4l-3-4h2zM2 21c4-3 5-1 8-2 2-.5 3-2 6-2 2 0 3 1 6 1v2c-3 0-5-1-6-1-2 0-3 1.5-5 2-3 1-5-.5-9 2z")
    }
    val MoodAurora by lazy {
        icon("Northern lights", "M2 16c4-7 8-7 13-5 2 1 4 1 7-1v2c-3 2-6 2-8 1-5-2-8-1-12 5zm0 4c4-5 8-5 13-3 2 1 4 0 7-2v2c-3 2-5 3-8 2-5-2-8-1-12 3zM7 2l.5 2.5L10 5l-2.5.5L7 8l-.5-2.5L4 5l2.5-.5zM18 3l.5 2.5L21 6l-2.5.5L18 9l-.5-2.5L15 6l2.5-.5z")
    }
    val MoodBirds by lazy {
        icon("Bird", "M3 18l3-4c1-2 1-4 3-5 1.5-.8 3-.5 4 1 .5-2.3 2.2-4 4.5-4 1.8 0 3.2 1 3.5 2.4L23 10l-2.2 1c-.7 4.7-4.5 8-9.2 8H9l-4 2 1-3zm14.5-9a.8.8 0 1 0 0-1.6.8.8 0 0 0 0 1.6z")
    }
    val Play by lazy { icon("Play", "M8 5v14l11-7z") }
    val Audio by lazy {
        icon("Audio", "M3 9v6h4l5 5V4L7 9H3zm11 .2v5.6a3 3 0 0 0 0-5.6zm0-5.9v2a7 7 0 0 1 0 13.4v2a9 9 0 0 0 0-17.4z")
    }
    val Refresh by lazy { icon("Refresh", "M17.65 6.35A7.95 7.95 0 0 0 12 4a8 8 0 1 0 7.93 9h-2.02A6 6 0 1 1 12 6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z") }
    val Camera by lazy {
        icon("Camera", "M3 5h13v4l5-3v12l-5-3v4H3z")
    }
    val Power by lazy {
        icon("Power", "M11 3h2v10h-2zM16.56 5.44l-1.42 1.42A6 6 0 1 1 8.86 6.86L7.44 5.44a8 8 0 1 0 9.12 0z")
    }
    val Thermostat by lazy {
        icon("Thermostat", "M15 13V5A3 3 0 0 0 9 5V13A5 5 0 1 0 15 13M12 4A1 1 0 0 1 13 5V8H11V5A1 1 0 0 1 12 4Z")
    }
    val CoverOpen by lazy {
        icon("CoverOpen", "M2 3h20v2H2zm0 2h2v14H2zm18 0h2v14h-2zM2 19h20v2H2zm9-14h2v14h-2zM4 5h7v2H4zm9 0h7v2h-7z")
    }
    val CoverClosed by lazy {
        icon("CoverClosed", "M2 3h20v2H2zm0 2h2v14H2zm18 0h2v14h-2zM2 19h20v2H2zm2-14h16v3H4zm0 4h16v2H4zm0 3h16v2H4zm0 3h16v2H4zm0 3h16v1H4z")
    }
    val Bolt by lazy {
        icon("Bolt", "M11 21h-1l1-7H7.5c-.58 0-.57-.32-.38-.66.19-.34.05-.08.07-.12C8.48 10.94 10.42 7.54 13 3h1l-1 7h3.5c.49 0 .56.33.47.51l-.07.15C12.96 17.55 11 21 11 21z")
    }
    val Move by lazy {
        icon("Move", "M10 9h4V6h3l-5-5-5 5h3v3zm-1 1H6V7l-5 5 5 5v-3h3v-4zm14 2l-5-5v3h-3v4h3v3l5-5zm-9 3h-4v3H7l5 5 5-5h-3v-3z")
    }
    val Hide by lazy {
        icon("Hide", "M12 7c2.76 0 5 2.24 5 5 0 .65-.13 1.26-.36 1.83l2.92 2.92c1.51-1.26 2.7-2.89 3.43-4.75-1.73-4.39-6-7.5-11-7.5-1.4 0-2.74.25-3.98.7l2.16 2.16C10.74 7.13 11.35 7 12 7zM2 4.27l2.28 2.28.46.46C3.08 8.3 1.78 10.02 1 12c1.73 4.39 6 7.5 11 7.5 1.55 0 3.03-.3 4.38-.84l.42.42L19.73 22 21 20.73 3.27 3 2 4.27zM7.53 9.8l1.55 1.55c-.05.21-.08.43-.08.65 0 1.66 1.34 3 3 3 .22 0 .44-.03.65-.08l1.55 1.55c-.67.33-1.41.53-2.2.53-2.76 0-5-2.24-5-5 0-.79.2-1.53.53-2.2z")
    }
    // Open eye (visibility) — shown when an app is NOT hidden.
    val Show by lazy {
        icon("Show", "M12 4.5C7 4.5 2.73 7.61 1 12c1.73 4.39 6 7.5 11 7.5s9.27-3.11 11-7.5c-1.73-4.39-6-7.5-11-7.5zM12 17c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5zm0-8c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3z")
    }
    val Info by lazy {
        icon("Info", "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-6h2v6zm0-8h-2V7h2v2z")
    }
    val Lock by lazy {
        icon("Lock", "M18 8h-1V6a5 5 0 0 0-10 0v2H6a2 2 0 0 0-2 2v10a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V10a2 2 0 0 0-2-2zM9 6a3 3 0 0 1 6 0v2H9V6zm3 11a2 2 0 1 1 0-4 2 2 0 0 1 0 4z")
    }
    val Stop by lazy {
        icon("Stop", "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm4 14H8V8h8v8z")
    }
    val Delete by lazy {
        icon("Delete", "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z")
    }
    val Add by lazy { icon("Add", "M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z") }
    val Up by lazy {
        icon("Up", "M4 12l1.41 1.41L11 7.83V20h2V7.83l5.59 5.58L20 12l-8-8-8 8z")
    }
    val Down by lazy {
        icon("Down", "M20 12l-1.41-1.41L13 16.17V4h-2v12.17l-5.58-5.59L4 12l8 8 8-8z")
    }
    val TvInputs by lazy {
        icon("TvInputs", "M3 5h18v14H3v-5h2v3h14V7H5v3H3zM1 11h10l-3-3 1.4-1.4 5.4 5.4-5.4 5.4L8 16l3-3H1z")
    }
    val Hdmi by lazy {
        icon("Hdmi", "M2 6h20v8l-4 4H6l-4-4zM4 8v5.2L6.8 16h10.4l2.8-2.8V8zM6 10h2v2H6zm5 0h2v2h-2zm5 0h2v2h-2z")
    }
    val Antenna by lazy {
        icon("Antenna", "M11 8h2v10h-2zM5 7h14v2H5zM3 11h18v2H3zM7 15h10v2H7zM6 20h12v2H6zM11 18h2v2h-2z")
    }
    val Rca by lazy {
        icon("Rca", "M4 8a3 3 0 1 0 0 6 3 3 0 0 0 0-6zm0 2a1 1 0 1 1 0 2 1 1 0 0 1 0-2zm8-2a3 3 0 1 0 0 6 3 3 0 0 0 0-6zm0 2a1 1 0 1 1 0 2 1 1 0 0 1 0-2zm8-2a3 3 0 1 0 0 6 3 3 0 0 0 0-6zm0 2a1 1 0 1 1 0 2 1 1 0 0 1 0-2z")
    }
    val Vpn by lazy {
        icon("Vpn", "M12.65 10C11.83 7.67 9.61 6 7 6c-3.31 0-6 2.69-6 6s2.69 6 6 6c2.61 0 4.83-1.67 5.65-4H17v4h4v-4h2v-4H12.65zM7 14c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2z")
    }
    val Wifi by lazy {
        icon("Wifi", "M1 9l2 2c4.97-4.97 13.03-4.97 18 0l2-2C16.93 2.93 7.08 2.93 1 9zm8 8l3 3 3-3c-1.65-1.66-4.34-1.66-6 0zm-4-4l2 2c2.76-2.76 7.24-2.76 10 0l2-2C15.14 9.14 8.87 9.14 5 13z")
    }
    val WifiOff by lazy {
        icon("WifiOff", "M22.99 9C19.15 5.16 13.8 3.76 8.84 4.78l2.52 2.52c3.47-.17 6.99 1.05 9.63 3.7l2-2zm-4 4c-1.29-1.29-2.84-2.13-4.49-2.56l3.53 3.53.96-.97zM2 3.05L5.07 6.1C3.6 6.82 2.22 7.78 1 9l1.99 2c1.24-1.24 2.67-2.16 4.2-2.77l2.24 2.24C7.81 10.89 6.27 11.73 5 13v.01L6.99 15c1.36-1.36 3.14-2.04 4.92-2.06L18.98 20l1.27-1.26L3.29 1.79 2 3.05zM9 17l3 3 3-3c-1.65-1.66-4.34-1.66-6 0z")
    }
    val Ethernet by lazy {
        icon("Ethernet", "M7.77 6.76L6.23 5.48.82 12l5.41 6.52 1.54-1.28L3.42 12l4.35-5.24zM7 13h2v-2H7v2zm10-2h-2v2h2v-2zm-6 2h2v-2h-2v2zm6.77-7.52l-1.54 1.28L20.58 12l-4.35 5.24 1.54 1.28L23.18 12l-5.41-6.52z")
    }
    val Check by lazy { icon("Check", "M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z") }
    val Pencil by lazy {
        icon("Pencil", "M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zM20.71 7.04c.39-.39.39-1.02 0-1.41l-2.34-2.34a.9959.9959 0 0 0-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z")
    }
    val Image by lazy {
        icon("Image", "M21 19V5c0-1.1-.9-2-2-2H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2zM8.5 13.5l2.5 3.01L14.5 12l4.5 6H5l3.5-4.5z")
    }
    val Apps by lazy {
        icon("Apps", "M4 8h4V4H4v4zm6 12h4v-4h-4v4zm-6 0h4v-4H4v4zm0-6h4v-4H4v4zm6 0h4v-4h-4v4zm6-10v4h4V4h-4zm-6 4h4V4h-4v4zm6 6h4v-4h-4v4zm0 6h4v-4h-4v4z")
    }
    val Save by lazy {
        icon("Save", "M17 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V7l-4-4zm-5 16c-1.7 0-3-1.3-3-3s1.3-3 3-3 3 1.3 3 3-1.3 3-3 3zm3-10H5V5h10v4z")
    }
    val Folder by lazy {
        icon("Folder", "M10 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2h-8l-2-2z")
    }
    val Back by lazy {
        icon("Back", "M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z")
    }
    val Shortcut by lazy {
        icon("Shortcut", "M14 5l7 7-7 7v-5h-3a6 6 0 0 0-6 6H3v-3a7 7 0 0 1 7-7h4V5z")
    }
    val Gear by lazy {
        icon("Gear", "M19.14 12.94c.04-.3.06-.61.06-.94 0-.32-.02-.64-.07-.94l2.03-1.58a.49.49 0 0 0 .12-.61l-1.92-3.32a.488.488 0 0 0-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54a.484.484 0 0 0-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96c-.22-.08-.47 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.05.3-.09.63-.09.94s.02.64.07.94l-2.03 1.58a.49.49 0 0 0-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61l-2.01-1.58zM12 15.6A3.61 3.61 0 0 1 8.4 12c0-1.98 1.62-3.6 3.6-3.6s3.6 1.62 3.6 3.6-1.62 3.6-3.6 3.6z")
    }
    // "Tune" sliders — Display settings (layout, size, spacing).
    val Display by lazy {
        icon("Display", "M3 17v2h6v-2H3zM3 5v2h10V5H3zm10 16v-2h8v-2h-8v-2h-2v6h2zM7 9v2H3v2h4v2h2V9H7zm14 4v-2H11v2h10zm-6-4h2V7h4V5h-4V3h-2v6z")
    }
    val ContentPreview by lazy {
        icon("ContentPreview", "M4 4H20Q22 4 22 6V18Q22 20 20 20H4Q2 20 2 18V6Q2 4 4 4ZM4 6V18H20V6ZM10 8.5L15.5 12L10 15.5Z")
    }
    // Palette — the color-gradient wallpaper mode.
    val Palette by lazy {
        icon("Palette", "M12 3c-4.97 0-9 4.03-9 9s4.03 9 9 9c.83 0 1.5-.67 1.5-1.5 0-.39-.15-.74-.39-1.01-.23-.26-.38-.61-.38-.99 0-.83.67-1.5 1.5-1.5H16c2.76 0 5-2.24 5-5 0-4.42-4.03-8-9-8zm-5.5 9c-.83 0-1.5-.67-1.5-1.5S5.67 9 6.5 9 8 9.67 8 10.5 7.33 12 6.5 12zm3-4C8.67 8 8 7.33 8 6.5S8.67 5 9.5 5s1.5.67 1.5 1.5S10.33 8 9.5 8zm5 0c-.83 0-1.5-.67-1.5-1.5S13.67 5 14.5 5s1.5.67 1.5 1.5S15.33 8 14.5 8zm3 4c-.83 0-1.5-.67-1.5-1.5S16.67 9 17.5 9s1.5.67 1.5 1.5-.67 1.5-1.5 1.5z")
    }
    val Cloud by lazy {
        icon("Cloud", "M19.35 10.04C18.67 6.59 15.64 4 12 4 9.11 4 6.6 5.64 5.35 8.04 2.34 8.36 0 10.91 0 14c0 3.31 2.69 6 6 6h13c2.76 0 5-2.24 5-5 0-2.64-2.05-4.78-4.65-4.96z")
    }
    val Logout by lazy {
        icon("Logout", "M17 7l-1.41 1.41L18.17 11H8v2h10.17l-2.58 2.58L17 17l5-5zM4 5h8V3H4c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h8v-2H4V5z")
    }
    // Language — globe icon for the language selector.
    val Language by lazy {
        icon("Language", "M11.99 2C6.47 2 2 6.48 2 12s4.47 10 9.99 10C17.52 22 22 17.52 22 12S17.52 2 11.99 2zm6.93 6h-2.95c-.32-1.25-.78-2.45-1.38-3.56 1.84.63 3.37 1.91 4.33 3.56zM12 4.04c.83 1.2 1.48 2.53 1.91 3.96h-3.82c.43-1.43 1.08-2.76 1.91-3.96zM4.26 14C4.1 13.36 4 12.69 4 12s.1-1.36.26-2h3.38c-.08.66-.14 1.32-.14 2 0 .68.06 1.34.14 2H4.26zm.82 2h2.95c.32 1.25.78 2.45 1.38 3.56-1.84-.63-3.37-1.9-4.33-3.56zm2.95-8H5.08c.96-1.66 2.49-2.93 4.33-3.56C8.81 5.55 8.35 6.75 8.03 8zM12 19.96c-.83-1.2-1.48-2.53-1.91-3.96h3.82c-.43 1.43-1.08 2.76-1.91 3.96zM14.34 14H9.66c-.09-.66-.16-1.32-.16-2 0-.68.07-1.35.16-2h4.68c.09.65.16 1.32.16 2 0 .68-.07 1.34-.16 2zm.25 5.56c.6-1.11 1.06-2.31 1.38-3.56h2.95c-.96 1.65-2.49 2.93-4.33 3.56zM16.36 14c.08-.66.14-1.32.14-2 0-.68-.06-1.34-.14-2h3.38c.16.64.26 1.31.26 2s-.1 1.36-.26 2h-3.38z")
    }
    // ---- weather (com.conreo.couchytv.data.WeatherIconKind) ----
    // Every mark below is its own CLOSED subpath: icon() only fills (no stroke
    // paint), so an open line — the original rain/snow/sun-ray strokes — has
    // zero area and renders invisible. Same single white fill as every other
    // icon in this file; overlapping closed shapes just union together.
    val WeatherClear by lazy {
        icon("WeatherClear", "M12 7c-2.76 0-5 2.24-5 5s2.24 5 5 5 5-2.24 5-5-2.24-5-5-5zM2 13h2v-2H2v2zm18 0h2v-2h-2v2zm-9-9v2h2V4h-2zm0 16v2h2v-2h-2zM5.64 4.22l1.41 1.41L4.22 8.46l-1.41-1.41 2.83-2.83zM18.36 19.78l-1.41-1.41 2.83-2.83 1.41 1.41-2.83 2.83zM19.78 5.64l-2.83-2.83-1.41 1.41 2.83 2.83 1.41-1.41zM4.22 18.36l2.83 2.83 1.41-1.41-2.83-2.83-1.41 1.41z")
    }
    val WeatherMoon by lazy {
        icon("WeatherMoon", "M20.9 14.1A8.4 8.4 0 0 1 9.9 3.1 9.1 9.1 0 1 0 20.9 14.1Z")
    }
    val WeatherPartlyCloudy by lazy {
        icon("WeatherPartlyCloudy", "M3.3 8a2.2 2.2 0 1 0 4.4 0 2.2 2.2 0 1 0 -4.4 0zM5.1 2.8h0.8v1.8h-0.8zM1.4 4.7l1.3 1.3 -0.6 0.6 -1.3 -1.3zM0.6 8.6h1.8v0.8h-1.8zM12.5 5a5 5 0 0 1 4.9 4.06A4.5 4.5 0 0 1 17 18H8a5 5 0 0 1-1.06-9.89A5 5 0 0 1 12.5 5z")
    }
    val WeatherCloudy by lazy {
        icon("WeatherCloudy", "M18 18H7a4.5 4.5 0 0 1-.68-8.95A5.5 5.5 0 0 1 17 8.06 4.5 4.5 0 0 1 18 18z")
    }
    val WeatherFog by lazy {
        icon("WeatherFog", "M18 16H7a4.5 4.5 0 0 1-.68-8.95A5.5 5.5 0 0 1 17 6.06 4.5 4.5 0 0 1 18 16zM3 19h18v2H3v-2z")
    }
    val WeatherRain by lazy {
        icon("WeatherRain", "M18 13H7a4.5 4.5 0 0 1-.68-8.95A5.5 5.5 0 0 1 17 3.06 4.5 4.5 0 0 1 18 13zM8.6 15L7.4 15 5.6 20 6.8 20zM13.6 15L12.4 15 10.6 20 11.8 20zM18.6 15L17.4 15 15.6 20 16.8 20z")
    }
    val WeatherSnow by lazy {
        icon("WeatherSnow", "M18 13H7a4.5 4.5 0 0 1-.68-8.95A5.5 5.5 0 0 1 17 3.06 4.5 4.5 0 0 1 18 13zM7 16.6L8.4 18 7 19.4 5.6 18zM12 16.6L13.4 18 12 19.4 10.6 18zM17 16.6L18.4 18 17 19.4 15.6 18z")
    }
    val WeatherStorm by lazy {
        icon("WeatherStorm", "M18 12H7a4.5 4.5 0 0 1-.68-8.95A5.5 5.5 0 0 1 17 2.06 4.5 4.5 0 0 1 18 12zM13 13l-3 5h2.5L11 22l4-6h-2.5l1-3z")
    }
}
