# Status bar and weather

[Wiki home](Home.md)

## Set up the tray

Open **Settings → Status bar** to set tray visibility, clock and date display, glass, and the optional VPN button. You can make the VPN button open Android’s VPN settings or launch an installed VPN app. The network icon opens Android’s network settings, the gear opens Couchy settings, and the bell appears when an update is available. Smart home adds its own icon when enabled and connected.

## Switch TV inputs

1. Open **Settings → Status bar**. On compatible Android TV and Google TV sets, **Show TV Inputs** appears directly above **Show VPN button**.
2. Turn it on. The TV Inputs icon appears before VPN in the tray.
3. Open the TV Inputs icon with **OK**, highlight a source, and press **OK** again. Couchy uses the TV's custom input names when available. The input cards have icons for HDMI, antenna, and analog AV.
4. Press **Back** to dismiss the picker. If the TV's system app cannot open a source from Couchy, use the **Input** button on the TV remote.

![Mock TV Inputs picker with a selected Game console HDMI input, HDMI 2, Antenna, and AV](images/tv-inputs.png)

The setting starts off and appears only when the TV reports compatible inputs. A streaming box or stick usually cannot see the ports of the television it is plugged into.

## Set up weather in the wizard

From the **Status bar** step, open **Show weather** and turn it on. Choose **Location source** for approximate IP location, manual coordinates, or postal code. **Find by city** lets you search for a more precise location. Set **Units** and **Show** to choose what appears in the mini home preview. Press **Next** to save. When you confirm an IP estimate, Couchy saves the detected location for future forecasts. On a fresh install, the initial estimate sets the default to Fahrenheit in the United States and its territories, Palau, the Marshall Islands, and the Federated States of Micronesia. Couchy uses Celsius elsewhere or when the estimate is unavailable.

## Set a forecast location

1. Open **Settings → Weather → Show weather**. Weather starts off.
2. Choose **Find by city** to search and select a specific location, or use **Location source** for IP, coordinates, or postal code. When prompted, enable **Use your IP for location** to allow IP-based lookup.
3. Set **Units** to Celsius or Fahrenheit.
4. In **Show**, choose the tray chip’s icon and temperature format. The tray uses the current conditions and keeps the same monochrome style as its other icons.
5. In **Tap action**, choose the forecast, settings, or a weather app. Holding **OK** on the weather chip always opens Weather settings.

![Mock forecast for fictional Harbor Bay, with six hourly conditions and seven daily forecasts](images/weather.png)

In the expanded forecast, **Forecast view** lets you show hourly only, daily only, or both. **Forecast icons** lets you choose monochrome, colored, or animated icons for that view. Press **Back** to exit.

If the IP estimate is unavailable or inaccurate, use **Find by city**. If Couchy has a saved IP location, it can use that location without repeating the lookup for the current session. Weather widgets can display conditions separately from the tray. [Weather widgets](Widgets.md#choose-widget-content)

## When the forecast provider is unavailable

Couchy tries Open-Meteo first. If a forecast request fails, it can use MET Norway with the same saved location and units. The full forecast credits the active provider. Daily highs and lows from MET Norway are calculated from forecast samples. Precipitation chances are omitted when the data does not include them. Forecast times use the last known location time zone, or the TV’s time zone when that is unavailable. The next refresh tries Open-Meteo again. A recent forecast may remain visible with its age if both providers fail. [MET Norway Locationforecast](https://api.met.no/weatherapi/locationforecast/2.0/documentation) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)
